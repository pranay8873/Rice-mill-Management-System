package com.ricemill.management.inventory.enums;

/**
 * Direction of a single stock movement.
 *
 * <p>{@link #STOCK_IN} and {@link #STOCK_OUT} always carry a positive quantity and move stock up
 * or down by that amount. {@link #ADJUSTMENT} records the absolute correction applied when stock
 * was set to a manually counted level.</p>
 */
public enum TransactionType {

    STOCK_IN,
    STOCK_OUT,
    ADJUSTMENT
}
