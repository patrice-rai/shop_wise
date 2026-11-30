package com.shopwise.app.api;

import static com.shopwise.app.api.ApiTestSupport.asMerchant;
import static com.shopwise.app.api.ApiTestSupport.asUser;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.shopwise.app.recommendation.RecommendationService;

/**
 * Tests d'API du module de recommandation (US 7), sur les données de
 * démonstration : l'iPhone est vendu trois fois, deux fois avec sa coque et
 * deux fois avec les AirPods.
 */
@Tag("api")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RecommendationApiTest {

	@Autowired
	private MockMvc mockMvc;
	@Autowired
	private RecommendationService recommendationService;

	@BeforeEach
	void learnFromTheCurrentData() {
		recommendationService.retrain();
	}

	@Test
	void us7_productsBoughtWithTheIphoneAreRecommended() throws Exception {
		mockMvc.perform(get("/api/recommendations/products/1").with(asMerchant()))
				.andExpect(status().isOk())
				// la coque : achetée avec l'iPhone ET proche par sa description
				.andExpect(jsonPath("$[0].productId").value(6))
				.andExpect(jsonPath("$[0].name").value("iPhone 15 Case"))
				.andExpect(jsonPath("$[0].price").value(29.9))
				.andExpect(jsonPath("$[0].reason").value("FREQUENTLY_BOUGHT_TOGETHER"))
				.andExpect(jsonPath("$[1].productId").value(5))
				.andExpect(jsonPath("$[*].productId", not(hasItem(1))));
	}

	@Test
	void us7_theLimitIsApplied() throws Exception {
		mockMvc.perform(get("/api/recommendations/products/1?limit=2").with(asUser()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(2)));
	}

	@Test
	void us7_bestSellersAreRankedByUnitsSold() throws Exception {
		mockMvc.perform(get("/api/recommendations/best-sellers?limit=3").with(asUser()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(3)))
				// le chargeur : quatre unités vendues
				.andExpect(jsonPath("$[0].productId").value(7))
				.andExpect(jsonPath("$[0].score").value(1.0))
				.andExpect(jsonPath("$[0].reason").value("BEST_SELLER"));
	}

	@Test
	void us7_aNewSaleChangesTheRecommendations() throws Exception {
		// trois ventes de plus où l'iPhone part avec la souris, jamais vue avec lui jusque-là
		for (int i = 0; i < 3; i++) {
			mockMvc.perform(post("/api/sales").with(asMerchant())
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
							{"lines": [{"productId": 1, "quantity": 1}, {"productId": 10, "quantity": 1}]}
							"""))
					.andExpect(status().isCreated());
		}
		recommendationService.retrain();

		mockMvc.perform(get("/api/recommendations/products/1?limit=10").with(asMerchant()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.productId == 10)].reason").value("FREQUENTLY_BOUGHT_TOGETHER"));
	}

	@Test
	void anUnknownProductReturns404() throws Exception {
		mockMvc.perform(get("/api/recommendations/products/9999").with(asUser()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
	}

	@Test
	void anInvalidLimitReturns400() throws Exception {
		mockMvc.perform(get("/api/recommendations/best-sellers?limit=0").with(asUser()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
				.andExpect(jsonPath("$.message").value("limit must be between 1 and 50"));
	}

	@Test
	void recommendationsNeedAToken() throws Exception {
		mockMvc.perform(get("/api/recommendations/best-sellers"))
				.andExpect(status().isUnauthorized());
	}

}
