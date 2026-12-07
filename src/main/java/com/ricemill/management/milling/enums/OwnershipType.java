package com.ricemill.management.milling.enums;

/**
 * Ownership of the products coming out of a milling batch.
 *
 * <p>This is a critical business distinction: mill-owned output may be sold as mill stock,
 * while farmer-owned output is returned to the farmer and must never be treated as inventory
 * belonging to the mill.</p>
 */
public enum OwnershipType {
    MILL_OWNED,
    FARMER_OWNED
}
