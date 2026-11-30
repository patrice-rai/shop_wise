package com.shopwise.app.exception;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Format unique de toutes les erreurs de l'API (US 6).
 *
 * @param code      code stable, lisible par un programme (ex. NOT_FOUND)
 * @param message   message lisible par un humain
 * @param status    code HTTP, répété dans le corps pour faciliter le débogage
 * @param path      chemin appelé
 * @param timestamp instant de l'erreur
 * @param details   détail par champ pour les erreurs de validation, sinon absent
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record ErrorResponse(
		String code,
		String message,
		int status,
		String path,
		Instant timestamp,
		Map<String, String> details) {

	public static ErrorResponse of(ErrorCode code, String message, String path) {
		return new ErrorResponse(code.name(), message, code.status().value(), path, Instant.now(), null);
	}

	public static ErrorResponse of(ErrorCode code, String message, String path, Map<String, String> details) {
		return new ErrorResponse(code.name(), message, code.status().value(), path, Instant.now(), details);
	}

}
