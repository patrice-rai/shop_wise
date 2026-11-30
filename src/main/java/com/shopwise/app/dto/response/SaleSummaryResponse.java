package com.shopwise.app.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Informations principales d'une vente, pour la liste (US 2). */
public record SaleSummaryResponse(
		Long id,
		LocalDateTime soldAt,
		BigDecimal totalAmount,
		int lineCount,
		int itemCount) {
}
