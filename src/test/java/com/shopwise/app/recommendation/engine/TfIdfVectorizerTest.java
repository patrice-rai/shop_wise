package com.shopwise.app.recommendation.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.apache.commons.math3.linear.RealVector;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unit")
class TfIdfVectorizerTest {

	@Test
	void tokenizeLowercasesStripsAccentsAndDropsStopWords() {
		assertThat(TfIdfVectorizer.tokenize("Le Café Moulu, 250g, pour un été !"))
				.containsExactly("cafe", "moulu", "250g", "ete");
	}

	@Test
	void tokenizeAcceptsEmptyText() {
		assertThat(TfIdfVectorizer.tokenize(null)).isEmpty();
		assertThat(TfIdfVectorizer.tokenize("   ")).isEmpty();
	}

	@Test
	void identicalTextsHaveACosineOfOne() {
		List<RealVector> vectors = TfIdfVectorizer.vectorize(List.of("red apple juice", "red apple juice", "hammer"));

		assertThat(TfIdfVectorizer.cosine(vectors.get(0), vectors.get(1))).isCloseTo(1.0, within(1e-9));
	}

	@Test
	void textsWithoutACommonWordHaveACosineOfZero() {
		List<RealVector> vectors = TfIdfVectorizer.vectorize(List.of("red apple juice", "steel hammer"));

		assertThat(TfIdfVectorizer.cosine(vectors.get(0), vectors.get(1))).isZero();
	}

	@Test
	void aRareSharedWordBringsTextsCloserThanACommonOne() {
		// « juice » est partout, « apple » seulement dans les deux premiers
		List<RealVector> vectors = TfIdfVectorizer
				.vectorize(List.of("apple juice", "apple cake juice", "orange juice", "grape juice", "lemon juice"));

		double shareRareWord = TfIdfVectorizer.cosine(vectors.get(0), vectors.get(1));
		double shareCommonWord = TfIdfVectorizer.cosine(vectors.get(0), vectors.get(2));
		assertThat(shareRareWord).isGreaterThan(shareCommonWord);
	}

	@Test
	void anEmptyTextIsSimilarToNothing() {
		List<RealVector> vectors = TfIdfVectorizer.vectorize(List.of("", "apple"));

		assertThat(TfIdfVectorizer.cosine(vectors.get(0), vectors.get(1))).isZero();
	}

}
