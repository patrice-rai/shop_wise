package com.shopwise.app.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import com.shopwise.app.dto.request.CreateSaleRequest;
import com.shopwise.app.dto.request.SaleLineRequest;
import com.shopwise.app.dto.response.SaleLineResponse;
import com.shopwise.app.dto.response.SaleResponse;
import com.shopwise.app.entity.Product;
import com.shopwise.app.entity.Sale;
import com.shopwise.app.event.SaleCreatedEvent;
import com.shopwise.app.exception.NotFoundException;
import com.shopwise.app.mapper.SaleMapper;
import com.shopwise.app.repository.ProductRepository;
import com.shopwise.app.repository.SaleRepository;

@Tag("unit")
@ExtendWith(MockitoExtension.class)
class SaleServiceImplTest {

	@Mock
	private SaleRepository saleRepository;
	@Mock
	private ProductRepository productRepository;
	@Mock
	private ApplicationEventPublisher eventPublisher;

	private SaleServiceImpl service;

	@BeforeEach
	void setUp() {
		service = new SaleServiceImpl(saleRepository, productRepository, new SaleMapper(), eventPublisher);
	}

	@Test
	void createComputesTheTotalFromAllTheLines() {
		givenProduct(1L, "iPhone 15", "999.99");
		givenProduct(6L, "iPhone 15 Case", "29.90");
		givenSaveAssignsId(77L);

		SaleResponse response = service.create(request(line(1L, 2, null), line(6L, 3, null)), "marie");

		// 2 x 999.99 + 3 x 29.90
		assertThat(response.totalAmount()).isEqualByComparingTo("2089.68");
		assertThat(response.lines()).extracting(SaleLineResponse::lineTotal)
				.containsExactly(new BigDecimal("1999.98"), new BigDecimal("89.70"));
		assertThat(response.id()).isEqualTo(77L);
		assertThat(response.createdBy()).isEqualTo("marie");
	}

	@Test
	void createUsesTheCataloguePriceWhenNoPriceIsGiven() {
		givenProduct(1L, "iPhone 15", "999.99");
		givenSaveAssignsId(1L);

		SaleResponse response = service.create(request(line(1L, 1, null)), "marie");

		assertThat(response.lines().get(0).unitPrice()).isEqualByComparingTo("999.99");
		assertThat(response.lines().get(0).productName()).isEqualTo("iPhone 15");
	}

	@Test
	void createUsesTheGivenPriceWhenThereIsOne() {
		givenProduct(1L, "iPhone 15", "999.99");
		givenSaveAssignsId(1L);

		SaleResponse response = service.create(request(line(1L, 2, new BigDecimal("900"))), "marie");

		assertThat(response.lines().get(0).unitPrice()).isEqualByComparingTo("900.00");
		assertThat(response.totalAmount()).isEqualByComparingTo("1800.00");
	}

	@Test
	void createDatesTheSaleNowWhenNoDateIsGiven() {
		givenProduct(1L, "iPhone 15", "999.99");
		givenSaveAssignsId(1L);

		SaleResponse response = service.create(request(line(1L, 1, null)), "marie");

		assertThat(response.soldAt()).isCloseTo(LocalDateTime.now(), within(5, ChronoUnit.SECONDS));
	}

	@Test
	void createKeepsTheGivenDate() {
		givenProduct(1L, "iPhone 15", "999.99");
		givenSaveAssignsId(1L);
		LocalDateTime yesterday = LocalDateTime.now().minusDays(1);

		SaleResponse response = service.create(new CreateSaleRequest(List.of(line(1L, 1, null)), yesterday), "marie");

		assertThat(response.soldAt()).isEqualTo(yesterday);
	}

	@Test
	void createPublishesAnEventSoThatOtherModulesCanReact() {
		givenProduct(1L, "iPhone 15", "999.99");
		givenSaveAssignsId(77L);

		service.create(request(line(1L, 1, null)), "marie");

		verify(eventPublisher).publishEvent(new SaleCreatedEvent(77L));
	}

	@Test
	void createFailsAndSavesNothingWhenAProductIsUnknown() {
		givenProduct(1L, "iPhone 15", "999.99");
		when(productRepository.findById(99L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.create(request(line(1L, 1, null), line(99L, 1, null)), "marie"))
				.isInstanceOf(NotFoundException.class).hasMessage("Product not found: 99");
		verify(saleRepository, never()).save(any());
		verify(eventPublisher, never()).publishEvent(any());
	}

	@Test
	void getByIdFailsWithAClearMessageWhenTheSaleDoesNotExist() {
		when(saleRepository.findWithLinesById(5L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.getById(5L)).isInstanceOf(NotFoundException.class)
				.hasMessage("Sale not found: 5");
	}

	@Test
	void getAllKeepsTheOrderGivenByTheRepository() {
		Sale recent = new Sale();
		recent.setId(2L);
		recent.setSoldAt(LocalDateTime.now());
		Sale old = new Sale();
		old.setId(1L);
		old.setSoldAt(LocalDateTime.now().minusDays(3));
		when(saleRepository.findAllByOrderBySoldAtDescIdDesc()).thenReturn(List.of(recent, old));

		assertThat(service.getAll()).extracting("id").containsExactly(2L, 1L);
	}

	private void givenProduct(Long id, String name, String price) {
		when(productRepository.findById(id))
				.thenReturn(Optional.of(new Product(id, name, null, new BigDecimal(price), null, null)));
	}

	private void givenSaveAssignsId(Long id) {
		when(saleRepository.save(any(Sale.class))).thenAnswer(invocation -> {
			Sale sale = invocation.getArgument(0);
			sale.setId(id);
			return sale;
		});
	}

	private static CreateSaleRequest request(SaleLineRequest... lines) {
		return new CreateSaleRequest(List.of(lines), null);
	}

	private static SaleLineRequest line(Long productId, int quantity, BigDecimal unitPrice) {
		return new SaleLineRequest(productId, quantity, unitPrice);
	}

}
