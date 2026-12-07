package com.ricemill.management.milling.enums;

/**
 * How a milling batch was sourced.
 *
 * <ul>
 *     <li>{@link #DIRECT_PROCUREMENT} – paddy purchased from a farmer through the Procurement
 *     module. The mill owns the paddy and every output product.</li>
 *     <li>{@link #CUSTOM_MILLING} – a farmer brings their own paddy. The farmer owns every
 *     output product and the mill only charges a milling fee.</li>
 * </ul>
 */
public enum MillingType {
    DIRECT_PROCUREMENT,
    CUSTOM_MILLING
}
