package com.ricemill.management.inventory.enums;

/**
 * Document that caused a stock movement, kept for traceability.
 *
 * <p>{@link #MILLING} transactions are created only by the automatic milling posting, and the
 * pair ({@code referenceType}, {@code referenceId}, item) is unique, which is what makes that
 * posting idempotent.</p>
 */
public enum ReferenceType {

    MANUAL,
    MILLING,
    PURCHASE,
    SALE,
    ADJUSTMENT
}
