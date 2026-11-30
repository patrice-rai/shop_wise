package com.shopwise.app.recommendation.port;

import java.util.List;

import com.shopwise.app.recommendation.engine.CatalogItem;

/** Ce dont le module de recommandation a besoin du catalogue, et rien de plus. */
public interface CatalogPort {

	List<CatalogItem> findAllItems();

}
