package com.shopwise.app.recommendation.engine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.math3.linear.RealVector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Apprentissage hybride : filtrage collaboratif entre produits, complété par
 * la ressemblance des textes quand un produit a trop peu de ventes.
 *
 * <ol>
 * <li><b>Filtrage collaboratif</b> : deux produits sont proches s'ils
 * apparaissent dans les mêmes tickets. Mesure : cosinus entre leurs colonnes
 * de la matrice ticket × produit, soit co(i,j) / √(n(i) × n(j)).</li>
 * <li><b>Contenu</b> : cosinus entre les vecteurs TF-IDF du nom et de la
 * description.</li>
 * <li><b>Mélange</b> : note = α × collaboratif + (1 − α) × contenu, avec
 * α = n(i) / (n(i) + k). Plus un produit a de ventes, plus on fait confiance
 * aux ventes ; un produit tout neuf (n = 0) s'appuie seulement sur son texte.
 * C'est la réponse au « démarrage à froid ».</li>
 * </ol>
 */
@Component
public class HybridRecommendationTrainer implements RecommendationTrainer {

	private final double smoothing;

	/**
	 * @param smoothing le k de la formule : nombre de ventes à partir duquel les
	 *                  ventes pèsent autant que le texte
	 */
	public HybridRecommendationTrainer(@Value("${shopwise.recommendation.smoothing:3}") double smoothing) {
		if (smoothing <= 0) {
			throw new IllegalArgumentException("smoothing must be positive");
		}
		this.smoothing = smoothing;
	}

	@Override
	public RecommendationModel train(List<CatalogItem> catalog, List<PurchasedItem> history) {
		List<CatalogItem> items = catalog.stream().sorted(Comparator.comparing(CatalogItem::id)).toList();
		int n = items.size();
		Map<Long, Integer> indexOf = new HashMap<>();
		for (int i = 0; i < n; i++) {
			indexOf.put(items.get(i).id(), i);
		}

		// 1. regrouper l'historique en tickets et compter les unités vendues
		Map<Long, Set<Integer>> baskets = new HashMap<>();
		long[] unitsSold = new long[n];
		for (PurchasedItem purchase : history) {
			Integer index = indexOf.get(purchase.productId());
			if (index == null) {
				continue; // produit retiré du catalogue depuis
			}
			baskets.computeIfAbsent(purchase.saleId(), id -> new HashSet<>()).add(index);
			unitsSold[index] += purchase.quantity();
		}

		// 2. support (nombre de tickets par produit) et co-occurrences
		int[] support = new int[n];
		int[][] together = new int[n][n];
		for (Set<Integer> basket : baskets.values()) {
			for (int i : basket) {
				support[i]++;
				for (int j : basket) {
					if (i != j) {
						together[i][j]++;
					}
				}
			}
		}

		// 3. vecteurs de texte
		List<RealVector> textVectors = TfIdfVectorizer.vectorize(items.stream().map(CatalogItem::text).toList());

		// 4. pour chaque produit, classer tous les autres
		Map<Long, List<ScoredProduct>> neighbours = new HashMap<>();
		for (int i = 0; i < n; i++) {
			double alpha = support[i] / (support[i] + smoothing);
			List<ScoredProduct> ranked = new ArrayList<>();
			for (int j = 0; j < n; j++) {
				if (i == j) {
					continue;
				}
				double collaborative = together[i][j] == 0 ? 0
						: together[i][j] / Math.sqrt((double) support[i] * support[j]);
				double content = TfIdfVectorizer.cosine(textVectors.get(i), textVectors.get(j));
				double score = alpha * collaborative + (1 - alpha) * content;
				if (score > 0) {
					RecommendationReason reason = collaborative > 0 ? RecommendationReason.FREQUENTLY_BOUGHT_TOGETHER
							: RecommendationReason.SIMILAR_PRODUCT;
					ranked.add(new ScoredProduct(items.get(j).id(), score, reason));
				}
			}
			ranked.sort(BY_SCORE_THEN_ID);
			neighbours.put(items.get(i).id(), List.copyOf(ranked));
		}

		// 5. meilleures ventes, notées de 0 à 1 par rapport au premier
		long best = 0;
		for (long units : unitsSold) {
			best = Math.max(best, units);
		}
		List<ScoredProduct> bestSellers = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			if (unitsSold[i] > 0) {
				bestSellers.add(new ScoredProduct(items.get(i).id(), (double) unitsSold[i] / best,
						RecommendationReason.BEST_SELLER));
			}
		}
		bestSellers.sort(BY_SCORE_THEN_ID);

		return new HybridRecommendationModel(neighbours, List.copyOf(bestSellers));
	}

	/** Note décroissante ; à note égale, l'identifiant départage pour un résultat stable. */
	private static final Comparator<ScoredProduct> BY_SCORE_THEN_ID = Comparator
			.comparingDouble(ScoredProduct::score).reversed().thenComparing(ScoredProduct::productId);

	/** Le modèle appris : de simples listes déjà triées, donc une lecture immédiate. */
	private record HybridRecommendationModel(Map<Long, List<ScoredProduct>> neighbours,
			List<ScoredProduct> bestSellers) implements RecommendationModel {

		@Override
		public boolean knows(Long productId) {
			return neighbours.containsKey(productId);
		}

		@Override
		public List<ScoredProduct> similarTo(Long productId, int limit) {
			return neighbours.getOrDefault(productId, List.of()).stream().limit(limit).toList();
		}

		@Override
		public List<ScoredProduct> bestSellers(int limit) {
			return bestSellers.stream().limit(limit).toList();
		}

	}

}
