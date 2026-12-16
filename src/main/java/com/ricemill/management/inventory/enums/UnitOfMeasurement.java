package com.ricemill.management.inventory.enums;

/**
 * Unit in which an inventory item is counted.
 */
public enum UnitOfMeasurement {

    KG,
    QUINTAL,
    BAG,
    PIECE;

    /** True for the units that measure weight and can therefore receive milling output. */
    public boolean isWeightBased() {
        return this == KG || this == QUINTAL;
    }
}
