package com.shopwise.app.recommendation.engine;

/** Un produit acheté dans une vente : la donnée d'apprentissage élémentaire. */
public record PurchasedItem(Long saleId, Long productId, int quantity) {
}
