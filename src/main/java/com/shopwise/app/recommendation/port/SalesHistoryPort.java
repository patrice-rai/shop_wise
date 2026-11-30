package com.shopwise.app.recommendation.port;

import java.util.List;

import com.shopwise.app.recommendation.engine.PurchasedItem;

/**
 * Ce dont le module de recommandation a besoin des ventes. Pour brancher une
 * nouvelle source de données (US 8), il suffit d'écrire une autre
 * implémentation de cette interface.
 */
public interface SalesHistoryPort {

	List<PurchasedItem> findAllPurchasedItems();

}
