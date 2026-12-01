package com.project.ecommerce.exception;

import org.springframework.http.HttpStatus;

/** Base class for errors that map directly to an HTTP status and a friendly message. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
