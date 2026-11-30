package com.shopwise.app.event;

/**
 * Publié quand une vente vient d'être enregistrée.
 * <p>
 * Le module de ventes ne connaît pas ceux qui écoutent : aujourd'hui le
 * module de recommandation, demain les stocks ou la fidélité.
 */
public record SaleCreatedEvent(Long saleId) {
}
