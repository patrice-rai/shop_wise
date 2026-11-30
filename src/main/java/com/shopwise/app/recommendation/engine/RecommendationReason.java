package com.shopwise.app.recommendation.engine;

/** Pourquoi un produit est recommandé : on l'explique au commerçant. */
public enum RecommendationReason {
	/** Le produit se retrouve souvent dans les mêmes tickets. */
	FREQUENTLY_BOUGHT_TOGETHER,
	/** Pas assez de ventes : le produit ressemble par son nom et sa description. */
	SIMILAR_PRODUCT,
	/** Le produit fait partie des meilleures ventes. */
	BEST_SELLER
}
