package com.shopwise.app.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.shopwise.app.dto.request.CreateSaleRequest;
import com.shopwise.app.dto.request.SaleLineRequest;
import com.shopwise.app.dto.response.SaleResponse;
import com.shopwise.app.dto.response.SaleSummaryResponse;
import com.shopwise.app.entity.Product;
import com.shopwise.app.entity.Sale;
import com.shopwise.app.entity.SaleLine;
import com.shopwise.app.event.SaleCreatedEvent;
import com.shopwise.app.exception.NotFoundException;
import com.shopwise.app.mapper.SaleMapper;
import com.shopwise.app.repository.ProductRepository;
import com.shopwise.app.repository.SaleRepository;

@Service
@Transactional
public class SaleServiceImpl implements SaleService {

	private final SaleRepository saleRepository;
	private final ProductRepository productRepository;
	private final SaleMapper saleMapper;
	private final ApplicationEventPublisher eventPublisher;

	public SaleServiceImpl(SaleRepository saleRepository, ProductRepository productRepository, SaleMapper saleMapper,
			ApplicationEventPublisher eventPublisher) {
		this.saleRepository = saleRepository;
		this.productRepository = productRepository;
		this.saleMapper = saleMapper;
		this.eventPublisher = eventPublisher;
	}

	@Override
	public SaleResponse create(CreateSaleRequest request, String createdBy) {
		Sale sale = new Sale();
		sale.setSoldAt(request.soldAt() != null ? request.soldAt() : LocalDateTime.now());
		sale.setCreatedBy(createdBy);

		for (SaleLineRequest line : request.lines()) {
			Product product = productRepository.findById(line.productId())
					.orElseThrow(() -> new NotFoundException("Product not found: " + line.productId()));
			BigDecimal unitPrice = line.unitPrice() != null ? line.unitPrice() : product.getPrice();
			sale.addLine(new SaleLine(product, line.quantity(), unitPrice));
		}

		Sale saved = saleRepository.save(sale);
		eventPublisher.publishEvent(new SaleCreatedEvent(saved.getId()));
		return saleMapper.toResponse(saved);
	}

	@Override
	@Transactional(readOnly = true)
	public List<SaleSummaryResponse> getAll() {
		return saleMapper.toSummaryList(saleRepository.findAllByOrderBySoldAtDescIdDesc());
	}

	@Override
	@Transactional(readOnly = true)
	public SaleResponse getById(Long id) {
		Sale sale = saleRepository.findWithLinesById(id)
				.orElseThrow(() -> new NotFoundException("Sale not found: " + id));
		return saleMapper.toResponse(sale);
	}

}
