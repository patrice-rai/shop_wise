package com.shopwise.app.dto.request;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.PastOrPresent;

/**
 * Demande d'enregistrement d'une vente.
 *
 * @param lines  les lignes de la vente (au moins une)
 * @param soldAt date de la vente ; si elle est absente, on prend l'instant présent
 */
public record CreateSaleRequest(
		@NotEmpty(message = "a sale must contain at least one line") List<@Valid @jakarta.validation.constraints.NotNull SaleLineRequest> lines,
		@PastOrPresent LocalDateTime soldAt) {
}
