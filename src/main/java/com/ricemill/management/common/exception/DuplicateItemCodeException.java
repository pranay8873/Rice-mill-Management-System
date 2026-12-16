package com.ricemill.management.common.exception;

/**
 * Thrown when an inventory item is created or renamed with an item code that is already in use.
 */
public class DuplicateItemCodeException extends RuntimeException {

    public DuplicateItemCodeException(String itemCode) {
        super("An inventory item with code '%s' already exists".formatted(itemCode));
    }
}
