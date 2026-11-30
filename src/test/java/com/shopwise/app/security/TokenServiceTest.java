package com.shopwise.app.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

@Tag("unit")
class TokenServiceTest {

	private static final String SECRET = "unit-test-secret-0123456789-0123456789";

	private final JwtConfig config = new JwtConfig();
	private final SecretKey key = config.jwtSecretKey(SECRET);
	private final JwtDecoder decoder = config.jwtDecoder(key);
	private final TokenService tokenService = new TokenService(config.jwtEncoder(key), Duration.ofMinutes(30));

	// comme après une vraie connexion : le rôle, plus une autorité technique de Spring Security
	private final Authentication marie = UsernamePasswordAuthenticationToken.authenticated("marie", null,
			List.of(new SimpleGrantedAuthority("ROLE_MERCHANT"), new SimpleGrantedAuthority("FACTOR_PASSWORD")));

	@Test
	void theTokenCarriesTheUserAndTheRoles() {
		TokenService.IssuedToken token = tokenService.issue(marie);

		Jwt jwt = decoder.decode(token.value());
		assertThat(jwt.getSubject()).isEqualTo("marie");
		assertThat(jwt.getClaimAsStringList("roles")).containsExactly("MERCHANT");
		assertThat(jwt.getClaimAsString("iss")).isEqualTo("shopwise");
		assertThat(token.roles()).containsExactly("MERCHANT");
	}

	@Test
	void theTokenExpiresAfterTheConfiguredValidity() {
		TokenService.IssuedToken token = tokenService.issue(marie);

		assertThat(token.expiresAt()).isCloseTo(Instant.now().plus(30, ChronoUnit.MINUTES),
				within(10, ChronoUnit.SECONDS));
		assertThat(decoder.decode(token.value()).getExpiresAt())
				.isEqualTo(token.expiresAt().truncatedTo(ChronoUnit.SECONDS));
	}

	@Test
	void aTokenSignedWithAnotherKeyIsRejected() {
		SecretKey otherKey = config.jwtSecretKey("another-secret-0123456789-0123456789-xyz");
		String forged = new TokenService(config.jwtEncoder(otherKey), Duration.ofMinutes(30)).issue(marie).value();

		assertThatThrownBy(() -> decoder.decode(forged)).isInstanceOf(JwtException.class);
	}

	@Test
	void anExpiredTokenIsRejected() {
		// un service dont l'horloge retarde de deux heures : son jeton de 30 minutes est déjà périmé
		Clock twoHoursAgo = Clock.offset(Clock.systemUTC(), Duration.ofHours(-2));
		String expired = new TokenService(config.jwtEncoder(key), Duration.ofMinutes(30), twoHoursAgo).issue(marie)
				.value();

		assertThatThrownBy(() -> decoder.decode(expired)).isInstanceOf(JwtException.class);
	}

	@Test
	void aSecretThatIsTooShortIsRefusedAtStartup() {
		assertThatThrownBy(() -> config.jwtSecretKey("too-short")).isInstanceOf(IllegalStateException.class);
	}

}
