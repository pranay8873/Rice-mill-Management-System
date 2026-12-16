package com.ricemill.management.common.exception;

import java.math.BigDecimal;

/**
 * Thrown when a stock-out or adjustment would take an item below zero.
 */
public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(String itemCode, BigDecimal available, BigDecimal requested) {
        super("Insufficient stock for item '%s': available %s, requested %s"
                .formatted(itemCode, available, requested));
    }
}
