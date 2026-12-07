package com.ricemill.management.procurement.enums;

/**
 * Payment state of a procurement, always derived from the paid amount versus the total amount.
 * Clients cannot set this value directly.
 */
public enum PaymentStatus {

    /** Nothing has been paid against the purchase. */
    UNPAID,

    /** Some amount has been paid, but a balance remains. */
    PARTIALLY_PAID,

    /** The purchase has been settled in full. */
    PAID
}
