package com.shopwise.app.recommendation.engine;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.math3.linear.ArrayRealVector;
import org.apache.commons.math3.linear.RealVector;

/**
 * Transforme des textes en vecteurs TF-IDF.
 * <p>
 * Chaque mot du vocabulaire est une dimension. Un mot pèse lourd dans un texte
 * s'il y est fréquent (TF) et s'il est rare dans les autres textes (IDF) : le
 * mot « smartphone », présent partout, compte peu ; « iphone » compte beaucoup.
 */
public final class TfIdfVectorizer {

	/** Mots trop courants pour dire quelque chose d'un produit (anglais et français). */
	private static final Set<String> STOP_WORDS = Set.of("the", "and", "for", "with", "of", "to", "in", "on", "an",
			"le", "la", "les", "de", "des", "du", "un", "une", "et", "pour", "avec", "en", "au", "aux");

	private TfIdfVectorizer() {
	}

	/** Découpe un texte en mots : minuscules, sans accents, sans ponctuation, sans mots vides. */
	public static List<String> tokenize(String text) {
		if (text == null || text.isBlank()) {
			return List.of();
		}
		String normalized = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase();
		List<String> tokens = new ArrayList<>();
		for (String token : normalized.split("[^a-z0-9]+")) {
			if (token.length() >= 2 && !STOP_WORDS.contains(token)) {
				tokens.add(token);
			}
		}
		return tokens;
	}

	/**
	 * @param documents les textes, dans l'ordre
	 * @return un vecteur par texte, dans le même ordre, tous de la même dimension
	 */
	public static List<RealVector> vectorize(List<String> documents) {
		List<List<String>> tokenized = documents.stream().map(TfIdfVectorizer::tokenize).toList();

		// vocabulaire et nombre de documents contenant chaque mot
		Map<String, Integer> vocabulary = new LinkedHashMap<>();
		Map<String, Integer> documentFrequency = new HashMap<>();
		for (List<String> tokens : tokenized) {
			for (String token : new HashSet<>(tokens)) {
				vocabulary.putIfAbsent(token, vocabulary.size());
				documentFrequency.merge(token, 1, Integer::sum);
			}
		}

		int documentCount = documents.size();
		List<RealVector> vectors = new ArrayList<>(documentCount);
		for (List<String> tokens : tokenized) {
			double[] weights = new double[vocabulary.size()];
			for (String token : tokens) {
				weights[vocabulary.get(token)] += 1.0 / tokens.size(); // fréquence dans le texte
			}
			for (Map.Entry<String, Integer> entry : vocabulary.entrySet()) {
				int index = entry.getValue();
				if (weights[index] > 0) {
					// IDF lissé : jamais nul, jamais de division par zéro
					double idf = Math.log((1.0 + documentCount) / (1.0 + documentFrequency.get(entry.getKey()))) + 1.0;
					weights[index] *= idf;
				}
			}
			vectors.add(new ArrayRealVector(weights, false));
		}
		return vectors;
	}

	/** Cosinus de l'angle entre deux vecteurs : 1 = même direction, 0 = rien en commun. */
	public static double cosine(RealVector a, RealVector b) {
		double norms = a.getNorm() * b.getNorm();
		return norms == 0 ? 0 : a.dotProduct(b) / norms;
	}

}
