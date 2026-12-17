package com.fintrack.api;

import org.springframework.http.HttpStatus;

public final class ApiFailure extends RuntimeException {
	private final HttpStatus status;

	public ApiFailure(HttpStatus status, String detail) {
		super(detail);
		this.status = status;
	}

	public HttpStatus status() {
		return status;
	}

	public static ApiFailure missing(String resource) {
		return new ApiFailure(HttpStatus.NOT_FOUND, resource + " was not found");
	}

	public static ApiFailure conflict(String detail) {
		return new ApiFailure(HttpStatus.CONFLICT, detail);
	}

	public static ApiFailure badRequest(String detail) {
		return new ApiFailure(HttpStatus.BAD_REQUEST, detail);
	}
}
