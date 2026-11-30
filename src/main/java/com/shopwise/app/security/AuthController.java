package com.shopwise.app.security;

import java.time.Instant;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

/** Seul point d'entrée public de l'API : échanger un identifiant et un mot de passe contre un jeton. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthenticationManager authenticationManager;
	private final TokenService tokenService;

	public AuthController(AuthenticationManager authenticationManager, TokenService tokenService) {
		this.authenticationManager = authenticationManager;
		this.tokenService = tokenService;
	}

	@PostMapping("/login")
	public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
		// lève BadCredentialsException si le couple est faux : le gestionnaire commun répond 401
		Authentication authentication = authenticationManager.authenticate(
				UsernamePasswordAuthenticationToken.unauthenticated(request.username(), request.password()));
		TokenService.IssuedToken token = tokenService.issue(authentication);
		return ResponseEntity.ok(new TokenResponse(token.value(), "Bearer", token.expiresAt(), token.roles()));
	}

	public record LoginRequest(@NotBlank String username, @NotBlank String password) {
	}

	public record TokenResponse(String accessToken, String tokenType, Instant expiresAt, List<String> roles) {
	}

}
