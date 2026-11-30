package com.shopwise.app.recommendation;

import java.math.BigDecimal;

import com.shopwise.app.recommendation.engine.RecommendationReason;

/**
 * Une recommandation renvoyée par l'API.
 *
 * @param score  note entre 0 et 1, arrondie à quatre décimales
 * @param reason pourquoi ce produit est proposé
 */
public record RecommendationResponse(
		Long productId,
		String name,
		BigDecimal price,
		double score,
		RecommendationReason reason) {
}
