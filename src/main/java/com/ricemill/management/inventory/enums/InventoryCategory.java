package com.ricemill.management.inventory.enums;

/**
 * Grouping of stock kept by the mill.
 *
 * <p>The milling module posts its four outputs to the matching categories
 * ({@link #HEAD_RICE}, {@link #BROKEN_RICE}, {@link #RICE_BRAN}, {@link #RICE_HUSK}), so those
 * constants are part of the inventory/milling contract.</p>
 */
public enum InventoryCategory {

    PADDY,
    HEAD_RICE,
    BROKEN_RICE,
    RICE_BRAN,
    RICE_HUSK,
    GUNNY_BAGS,
    PACKAGING_MATERIALS,
    OTHER
}
