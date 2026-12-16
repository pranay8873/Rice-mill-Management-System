package com.ricemill.management.common.exception;

/**
 * Thrown when a customer is registered or updated with a GST number that already belongs to
 * another customer.
 */
public class DuplicateGstNumberException extends RuntimeException {

    public DuplicateGstNumberException(String gstNumber) {
        super("A customer with GST number '%s' already exists".formatted(gstNumber));
    }
}