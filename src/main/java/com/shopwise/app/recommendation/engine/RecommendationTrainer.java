package com.shopwise.app.recommendation.engine;

import java.util.List;

/**
 * Un algorithme d'apprentissage. Pour en essayer un autre (US 8), on écrit une
 * nouvelle implémentation : le service et l'API ne changent pas.
 */
public interface RecommendationTrainer {

	RecommendationModel train(List<CatalogItem> catalog, List<PurchasedItem> history);

}
