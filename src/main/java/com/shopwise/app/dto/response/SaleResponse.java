package com.shopwise.app.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Détail complet d'une vente (US 3). */
public record SaleResponse(
		Long id,
		LocalDateTime soldAt,
		String createdBy,
		BigDecimal totalAmount,
		List<SaleLineResponse> lines) {
}
