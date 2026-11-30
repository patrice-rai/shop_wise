package com.shopwise.app.exception;

/** La demande est bien formée mais un de ses paramètres n'a pas de sens. */
public class InvalidRequestException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	public InvalidRequestException(String message) {
		super(message);
	}

}
