package com.shopwise.app.mapper;

import java.util.List;

import org.springframework.stereotype.Component;

import com.shopwise.app.dto.response.SaleLineResponse;
import com.shopwise.app.dto.response.SaleResponse;
import com.shopwise.app.dto.response.SaleSummaryResponse;
import com.shopwise.app.entity.Sale;
import com.shopwise.app.entity.SaleLine;

/**
 * Traduit les entités de vente en réponses de l'API.
 * <p>
 * Écrit à la main (et non avec MapStruct comme pour les produits) parce que
 * les réponses sont des records avec deux champs calculés : le code reste
 * court et lisible sans expression à interpréter.
 */
@Component
public class SaleMapper {

	public SaleResponse toResponse(Sale sale) {
		List<SaleLineResponse> lines = sale.getLines().stream().map(this::toLineResponse).toList();
		return new SaleResponse(sale.getId(), sale.getSoldAt(), sale.getCreatedBy(), sale.getTotalAmount(), lines);
	}

	public SaleSummaryResponse toSummary(Sale sale) {
		return new SaleSummaryResponse(sale.getId(), sale.getSoldAt(), sale.getTotalAmount(), sale.getLines().size(),
				sale.getTotalQuantity());
	}

	public List<SaleSummaryResponse> toSummaryList(List<Sale> sales) {
		return sales.stream().map(this::toSummary).toList();
	}

	private SaleLineResponse toLineResponse(SaleLine line) {
		return new SaleLineResponse(line.getProduct().getId(), line.getProductName(), line.getQuantity(),
				line.getUnitPrice(), line.getLineTotal());
	}

}
