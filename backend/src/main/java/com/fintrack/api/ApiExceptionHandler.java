package com.fintrack.api;

import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
class ApiExceptionHandler extends ResponseEntityExceptionHandler {
	@ExceptionHandler(ApiFailure.class)
	ProblemDetail apiFailure(ApiFailure error) {
		return ProblemDetail.forStatusAndDetail(error.status(), error.getMessage());
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	ProblemDetail integrityViolation() {
		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "The change conflicts with existing data");
	}

	@ExceptionHandler(Exception.class)
	ProblemDetail unexpected() {
		return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "The request could not be completed");
	}

	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception error, Object body, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		var problem = ProblemDetail.forStatusAndDetail(status,
				status.is5xxServerError() ? "The request could not be completed" : "Check the request format and parameters");
		if (error instanceof MethodArgumentNotValidException validation) {
			problem.setDetail("Request validation failed");
			problem.setProperty("violations", validation.getBindingResult().getFieldErrors().stream()
					.map(field -> Map.of("field", field.getField(), "message", "Invalid value")).distinct().toList());
		}
		return super.handleExceptionInternal(error, problem, headers, status, request);
	}
}
