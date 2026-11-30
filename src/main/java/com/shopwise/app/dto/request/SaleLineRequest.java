package com.shopwise.app.dto.request;

import java.math.BigDecimal;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Une ligne de la vente à enregistrer.
 *
 * @param productId identifiant du produit vendu
 * @param quantity  quantité vendue, strictement positive
 * @param unitPrice prix unitaire appliqué ; s'il est absent, on prend le prix
 *                  du catalogue au moment de la vente
 */
public record SaleLineRequest(
		@NotNull Long productId,
		@NotNull @Positive Integer quantity,
		@PositiveOrZero BigDecimal unitPrice) {
}
