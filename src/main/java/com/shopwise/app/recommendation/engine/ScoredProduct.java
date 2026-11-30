package com.shopwise.app.recommendation.engine;

/** Un produit recommandé, avec sa note (plus elle est haute, mieux c'est). */
public record ScoredProduct(Long productId, double score, RecommendationReason reason) {
}
