package com.coderoyale.common.web;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/** An expected error. The text is shown to the player, so it must not reveal internals. */
public class ApiException extends ErrorResponseException {

	public ApiException(HttpStatus status, String detail) {
		super(status, ProblemDetail.forStatusAndDetail(status, detail), null);
	}

	/** An error that belongs to one input field, so the website can show it there. */
	public static ApiException forField(HttpStatus status, String field, String message) {
		ApiException exception = new ApiException(status, message);
		exception.getBody().setProperty("errors", Map.of(field, message));
		return exception;
	}

	public static ApiException forFields(Map<String, String> errors) {
		ApiException exception = new ApiException(HttpStatus.BAD_REQUEST, "Please check the marked fields.");
		exception.getBody().setProperty("errors", errors);
		return exception;
	}

	public ApiException withHeader(String name, String value) {
		getHeaders().add(name, value);
		return this;
	}

}
