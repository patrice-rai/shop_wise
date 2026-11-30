package com.shopwise.app.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** Identités de test : un jeton déjà validé, portant le rôle voulu. */
final class ApiTestSupport {

	private ApiTestSupport() {
	}

	static RequestPostProcessor asAdmin() {
		return withRole("admin", "ADMIN");
	}

	static RequestPostProcessor asMerchant() {
		return withRole("marie", "MERCHANT");
	}

	static RequestPostProcessor asUser() {
		return withRole("client", "USER");
	}

	private static RequestPostProcessor withRole(String username, String role) {
		return jwt().jwt(token -> token.subject(username)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
	}

}
