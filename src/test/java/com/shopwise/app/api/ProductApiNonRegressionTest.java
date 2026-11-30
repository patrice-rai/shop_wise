package com.shopwise.app.api;

import static com.shopwise.app.api.ApiTestSupport.asAdmin;
import static com.shopwise.app.api.ApiTestSupport.asMerchant;
import static com.shopwise.app.api.ApiTestSupport.asUser;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;

/**
 * Non-régression de l'API du catalogue : mêmes adresses, mêmes codes de
 * succès et mêmes champs qu'avant les évolutions. Deux changements voulus
 * seulement : il faut maintenant un jeton, et les erreurs ont le format
 * normalisé.
 */
@Tag("api")
@Tag("non-regression")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ProductApiNonRegressionTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void listReturnsTheCatalogue() throws Exception {
		mockMvc.perform(get("/api/products").with(asUser()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(4))))
				.andExpect(jsonPath("$[0].id").value(1))
				.andExpect(jsonPath("$[0].name").value("iPhone 15"))
				.andExpect(jsonPath("$[0].description").value("Latest Apple smartphone"))
				.andExpect(jsonPath("$[0].price").value(999.99))
				.andExpect(jsonPath("$[0].createdAt", notNullValue()))
				.andExpect(jsonPath("$[0].updatedAt", notNullValue()));
	}

	@Test
	void getByIdReturnsOneProduct() throws Exception {
		mockMvc.perform(get("/api/products/4").with(asUser()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(4))
				.andExpect(jsonPath("$.name").value("Dell XPS 13"))
				.andExpect(jsonPath("$.price").value(1299.99));
	}

	@Test
	void getByIdReturns404ForAnUnknownProduct() throws Exception {
		mockMvc.perform(get("/api/products/9999").with(asUser()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"))
				.andExpect(jsonPath("$.message").value("Product not found"));
	}

	@Test
	void createThenReadThenUpdateThenDelete() throws Exception {
		String created = mockMvc.perform(post("/api/products").with(asMerchant())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name": "Pixel 9", "description": "Google smartphone", "price": 799.00}
						"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id", notNullValue()))
				.andExpect(jsonPath("$.name").value("Pixel 9"))
				.andExpect(jsonPath("$.price").value(799.00))
				.andReturn().getResponse().getContentAsString();
		Number id = JsonPath.read(created, "$.id");

		mockMvc.perform(get("/api/products/" + id).with(asUser()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.description").value("Google smartphone"));

		mockMvc.perform(put("/api/products/" + id).with(asMerchant())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name": "Pixel 9 Pro", "description": "Google smartphone", "price": 999.00}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Pixel 9 Pro"))
				.andExpect(jsonPath("$.price").value(999.00));

		mockMvc.perform(delete("/api/products/" + id).with(asAdmin()))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/products/" + id).with(asUser()))
				.andExpect(status().isNotFound());
	}

	@Test
	void createRejectsAnInvalidProduct() throws Exception {
		mockMvc.perform(post("/api/products").with(asMerchant())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name": "", "price": -5}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.details.name", notNullValue()))
				.andExpect(jsonPath("$.details.price", notNullValue()));
	}

	@Test
	void updateReturns404ForAnUnknownProduct() throws Exception {
		mockMvc.perform(put("/api/products/9999").with(asMerchant())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"name": "Ghost", "price": 1}
						"""))
				.andExpect(status().isNotFound());
	}

	@Test
	void deleteReturns404ForAnUnknownProduct() throws Exception {
		mockMvc.perform(delete("/api/products/9999").with(asAdmin()))
				.andExpect(status().isNotFound());
	}

}
