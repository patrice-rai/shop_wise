package com.shopwise.app.recommendation.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class HybridRecommendationTrainerTest {

	private final HybridRecommendationTrainer trainer = new HybridRecommendationTrainer(3);

	private final List<CatalogItem> catalog = List.of(
			item(1, "Coffee", "ground arabica"),
			item(2, "Filters", "paper cones"),
			item(3, "Sugar", "white cubes"),
			item(4, "Hammer", "steel tool"));

	@Test
	void productsBoughtTogetherMostOftenComeFirst() {
		List<PurchasedItem> history = baskets(
				new long[] { 1, 2 }, new long[] { 1, 2 }, new long[] { 1, 2 }, new long[] { 1, 3 });

		List<ScoredProduct> similar = trainer.train(catalog, history).similarTo(1L, 10);

		assertThat(similar).extracting(ScoredProduct::productId).containsExactly(2L, 3L);
		assertThat(similar.get(0).reason()).isEqualTo(RecommendationReason.FREQUENTLY_BOUGHT_TOGETHER);
		assertThat(similar.get(0).score()).isGreaterThan(similar.get(1).score());
	}

	@Test
	void theCollaborativeScoreIsTheCosineBetweenTheTwoProducts() {
		// café dans 4 tickets, filtres dans 3, ensemble 3 fois : 3 / racine(4 x 3)
		List<PurchasedItem> history = baskets(
				new long[] { 1, 2 }, new long[] { 1, 2 }, new long[] { 1, 2 }, new long[] { 1, 3 });

		ScoredProduct filters = trainer.train(catalog, history).similarTo(1L, 1).get(0);

		double cosine = 3 / Math.sqrt(4 * 3);
		double alpha = 4 / (4 + 3.0); // 4 ventes, k = 3 ; les textes n'ont aucun mot commun
		assertThat(filters.score()).isCloseTo(alpha * cosine, within(1e-9));
	}

	@Test
	void aProductNeverSoldIsRecommendedFromItsText() {
		List<CatalogItem> juices = List.of(
				item(1, "Apple juice", "organic pressed apple"),
				item(2, "Apple cider", "sparkling apple drink"),
				item(3, "Hammer", "steel tool"));

		List<ScoredProduct> similar = trainer.train(juices, List.of()).similarTo(1L, 10);

		assertThat(similar).extracting(ScoredProduct::productId).containsExactly(2L);
		assertThat(similar.get(0).reason()).isEqualTo(RecommendationReason.SIMILAR_PRODUCT);
	}

	@Test
	void theMoreAProductSellsTheMoreSalesWeighAgainstText() {
		List<CatalogItem> items = List.of(
				item(1, "Apple juice", "organic"),
				item(2, "Apple cider", "organic"), // ressemble au 1 par le texte
				item(3, "Paper cups", "pack")); // acheté avec le 1
		List<PurchasedItem> few = baskets(new long[] { 1, 3 });
		List<PurchasedItem> many = new ArrayList<>();
		for (int sale = 1; sale <= 30; sale++) {
			many.add(new PurchasedItem((long) sale, 1L, 1));
			many.add(new PurchasedItem((long) sale, 3L, 1));
		}

		// une seule vente : le texte domine encore ; trente ventes : les achats dominent
		assertThat(trainer.train(items, few).similarTo(1L, 1).get(0).productId()).isEqualTo(2L);
		assertThat(trainer.train(items, many).similarTo(1L, 1).get(0).productId()).isEqualTo(3L);
	}

	@Test
	void scoresStayBetweenZeroAndOneAndAProductIsNeverRecommendedWithItself() {
		List<PurchasedItem> history = baskets(new long[] { 1, 2, 3 }, new long[] { 1, 2 }, new long[] { 2, 4 });

		RecommendationModel model = trainer.train(catalog, history);

		for (CatalogItem item : catalog) {
			assertThat(model.similarTo(item.id(), 10)).allSatisfy(scored -> {
				assertThat(scored.productId()).isNotEqualTo(item.id());
				assertThat(scored.score()).isGreaterThan(0).isLessThanOrEqualTo(1.0 + 1e-9);
			});
		}
	}

	@Test
	void theLimitIsRespected() {
		List<PurchasedItem> history = baskets(new long[] { 1, 2, 3, 4 });

		assertThat(trainer.train(catalog, history).similarTo(1L, 2)).hasSize(2);
	}

	@Test
	void equalScoresAreOrderedByIdSoThatTheResultIsStable() {
		List<PurchasedItem> history = baskets(new long[] { 1, 2, 3 });

		assertThat(trainer.train(catalog, history).similarTo(1L, 10)).extracting(ScoredProduct::productId)
				.containsExactly(2L, 3L);
	}

	@Test
	void bestSellersAreRankedByUnitsSold() {
		List<PurchasedItem> history = List.of(
				new PurchasedItem(1L, 1L, 2), new PurchasedItem(1L, 2L, 5), new PurchasedItem(2L, 2L, 5),
				new PurchasedItem(2L, 3L, 1));

		List<ScoredProduct> best = trainer.train(catalog, history).bestSellers(10);

		assertThat(best).extracting(ScoredProduct::productId).containsExactly(2L, 1L, 3L);
		assertThat(best.get(0).score()).isEqualTo(1.0);
		assertThat(best.get(1).score()).isCloseTo(0.2, within(1e-9));
		assertThat(best).allSatisfy(scored -> assertThat(scored.reason()).isEqualTo(RecommendationReason.BEST_SELLER));
	}

	@Test
	void withoutAnySaleThereIsNoBestSeller() {
		assertThat(trainer.train(catalog, List.of()).bestSellers(5)).isEmpty();
	}

	@Test
	void salesOfProductsRemovedFromTheCatalogueAreIgnored() {
		List<PurchasedItem> history = List.of(new PurchasedItem(1L, 1L, 1), new PurchasedItem(1L, 999L, 1));

		RecommendationModel model = trainer.train(catalog, history);

		assertThat(model.knows(999L)).isFalse();
		assertThat(model.bestSellers(10)).extracting(ScoredProduct::productId).containsExactly(1L);
	}

	@Test
	void anUnknownProductHasNoRecommendation() {
		RecommendationModel model = trainer.train(catalog, List.of());

		assertThat(model.knows(1L)).isTrue();
		assertThat(model.similarTo(999L, 5)).isEmpty();
	}

	@Test
	void theSmoothingMustBePositive() {
		assertThatThrownBy(() -> new HybridRecommendationTrainer(0)).isInstanceOf(IllegalArgumentException.class);
	}

	private static CatalogItem item(long id, String name, String description) {
		return new CatalogItem(id, name, description, BigDecimal.TEN);
	}

	/** Un ticket par tableau ; chaque produit du tableau y est acheté une fois. */
	private static List<PurchasedItem> baskets(long[]... baskets) {
		List<PurchasedItem> history = new ArrayList<>();
		for (int sale = 0; sale < baskets.length; sale++) {
			for (long productId : baskets[sale]) {
				history.add(new PurchasedItem((long) sale + 1, productId, 1));
			}
		}
		return history;
	}

}
