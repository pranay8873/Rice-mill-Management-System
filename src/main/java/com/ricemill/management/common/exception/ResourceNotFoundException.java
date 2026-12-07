package com.ricemill.management.common.exception;

/**
 * Thrown when a requested domain resource does not exist.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    public static ResourceNotFoundException of(String resource, String field, Object value) {
        return new ResourceNotFoundException(
                "%s not found with %s: '%s'".formatted(resource, field, value));
    }
}
