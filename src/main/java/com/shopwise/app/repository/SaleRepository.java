package com.shopwise.app.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.shopwise.app.entity.Sale;

@Repository
public interface SaleRepository extends JpaRepository<Sale, Long> {

	/** Toutes les ventes, les plus récentes d'abord (US 2). */
	@EntityGraph(attributePaths = "lines")
	List<Sale> findAllByOrderBySoldAtDescIdDesc();

	/** Une vente avec ses lignes, chargées en une seule requête (US 3). */
	@EntityGraph(attributePaths = "lines")
	Optional<Sale> findWithLinesById(Long id);

}
