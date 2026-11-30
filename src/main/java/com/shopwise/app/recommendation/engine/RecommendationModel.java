package com.shopwise.app.recommendation.engine;

import java.util.List;

/** Le résultat d'un apprentissage : un modèle figé qu'on interroge sans le modifier. */
public interface RecommendationModel {

	/** Vrai si le produit faisait partie du catalogue au moment de l'apprentissage. */
	boolean knows(Long productId);

	/** Les produits à proposer avec celui-ci, du plus pertinent au moins pertinent. */
	List<ScoredProduct> similarTo(Long productId, int limit);

	/** Les meilleures ventes, en nombre d'unités vendues. */
	List<ScoredProduct> bestSellers(int limit);

}
