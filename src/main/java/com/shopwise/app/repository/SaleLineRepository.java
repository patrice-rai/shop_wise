package com.shopwise.app.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.shopwise.app.entity.SaleLine;

@Repository
public interface SaleLineRepository extends JpaRepository<SaleLine, Long> {

	/** Vue légère d'une ligne de vente : seulement ce dont l'apprentissage a besoin. */
	interface PurchaseView {
		Long getSaleId();

		Long getProductId();

		Integer getQuantity();
	}

	@Query("select l.sale.id as saleId, l.product.id as productId, l.quantity as quantity from SaleLine l")
	List<PurchaseView> findAllPurchases();

}
