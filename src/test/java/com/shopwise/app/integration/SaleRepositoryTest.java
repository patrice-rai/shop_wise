package com.shopwise.app.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import com.shopwise.app.entity.Product;
import com.shopwise.app.entity.Sale;
import com.shopwise.app.entity.SaleLine;
import com.shopwise.app.repository.ProductRepository;
import com.shopwise.app.repository.SaleLineRepository;
import com.shopwise.app.repository.SaleRepository;

/**
 * Tests d'intégration de la couche de persistance : vraies requêtes SQL sur
 * une base H2, avec les données de démonstration de data.sql (10 produits,
 * 8 ventes, 22 lignes). Chaque test est annulé à la fin.
 */
@Tag("integration")
@DataJpaTest
class SaleRepositoryTest {

	@Autowired
	private SaleRepository saleRepository;
	@Autowired
	private SaleLineRepository saleLineRepository;
	@Autowired
	private ProductRepository productRepository;
	@Autowired
	private TestEntityManager entityManager;

	@Test
	void aSaleIsSavedWithItsLinesAndItsTotal() {
		Product iphone = productRepository.findById(1L).orElseThrow();
		Product charger = productRepository.findById(7L).orElseThrow();
		Sale sale = new Sale();
		sale.setSoldAt(LocalDateTime.now());
		sale.setCreatedBy("marie");
		sale.addLine(new SaleLine(iphone, 1, iphone.getPrice()));
		sale.addLine(new SaleLine(charger, 2, charger.getPrice()));

		Long id = saleRepository.save(sale).getId();
		entityManager.flush();
		entityManager.clear();

		Sale reloaded = saleRepository.findWithLinesById(id).orElseThrow();
		assertThat(reloaded.getTotalAmount()).isEqualByComparingTo("1049.79");
		assertThat(reloaded.getLines()).hasSize(2);
		assertThat(reloaded.getLines()).extracting(SaleLine::getProductName).containsExactlyInAnyOrder("iPhone 15",
				"USB-C Charger 30W");
		assertThat(reloaded.getTotalQuantity()).isEqualTo(3);
	}

	@Test
	void salesAreListedFromTheMostRecentToTheOldest() {
		Product iphone = productRepository.findById(1L).orElseThrow();
		Sale now = new Sale();
		now.setSoldAt(LocalDateTime.now());
		now.addLine(new SaleLine(iphone, 1, iphone.getPrice()));
		Sale lastMonth = new Sale();
		lastMonth.setSoldAt(LocalDateTime.now().minusDays(30));
		lastMonth.addLine(new SaleLine(iphone, 1, iphone.getPrice()));
		saleRepository.save(lastMonth);
		saleRepository.save(now);
		entityManager.flush();
		entityManager.clear();

		List<Sale> sales = saleRepository.findAllByOrderBySoldAtDescIdDesc();

		assertThat(sales).hasSize(10);
		assertThat(sales.get(0).getId()).isEqualTo(now.getId());
		assertThat(sales.get(sales.size() - 1).getId()).isEqualTo(lastMonth.getId());
		assertThat(sales).extracting(Sale::getSoldAt).isSortedAccordingTo(Comparator.reverseOrder());
	}

	@Test
	void theLineKeepsThePricePaidEvenIfTheCataloguePriceChangesLater() {
		Product iphone = productRepository.findById(1L).orElseThrow();
		Sale sale = new Sale();
		sale.setSoldAt(LocalDateTime.now());
		sale.addLine(new SaleLine(iphone, 1, iphone.getPrice()));
		Long id = saleRepository.save(sale).getId();

		iphone.setPrice(new BigDecimal("1.00"));
		productRepository.save(iphone);
		entityManager.flush();
		entityManager.clear();

		assertThat(saleRepository.findWithLinesById(id).orElseThrow().getLines().get(0).getUnitPrice())
				.isEqualByComparingTo("999.99");
	}

	@Test
	void purchasesAreReadAsLightRowsForTheRecommendationModule() {
		List<SaleLineRepository.PurchaseView> purchases = saleLineRepository.findAllPurchases();

		assertThat(purchases).hasSize(22);
		assertThat(purchases).anySatisfy(purchase -> {
			assertThat(purchase.getSaleId()).isEqualTo(8L);
			assertThat(purchase.getProductId()).isEqualTo(7L);
			assertThat(purchase.getQuantity()).isEqualTo(2);
		});
	}

	@Test
	void theDemonstrationTotalsMatchTheirLines() {
		// garde-fou sur data.sql : un total saisi à la main doit rester égal à la somme de ses lignes
		for (Sale sale : saleRepository.findAllByOrderBySoldAtDescIdDesc()) {
			BigDecimal sum = sale.getLines().stream().map(SaleLine::getLineTotal).reduce(BigDecimal.ZERO,
					BigDecimal::add);
			assertThat(sale.getTotalAmount()).as("sale %s", sale.getId()).isEqualByComparingTo(sum);
		}
	}

}
