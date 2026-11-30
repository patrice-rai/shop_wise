package com.shopwise.app.recommendation.adapter;

import java.util.List;

import org.springframework.stereotype.Component;

import com.shopwise.app.recommendation.engine.CatalogItem;
import com.shopwise.app.recommendation.port.CatalogPort;
import com.shopwise.app.repository.ProductRepository;

/** Lit le catalogue dans la base relationnelle. */
@Component
public class JpaCatalogAdapter implements CatalogPort {

	private final ProductRepository productRepository;

	public JpaCatalogAdapter(ProductRepository productRepository) {
		this.productRepository = productRepository;
	}

	@Override
	public List<CatalogItem> findAllItems() {
		return productRepository.findAll().stream()
				.map(product -> new CatalogItem(product.getId(), product.getName(), product.getDescription(),
						product.getPrice()))
				.toList();
	}

}
