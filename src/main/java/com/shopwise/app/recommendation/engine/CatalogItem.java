package com.shopwise.app.recommendation.engine;

import java.math.BigDecimal;

/** Un produit du catalogue, vu par le moteur de recommandation. */
public record CatalogItem(Long id, String name, String description, BigDecimal price) {

	/** Le texte sur lequel on mesure la ressemblance entre deux produits. */
	public String text() {
		return description == null ? name : name + " " + description;
	}

}
