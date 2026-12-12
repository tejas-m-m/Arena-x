package com.arenax.core.model;

/** Thrown when the active role lacks permission for an operation. */
public class AuthorizationException extends RuntimeException {
    public AuthorizationException(String message) {
        super(message);
    }
}
