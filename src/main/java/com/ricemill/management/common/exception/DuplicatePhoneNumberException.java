package com.ricemill.management.common.exception;

/**
 * Thrown when a farmer is registered or updated with a phone number that already belongs to
 * another farmer.
 */
public class DuplicatePhoneNumberException extends RuntimeException {

    public DuplicatePhoneNumberException(String phoneNumber) {
        super("A farmer with phone number '%s' already exists".formatted(phoneNumber));
    }
}
