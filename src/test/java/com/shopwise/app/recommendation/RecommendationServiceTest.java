package com.shopwise.app.recommendation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.shopwise.app.event.SaleCreatedEvent;
import com.shopwise.app.exception.InvalidRequestException;
import com.shopwise.app.exception.NotFoundException;
import com.shopwise.app.recommendation.engine.CatalogItem;
import com.shopwise.app.recommendation.engine.HybridRecommendationTrainer;
import com.shopwise.app.recommendation.engine.PurchasedItem;
import com.shopwise.app.recommendation.engine.RecommendationModel;
import com.shopwise.app.recommendation.engine.RecommendationReason;
import com.shopwise.app.recommendation.engine.RecommendationTrainer;

/** Le service est testé sans Spring ni base : de fausses sources de données suffisent. */
@Tag("unit")
class RecommendationServiceTest {

	private final List<CatalogItem> catalog = new ArrayList<>(List.of(
			new CatalogItem(1L, "Coffee", "ground arabica", new BigDecimal("4.50")),
			new CatalogItem(2L, "Filters", "paper cones", new BigDecimal("2.10")),
			new CatalogItem(3L, "Sugar", "white cubes", new BigDecimal("1.80"))));
	private final List<PurchasedItem> history = new ArrayList<>(List.of(
			new PurchasedItem(1L, 1L, 1), new PurchasedItem(1L, 2L, 3)));

	private final MutableClock clock = new MutableClock();
	private final CountingTrainer trainer = new CountingTrainer();
	private final RecommendationService service = new RecommendationService(() -> List.copyOf(catalog),
			() -> List.copyOf(history), trainer, Duration.ofMinutes(1), clock);

	@Test
	void similarProductsCarryTheNameAndPriceOfTheCatalogue() {
		List<RecommendationResponse> recommendations = service.similarProducts(1L, 5);

		assertThat(recommendations).hasSize(1);
		RecommendationResponse filters = recommendations.get(0);
		assertThat(filters.productId()).isEqualTo(2L);
		assertThat(filters.name()).isEqualTo("Filters");
		assertThat(filters.price()).isEqualByComparingTo("2.10");
		assertThat(filters.reason()).isEqualTo(RecommendationReason.FREQUENTLY_BOUGHT_TOGETHER);
		assertThat(filters.score()).isEqualTo(0.25); // alpha 1/4 x cosinus 1
	}

	@Test
	void bestSellersAreReturned() {
		assertThat(service.bestSellers(5)).extracting(RecommendationResponse::productId).containsExactly(2L, 1L);
	}

	@Test
	void theModelIsTrainedOnceThenReused() {
		service.similarProducts(1L, 5);
		service.bestSellers(5);
		service.similarProducts(2L, 5);

		assertThat(trainer.count).isEqualTo(1);
	}

	@Test
	void aNewSaleMakesTheModelLearnAgain() {
		service.similarProducts(1L, 5);
		history.add(new PurchasedItem(2L, 1L, 1));
		history.add(new PurchasedItem(2L, 3L, 1));

		service.onSaleCreated(new SaleCreatedEvent(2L));

		assertThat(service.similarProducts(1L, 5)).extracting(RecommendationResponse::productId)
				.containsExactlyInAnyOrder(2L, 3L);
		assertThat(trainer.count).isEqualTo(2);
	}

	@Test
	void theModelIsLearntAgainWhenItIsTooOld() {
		service.bestSellers(5);
		clock.advance(Duration.ofSeconds(61));

		service.bestSellers(5);

		assertThat(trainer.count).isEqualTo(2);
	}

	@Test
	void aProductCreatedAfterTheLastTrainingIsFoundThanksToARetrain() {
		service.bestSellers(5);
		catalog.add(new CatalogItem(4L, "Decaf coffee", "ground arabica", new BigDecimal("4.90")));

		List<RecommendationResponse> recommendations = service.similarProducts(4L, 5);

		// jamais vendu : recommandé par ressemblance de texte avec le café
		assertThat(recommendations.get(0).productId()).isEqualTo(1L);
		assertThat(recommendations.get(0).reason()).isEqualTo(RecommendationReason.SIMILAR_PRODUCT);
	}

	@Test
	void anUnknownProductIsReportedAsNotFound() {
		assertThatThrownBy(() -> service.similarProducts(99L, 5)).isInstanceOf(NotFoundException.class)
				.hasMessage("Product not found: 99");
	}

	@Test
	void theLimitMustBeBetweenOneAndFifty() {
		assertThatThrownBy(() -> service.similarProducts(1L, 0)).isInstanceOf(InvalidRequestException.class);
		assertThatThrownBy(() -> service.bestSellers(51)).isInstanceOf(InvalidRequestException.class);
	}

	@Test
	void retrainReportsWhatItLearntFrom() {
		RecommendationService.TrainedModel trained = service.retrain();

		assertThat(trained.catalog()).hasSize(3);
		assertThat(trained.purchaseCount()).isEqualTo(2);
		assertThat(trained.trainedAt()).isEqualTo(clock.instant());
	}

	/** Compte les apprentissages et délègue au vrai algorithme. */
	private static final class CountingTrainer implements RecommendationTrainer {
		private final RecommendationTrainer delegate = new HybridRecommendationTrainer(3);
		private int count;

		@Override
		public RecommendationModel train(List<CatalogItem> catalog, List<PurchasedItem> history) {
			count++;
			return delegate.train(catalog, history);
		}
	}

	/** Une horloge avancée à la main, pour tester la durée de vie sans attendre. */
	private static final class MutableClock extends Clock {
		private Instant now = Instant.parse("2026-01-01T10:00:00Z");

		void advance(Duration duration) {
			now = now.plus(duration);
		}

		@Override
		public Instant instant() {
			return now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneId.of("UTC");
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}
	}

}
