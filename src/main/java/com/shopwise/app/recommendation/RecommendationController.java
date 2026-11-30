package com.shopwise.app.recommendation;

import java.time.Instant;
import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

	private final RecommendationService recommendationService;

	public RecommendationController(RecommendationService recommendationService) {
		this.recommendationService = recommendationService;
	}

	/** « Les clients qui achètent ce produit prennent aussi… » */
	@GetMapping("/products/{productId}")
	public ResponseEntity<List<RecommendationResponse>> similarProducts(@PathVariable Long productId,
			@RequestParam(defaultValue = "5") int limit) {
		return ResponseEntity.ok(recommendationService.similarProducts(productId, limit));
	}

	/** Les meilleures ventes du commerce. */
	@GetMapping("/best-sellers")
	public ResponseEntity<List<RecommendationResponse>> bestSellers(@RequestParam(defaultValue = "5") int limit) {
		return ResponseEntity.ok(recommendationService.bestSellers(limit));
	}

	/** Réapprentissage forcé (administrateur). */
	@PostMapping("/retrain")
	public ResponseEntity<TrainingReport> retrain() {
		RecommendationService.TrainedModel trained = recommendationService.retrain();
		return ResponseEntity
				.ok(new TrainingReport(trained.catalog().size(), trained.purchaseCount(), trained.trainedAt()));
	}

	public record TrainingReport(int productCount, int purchaseCount, Instant trainedAt) {
	}

}
