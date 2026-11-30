package com.shopwise.app.recommendation.adapter;

import java.util.List;

import org.springframework.stereotype.Component;

import com.shopwise.app.recommendation.engine.PurchasedItem;
import com.shopwise.app.recommendation.port.SalesHistoryPort;
import com.shopwise.app.repository.SaleLineRepository;

/** Lit l'historique des ventes dans la base relationnelle. */
@Component
public class JpaSalesHistoryAdapter implements SalesHistoryPort {

	private final SaleLineRepository saleLineRepository;

	public JpaSalesHistoryAdapter(SaleLineRepository saleLineRepository) {
		this.saleLineRepository = saleLineRepository;
	}

	@Override
	public List<PurchasedItem> findAllPurchasedItems() {
		return saleLineRepository.findAllPurchases().stream()
				.map(view -> new PurchasedItem(view.getSaleId(), view.getProductId(), view.getQuantity()))
				.toList();
	}

}
