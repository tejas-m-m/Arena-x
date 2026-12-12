package com.arenax.core.model;

/** Thrown when input or business state violates ARENA X validation rules. */
public class ValidationException extends RuntimeException {
    public ValidationException(String message) {
        super(message);
    }
}
