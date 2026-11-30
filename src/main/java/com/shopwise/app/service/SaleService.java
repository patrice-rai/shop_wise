package com.shopwise.app.service;

import java.util.List;

import com.shopwise.app.dto.request.CreateSaleRequest;
import com.shopwise.app.dto.response.SaleResponse;
import com.shopwise.app.dto.response.SaleSummaryResponse;

public interface SaleService {

	/**
	 * Enregistre une vente.
	 *
	 * @param request   les lignes de la vente
	 * @param createdBy identifiant de l'utilisateur connecté
	 */
	SaleResponse create(CreateSaleRequest request, String createdBy);

	/** Toutes les ventes, les plus récentes d'abord. */
	List<SaleSummaryResponse> getAll();

	SaleResponse getById(Long id);

}
