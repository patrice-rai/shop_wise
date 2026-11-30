package com.shopwise.app.api;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

/**
 * Tests d'API de la sécurité (US 4 à 6), sans raccourci : on se connecte
 * vraiment, on reçoit un vrai jeton signé et on l'envoie dans l'en-tête
 * Authorization. Aucune écriture n'aboutit, donc aucune donnée n'est modifiée.
 */
@Tag("api")
@SpringBootTest
@AutoConfigureMockMvc
class SecurityApiTest {

	private static final String NEW_PRODUCT = """
			{"name": "Pixel 9", "price": 799.00}
			""";

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private JwtEncoder jwtEncoder;

	// --- US 5 : authentification ---

	@Test
	void us5_loginReturnsATokenAndTheRoles() throws Exception {
		mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content(credentials("marie", "marie123")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.accessToken", notNullValue()))
				.andExpect(jsonPath("$.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.expiresAt", notNullValue()))
				.andExpect(jsonPath("$.roles[0]").value("MERCHANT"));
	}

	@Test
	void us5_loginWithAWrongPasswordReturns401() throws Exception {
		mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content(credentials("marie", "wrong")))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
				.andExpect(jsonPath("$.message").value("Invalid username or password"));
	}

	@Test
	void us5_loginWithAnUnknownUserGivesTheSameAnswerAsAWrongPassword() throws Exception {
		// même message : on ne révèle pas quels comptes existent
		mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content(credentials("nobody", "whatever")))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.message").value("Invalid username or password"));
	}

	@Test
	void us5_loginWithoutPasswordReturns400() throws Exception {
		mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"username": "marie"}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void us5_aRequestWithoutTokenReturns401() throws Exception {
		mockMvc.perform(get("/api/products"))
				.andExpect(status().isUnauthorized())
				.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.path").value("/api/products"));
	}

	@Test
	void us5_aRequestWithAnInvalidTokenReturns401() throws Exception {
		mockMvc.perform(get("/api/products").header(HttpHeaders.AUTHORIZATION, "Bearer not.a.token"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

	@Test
	void us5_aRequestWithAnExpiredTokenReturns401() throws Exception {
		Instant twoHoursAgo = Instant.now().minusSeconds(7200);
		JwtClaimsSet claims = JwtClaimsSet.builder().subject("marie").issuedAt(twoHoursAgo)
				.expiresAt(twoHoursAgo.plusSeconds(3600)).claim("roles", List.of("MERCHANT")).build();
		String expired = jwtEncoder
				.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
				.getTokenValue();

		mockMvc.perform(get("/api/products").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}

	@Test
	void us5_aValidTokenOpensTheApi() throws Exception {
		mockMvc.perform(get("/api/products").header(HttpHeaders.AUTHORIZATION, bearer("client", "client123")))
				.andExpect(status().isOk());
	}

	// --- US 4 : autorisation par rôle ---

	@Test
	void us4_aSimpleUserCannotCreateAProduct() throws Exception {
		mockMvc.perform(post("/api/products").header(HttpHeaders.AUTHORIZATION, bearer("client", "client123"))
				.contentType(MediaType.APPLICATION_JSON).content(NEW_PRODUCT))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"))
				.andExpect(jsonPath("$.message").value("You do not have permission to perform this action"))
				.andExpect(jsonPath("$.status").value(403));
	}

	@Test
	void us4_aSimpleUserCannotRecordASale() throws Exception {
		mockMvc.perform(post("/api/sales").header(HttpHeaders.AUTHORIZATION, bearer("client", "client123"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"lines": [{"productId": 1, "quantity": 1}]}
						"""))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));
	}

	@Test
	void us4_aSimpleUserCannotReadTheSales() throws Exception {
		mockMvc.perform(get("/api/sales").header(HttpHeaders.AUTHORIZATION, bearer("client", "client123")))
				.andExpect(status().isForbidden());
	}

	@Test
	void us4_theMerchantCanReadTheSales() throws Exception {
		mockMvc.perform(get("/api/sales").header(HttpHeaders.AUTHORIZATION, bearer("marie", "marie123")))
				.andExpect(status().isOk());
	}

	@Test
	void us4_onlyAnAdministratorCanDeleteAProduct() throws Exception {
		mockMvc.perform(delete("/api/products/1").header(HttpHeaders.AUTHORIZATION, bearer("marie", "marie123")))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));
	}

	@Test
	void us4_onlyAnAdministratorCanForceARetraining() throws Exception {
		mockMvc.perform(
				post("/api/recommendations/retrain").header(HttpHeaders.AUTHORIZATION, bearer("marie", "marie123")))
				.andExpect(status().isForbidden());
		mockMvc.perform(
				post("/api/recommendations/retrain").header(HttpHeaders.AUTHORIZATION, bearer("admin", "admin123")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.productCount").value(10))
				.andExpect(jsonPath("$.purchaseCount").value(22));
	}

	// --- US 6 : erreurs normalisées ---

	@Test
	void us6_deletingAProductThatAppearsInSalesReturns409() throws Exception {
		mockMvc.perform(delete("/api/products/1").header(HttpHeaders.AUTHORIZATION, bearer("admin", "admin123")))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("CONFLICT"))
				.andExpect(jsonPath("$.status").value(409));

		// et le produit est toujours là
		mockMvc.perform(get("/api/products/1").header(HttpHeaders.AUTHORIZATION, bearer("admin", "admin123")))
				.andExpect(status().isOk());
	}

	@Test
	void us6_anUnknownAddressReturns404InTheSameFormat() throws Exception {
		mockMvc.perform(get("/api/does-not-exist").header(HttpHeaders.AUTHORIZATION, bearer("admin", "admin123")))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
	}

	@Test
	void us6_anUnsupportedMethodReturns405InTheSameFormat() throws Exception {
		mockMvc.perform(delete("/api/sales/1").header(HttpHeaders.AUTHORIZATION, bearer("admin", "admin123")))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
	}

	@Test
	void anythingOutsideTheApiIsClosed() throws Exception {
		mockMvc.perform(get("/h2-console").header(HttpHeaders.AUTHORIZATION, bearer("admin", "admin123")))
				.andExpect(status().isForbidden());
	}

	private static String credentials(String username, String password) {
		return "{\"username\": \"" + username + "\", \"password\": \"" + password + "\"}";
	}

	/** Se connecte et rend la valeur de l'en-tête Authorization. */
	private String bearer(String username, String password) throws Exception {
		String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content(credentials(username, password)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return "Bearer " + JsonPath.read(body, "$.accessToken");
	}

}
