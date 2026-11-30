package com.shopwise.app.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Règles d'accès de l'API.
 * <p>
 * Tout est fermé par défaut. On ouvre ensuite, du plus précis au plus
 * général : la connexion est publique, les écritures demandent un rôle, le
 * reste de l'API demande seulement d'être connecté.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

	private static final String ADMIN = "ADMIN";
	private static final String MERCHANT = "MERCHANT";

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationConverter jwtAuthenticationConverter,
			RestAuthenticationEntryPoint authenticationEntryPoint, RestAccessDeniedHandler accessDeniedHandler)
			throws Exception {
		http
				// API sans session ni cookie : la protection CSRF n'a pas d'objet
				.csrf(csrf -> csrf.disable())
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
						.requestMatchers("/error").permitAll()
						// catalogue : seul un administrateur supprime, le commerçant crée et modifie
						.requestMatchers(HttpMethod.DELETE, "/api/products/**").hasRole(ADMIN)
						.requestMatchers(HttpMethod.POST, "/api/products/**").hasAnyRole(ADMIN, MERCHANT)
						.requestMatchers(HttpMethod.PUT, "/api/products/**").hasAnyRole(ADMIN, MERCHANT)
						// ventes : chiffre d'affaires du commerce, donc données sensibles même en lecture
						.requestMatchers("/api/sales/**").hasAnyRole(ADMIN, MERCHANT)
						// réentraînement forcé du modèle : opération coûteuse
						.requestMatchers(HttpMethod.POST, "/api/recommendations/**").hasRole(ADMIN)
						.requestMatchers("/api/**").authenticated()
						.anyRequest().denyAll())
				.oauth2ResourceServer(oauth2 -> oauth2
						.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter))
						.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler))
				.exceptionHandling(handling -> handling
						.authenticationEntryPoint(authenticationEntryPoint)
						.accessDeniedHandler(accessDeniedHandler));
		return http.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
		return configuration.getAuthenticationManager();
	}

}
