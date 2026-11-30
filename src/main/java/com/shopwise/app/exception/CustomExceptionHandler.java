package com.shopwise.app.exception;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Point unique où toutes les erreurs deviennent une réponse JSON normalisée
 * (US 6). Les erreurs de sécurité (401 et 403) y arrivent aussi : les filtres
 * de Spring Security les lui délèguent (voir le paquet security).
 */
@RestControllerAdvice
public class CustomExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(CustomExceptionHandler.class);

	@ExceptionHandler(NotFoundException.class)
	public ResponseEntity<ErrorResponse> handleNotFound(NotFoundException ex, HttpServletRequest request) {
		return build(ErrorCode.NOT_FOUND, ex.getMessage(), request);
	}

	@ExceptionHandler(NoResourceFoundException.class)
	public ResponseEntity<ErrorResponse> handleUnknownPath(NoResourceFoundException ex, HttpServletRequest request) {
		return build(ErrorCode.NOT_FOUND, "Resource not found", request);
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ErrorResponse> handleValidationExceptions(MethodArgumentNotValidException ex,
			HttpServletRequest request) {
		Map<String, String> details = new LinkedHashMap<>();
		ex.getBindingResult().getAllErrors().forEach(error -> {
			String name = error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName();
			details.put(name, error.getDefaultMessage());
		});
		ErrorResponse body = ErrorResponse.of(ErrorCode.VALIDATION_ERROR, "Request validation failed",
				request.getRequestURI(), details);
		return ResponseEntity.status(ErrorCode.VALIDATION_ERROR.status()).body(body);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex,
			HttpServletRequest request) {
		return build(ErrorCode.MALFORMED_REQUEST, "Request body is missing or is not valid JSON", request);
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
			HttpServletRequest request) {
		return build(ErrorCode.INVALID_PARAMETER, "Invalid value for parameter '" + ex.getName() + "'", request);
	}

	@ExceptionHandler(InvalidRequestException.class)
	public ResponseEntity<ErrorResponse> handleInvalidRequest(InvalidRequestException ex,
			HttpServletRequest request) {
		return build(ErrorCode.INVALID_PARAMETER, ex.getMessage(), request);
	}

	@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
	public ResponseEntity<ErrorResponse> handleMethodNotAllowed(HttpRequestMethodNotSupportedException ex,
			HttpServletRequest request) {
		return build(ErrorCode.METHOD_NOT_ALLOWED, "HTTP method " + ex.getMethod() + " is not supported here",
				request);
	}

	/** 401 : pas de jeton, jeton invalide ou expiré, ou mauvais identifiants. */
	@ExceptionHandler(AuthenticationException.class)
	public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex,
			HttpServletRequest request) {
		String message = ex instanceof BadCredentialsException ? "Invalid username or password"
				: "Authentication is required: the token is missing, invalid or expired";
		ErrorResponse body = ErrorResponse.of(ErrorCode.UNAUTHORIZED, message, request.getRequestURI());
		return ResponseEntity.status(ErrorCode.UNAUTHORIZED.status()).header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
				.body(body);
	}

	/** 403 : l'utilisateur est connu mais son rôle ne l'autorise pas (US 4). */
	@ExceptionHandler(AccessDeniedException.class)
	public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
		return build(ErrorCode.FORBIDDEN, "You do not have permission to perform this action", request);
	}

	/** 409 : par exemple supprimer un produit qui figure dans des ventes. */
	@ExceptionHandler(DataIntegrityViolationException.class)
	public ResponseEntity<ErrorResponse> handleConflict(DataIntegrityViolationException ex,
			HttpServletRequest request) {
		return build(ErrorCode.CONFLICT, "The operation conflicts with existing data", request);
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ErrorResponse> handleAll(Exception ex, HttpServletRequest request) {
		log.error("Unexpected error", ex);
		return build(ErrorCode.INTERNAL_ERROR, "An unexpected error occurred", request);
	}

	private ResponseEntity<ErrorResponse> build(ErrorCode code, String message, HttpServletRequest request) {
		return ResponseEntity.status(code.status()).body(ErrorResponse.of(code, message, request.getRequestURI()));
	}

}
