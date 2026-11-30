package com.shopwise.app.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

/**
 * Une vente : un ticket de caisse composé d'une ou plusieurs lignes.
 * <p>
 * Le total n'est jamais fourni par l'appelant : il est recalculé à chaque
 * ajout de ligne (US 1, « le total est calculé automatiquement »).
 */
@Entity
@Table(name = "SALES")
public class Sale {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false)
	private LocalDateTime soldAt;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal totalAmount = BigDecimal.ZERO.setScale(2);

	/** Identifiant de l'utilisateur qui a enregistré la vente (traçabilité, US 5). */
	@Column(length = 100)
	private String createdBy;

	@OneToMany(mappedBy = "sale", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<SaleLine> lines = new ArrayList<>();

	public Sale() {
	}

	/** Ajoute une ligne, la rattache à la vente et met le total à jour. */
	public void addLine(SaleLine line) {
		line.setSale(this);
		lines.add(line);
		totalAmount = totalAmount.add(line.getLineTotal());
	}

	/** Nombre total d'articles vendus, toutes lignes confondues. */
	public int getTotalQuantity() {
		return lines.stream().mapToInt(SaleLine::getQuantity).sum();
	}

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public LocalDateTime getSoldAt() {
		return soldAt;
	}

	public void setSoldAt(LocalDateTime soldAt) {
		this.soldAt = soldAt;
	}

	public BigDecimal getTotalAmount() {
		return totalAmount;
	}

	public String getCreatedBy() {
		return createdBy;
	}

	public void setCreatedBy(String createdBy) {
		this.createdBy = createdBy;
	}

	/** Les lignes ne se modifient que par {@link #addLine(SaleLine)}. */
	public List<SaleLine> getLines() {
		return Collections.unmodifiableList(lines);
	}

}
