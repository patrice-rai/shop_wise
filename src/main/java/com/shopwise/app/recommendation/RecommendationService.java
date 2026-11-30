package com.shopwise.app.recommendation;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.shopwise.app.event.SaleCreatedEvent;
import com.shopwise.app.exception.InvalidRequestException;
import com.shopwise.app.exception.NotFoundException;
import com.shopwise.app.recommendation.engine.CatalogItem;
import com.shopwise.app.recommendation.engine.RecommendationModel;
import com.shopwise.app.recommendation.engine.RecommendationTrainer;
import com.shopwise.app.recommendation.engine.ScoredProduct;
import com.shopwise.app.recommendation.port.CatalogPort;
import com.shopwise.app.recommendation.port.SalesHistoryPort;

/**
 * Orchestre le module : quand réapprendre, et comment répondre.
 * <p>
 * Le modèle est gardé en mémoire. Il est réappris dans trois cas : une vente
 * vient d'être enregistrée, il est plus vieux que la durée de vie configurée
 * (pour suivre les changements du catalogue), ou un administrateur le demande.
 */
@Service
public class RecommendationService {

	static final int MAX_LIMIT = 50;

	private final CatalogPort catalogPort;
	private final SalesHistoryPort salesHistoryPort;
	private final RecommendationTrainer trainer;
	private final Duration modelTtl;
	private final Clock clock;

	private volatile TrainedModel current;
	private volatile boolean stale = true;

	@Autowired
	public RecommendationService(CatalogPort catalogPort, SalesHistoryPort salesHistoryPort,
			RecommendationTrainer trainer,
			@Value("${shopwise.recommendation.model-ttl:PT1M}") Duration modelTtl) {
		this(catalogPort, salesHistoryPort, trainer, modelTtl, Clock.systemUTC());
	}

	RecommendationService(CatalogPort catalogPort, SalesHistoryPort salesHistoryPort, RecommendationTrainer trainer,
			Duration modelTtl, Clock clock) {
		this.catalogPort = catalogPort;
		this.salesHistoryPort = salesHistoryPort;
		this.trainer = trainer;
		this.modelTtl = modelTtl;
		this.clock = clock;
	}

	/** Produits à proposer avec un produit donné (US 7). */
	public List<RecommendationResponse> similarProducts(Long productId, int limit) {
		checkLimit(limit);
		TrainedModel trained = model();
		if (!trained.model().knows(productId)) {
			// peut-être un produit créé depuis le dernier apprentissage : on réapprend une fois
			trained = retrain();
			if (!trained.model().knows(productId)) {
				throw new NotFoundException("Product not found: " + productId);
			}
		}
		return toResponses(trained, trained.model().similarTo(productId, limit));
	}

	/** Meilleures ventes du commerce (US 7). */
	public List<RecommendationResponse> bestSellers(int limit) {
		checkLimit(limit);
		TrainedModel trained = model();
		return toResponses(trained, trained.model().bestSellers(limit));
	}

	/** Force un nouvel apprentissage et dit sur quelles données il a porté. */
	public synchronized TrainedModel retrain() {
		List<CatalogItem> catalog = catalogPort.findAllItems();
		var history = salesHistoryPort.findAllPurchasedItems();
		stale = false; // avant l'apprentissage : une vente arrivée pendant le calcul le relancera
		RecommendationModel model = trainer.train(catalog, history);
		Map<Long, CatalogItem> byId = catalog.stream().collect(Collectors.toMap(CatalogItem::id, Function.identity()));
		current = new TrainedModel(model, byId, history.size(), clock.instant());
		return current;
	}

	/** Une vente validée rend le modèle périmé ; il sera réappris à la prochaine demande. */
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
	public void onSaleCreated(SaleCreatedEvent event) {
		stale = true;
	}

	private TrainedModel model() {
		TrainedModel trained = current;
		if (trained == null || stale || trained.trainedAt().plus(modelTtl).isBefore(clock.instant())) {
			return retrain();
		}
		return trained;
	}

	private static void checkLimit(int limit) {
		if (limit < 1 || limit > MAX_LIMIT) {
			throw new InvalidRequestException("limit must be between 1 and " + MAX_LIMIT);
		}
	}

	private static List<RecommendationResponse> toResponses(TrainedModel trained, List<ScoredProduct> scored) {
		return scored.stream().map(product -> {
			CatalogItem item = trained.catalog().get(product.productId());
			double rounded = Math.round(product.score() * 10_000.0) / 10_000.0;
			return new RecommendationResponse(item.id(), item.name(), item.price(), rounded, product.reason());
		}).toList();
	}

	/** Un modèle appris et la photo du catalogue sur laquelle il a été appris. */
	public record TrainedModel(RecommendationModel model, Map<Long, CatalogItem> catalog, int purchaseCount,
			Instant trainedAt) {
	}

}
