package com.shopwise.app.entity;

/**
 * Rôles de l'application.
 * <ul>
 * <li>ADMIN : tout, y compris la suppression d'un produit ;</li>
 * <li>MERCHANT : le commerçant, qui gère son catalogue et ses ventes ;</li>
 * <li>USER : lecture seule du catalogue et des recommandations.</li>
 * </ul>
 */
public enum Role {
	ADMIN, MERCHANT, USER
}
