package com.shopwise.app.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.shopwise.app.dto.request.CreateProductRequest;
import com.shopwise.app.dto.request.UpdateProductRequest;
import com.shopwise.app.dto.response.ProductResponse;
import com.shopwise.app.entity.Product;
import com.shopwise.app.exception.NotFoundException;
import com.shopwise.app.mapper.ProductMapperImpl;
import com.shopwise.app.repository.ProductRepository;

/**
 * Non-régression du catalogue : ces tests décrivent le comportement du code
 * fourni au départ. Ils doivent rester verts quelles que soient les évolutions.
 */
@Tag("unit")
@Tag("non-regression")
@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

	@Mock
	private ProductRepository productRepository;

	private ProductServiceImpl service;

	@BeforeEach
	void setUp() {
		service = new ProductServiceImpl(productRepository, new ProductMapperImpl());
	}

	@Test
	void createSavesTheProductAndReturnsIt() {
		CreateProductRequest request = new CreateProductRequest();
		request.setName("Pixel 9");
		request.setDescription("Google smartphone");
		request.setPrice(new BigDecimal("799.00"));
		when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
			Product product = invocation.getArgument(0);
			product.setId(42L);
			return product;
		});

		ProductResponse response = service.create(request);

		assertThat(response.getId()).isEqualTo(42L);
		assertThat(response.getName()).isEqualTo("Pixel 9");
		assertThat(response.getDescription()).isEqualTo("Google smartphone");
		assertThat(response.getPrice()).isEqualByComparingTo("799.00");
	}

	@Test
	void getByIdReturnsTheProduct() {
		when(productRepository.findById(1L)).thenReturn(Optional.of(product(1L, "iPhone 15", "999.99")));

		assertThat(service.getById(1L).getName()).isEqualTo("iPhone 15");
	}

	@Test
	void getByIdFailsWhenTheProductDoesNotExist() {
		when(productRepository.findById(9L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.getById(9L)).isInstanceOf(NotFoundException.class)
				.hasMessage("Product not found");
	}

	@Test
	void getAllReturnsEveryProduct() {
		when(productRepository.findAll())
				.thenReturn(List.of(product(1L, "iPhone 15", "999.99"), product(2L, "Dell XPS 13", "1299.99")));

		assertThat(service.getAll()).extracting(ProductResponse::getName).containsExactly("iPhone 15", "Dell XPS 13");
	}

	@Test
	void updateChangesTheFieldsOfTheExistingProduct() {
		Product existing = product(1L, "iPhone 15", "999.99");
		when(productRepository.findById(1L)).thenReturn(Optional.of(existing));
		when(productRepository.save(existing)).thenReturn(existing);
		UpdateProductRequest request = new UpdateProductRequest();
		request.setName("iPhone 15 Pro");
		request.setPrice(new BigDecimal("1199.00"));

		ProductResponse response = service.update(1L, request);

		assertThat(response.getId()).isEqualTo(1L);
		assertThat(response.getName()).isEqualTo("iPhone 15 Pro");
		assertThat(response.getPrice()).isEqualByComparingTo("1199.00");
	}

	@Test
	void updateFailsWhenTheProductDoesNotExist() {
		when(productRepository.findById(9L)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> service.update(9L, new UpdateProductRequest()))
				.isInstanceOf(NotFoundException.class);
		verify(productRepository, never()).save(any());
	}

	@Test
	void deleteRemovesAnExistingProduct() {
		when(productRepository.existsById(1L)).thenReturn(true);

		service.delete(1L);

		verify(productRepository).deleteById(1L);
	}

	@Test
	void deleteFailsWhenTheProductDoesNotExist() {
		when(productRepository.existsById(9L)).thenReturn(false);

		assertThatThrownBy(() -> service.delete(9L)).isInstanceOf(NotFoundException.class);
		verify(productRepository, never()).deleteById(any());
	}

	private static Product product(Long id, String name, String price) {
		return new Product(id, name, null, new BigDecimal(price), null, null);
	}

}
