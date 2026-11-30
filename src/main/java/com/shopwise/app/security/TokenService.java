package com.shopwise.app.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/** Délivre un jeton d'accès à un utilisateur qui vient de s'authentifier. */
@Service
public class TokenService {

	static final String ISSUER = "shopwise";
	private static final String ROLE_PREFIX = "ROLE_";

	private final JwtEncoder encoder;
	private final Duration validity;
	private final Clock clock;

	@Autowired
	public TokenService(JwtEncoder encoder,
			@Value("${shopwise.security.jwt.validity:PT1H}") Duration validity) {
		this(encoder, validity, Clock.systemUTC());
	}

	TokenService(JwtEncoder encoder, Duration validity, Clock clock) {
		this.encoder = encoder;
		this.validity = validity;
		this.clock = clock;
	}

	public IssuedToken issue(Authentication authentication) {
		Instant now = clock.instant();
		Instant expiresAt = now.plus(validity);
		// On ne garde que les rôles : Spring Security ajoute aussi des autorités techniques
		// (par exemple FACTOR_PASSWORD, « s'est connecté par mot de passe ») qui n'ont rien à faire dans le jeton.
		List<String> roles = authentication.getAuthorities().stream()
				.map(GrantedAuthority::getAuthority)
				.filter(authority -> authority.startsWith(ROLE_PREFIX))
				.map(authority -> authority.substring(ROLE_PREFIX.length()))
				.sorted()
				.toList();

		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer(ISSUER)
				.subject(authentication.getName())
				.issuedAt(now)
				.expiresAt(expiresAt)
				.claim(JwtConfig.ROLES_CLAIM, roles)
				.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
		return new IssuedToken(value, expiresAt, roles);
	}

	/** Un jeton délivré, avec sa date d'expiration et les rôles qu'il porte. */
	public record IssuedToken(String value, Instant expiresAt, List<String> roles) {
	}

}
