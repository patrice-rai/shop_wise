package com.shopwise.app.api;

import static com.shopwise.app.api.ApiTestSupport.asMerchant;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

/** Tests d'API du module de ventes : une vraie requête HTTP traverse toutes les couches (US 1 à 3). */
@Tag("api")
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SaleApiTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void us1_aSaleWithSeveralProductsIsRecordedAndItsTotalIsComputed() throws Exception {
		mockMvc.perform(post("/api/sales").with(asMerchant())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"lines": [
						  {"productId": 1, "quantity": 2},
						  {"productId": 6, "quantity": 1, "unitPrice": 25.00}
						]}
						"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id", notNullValue()))
				.andExpect(jsonPath("$.soldAt", notNullValue()))
				.andExpect(jsonPath("$.createdBy").value("marie"))
				.andExpect(jsonPath("$.totalAmount").value(2024.98))
				.andExpect(jsonPath("$.lines", hasSize(2)))
				.andExpect(jsonPath("$.lines[0].productName").value("iPhone 15"))
				.andExpect(jsonPath("$.lines[0].unitPrice").value(999.99))
				.andExpect(jsonPath("$.lines[0].lineTotal").value(1999.98))
				.andExpect(jsonPath("$.lines[1].unitPrice").value(25.00));
	}

	@Test
	void us1_theRecordedSaleCanBeReadBack() throws Exception {
		Number id = createSale();

		mockMvc.perform(get("/api/sales/" + id).with(asMerchant()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(id))
				.andExpect(jsonPath("$.totalAmount").value(1024.89));
	}

	@Test
	void us2_salesAreListedMostRecentFirst() throws Exception {
		Number id = createSale();

		mockMvc.perform(get("/api/sales").with(asMerchant()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$", hasSize(9)))
				// la vente du jour passe devant les huit ventes de démonstration
				.andExpect(jsonPath("$[0].id").value(id))
				.andExpect(jsonPath("$[0].totalAmount").value(1024.89))
				.andExpect(jsonPath("$[0].lineCount").value(2))
				.andExpect(jsonPath("$[0].itemCount").value(2))
				// puis celle d'hier, et tout à la fin la plus ancienne
				.andExpect(jsonPath("$[1].id").value(8))
				.andExpect(jsonPath("$[8].id").value(1));
	}

	@Test
	void us3_theDetailShowsLinesQuantitiesUnitPricesAndTotal() throws Exception {
		mockMvc.perform(get("/api/sales/8").with(asMerchant()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalAmount").value(2599.69))
				.andExpect(jsonPath("$.lines", hasSize(3)))
				.andExpect(jsonPath("$.lines[?(@.productId == 7)].quantity").value(2))
				.andExpect(jsonPath("$.lines[?(@.productId == 7)].unitPrice").value(24.9))
				.andExpect(jsonPath("$.lines[?(@.productId == 7)].lineTotal").value(49.8));
	}

	@Test
	void us3_anUnknownSaleGivesAClearError() throws Exception {
		mockMvc.perform(get("/api/sales/9999").with(asMerchant()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"))
				.andExpect(jsonPath("$.message").value("Sale not found: 9999"))
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.path").value("/api/sales/9999"))
				.andExpect(jsonPath("$.timestamp", notNullValue()));
	}

	@Test
	void aSaleWithoutLineIsRejected() throws Exception {
		mockMvc.perform(post("/api/sales").with(asMerchant())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"lines": []}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.details.lines").value("a sale must contain at least one line"));
	}

	@Test
	void aLineWithAZeroQuantityIsRejected() throws Exception {
		mockMvc.perform(post("/api/sales").with(asMerchant())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"lines": [{"productId": 1, "quantity": 0}]}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.details['lines[0].quantity']", notNullValue()));
	}

	@Test
	void aSaleOfAnUnknownProductIsRejected() throws Exception {
		mockMvc.perform(post("/api/sales").with(asMerchant())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"lines": [{"productId": 9999, "quantity": 1}]}
						"""))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"))
				.andExpect(jsonPath("$.message").value("Product not found: 9999"));
	}

	@Test
	void aBodyThatIsNotJsonIsRejected() throws Exception {
		mockMvc.perform(post("/api/sales").with(asMerchant())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{ this is not json"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
	}

	@Test
	void anIdentifierThatIsNotANumberIsRejected() throws Exception {
		mockMvc.perform(get("/api/sales/abc").with(asMerchant()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
	}

	/** Enregistre une vente d'un iPhone et d'un chargeur (999,99 + 24,90) et rend son identifiant. */
	private Number createSale() throws Exception {
		String body = mockMvc.perform(post("/api/sales").with(asMerchant())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"lines": [{"productId": 1, "quantity": 1}, {"productId": 7, "quantity": 1}]}
						"""))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.id");
	}

}
