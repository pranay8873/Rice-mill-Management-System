package com.ricemill.management.inventory.entity;

import com.ricemill.management.inventory.enums.InventoryCategory;
import com.ricemill.management.inventory.enums.UnitOfMeasurement;
import com.ricemill.management.milling.enums.OwnershipType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A stock-keeping unit of the mill: paddy, milled rice products, by-products, packing material
 * and so on.
 *
 * <p>{@code currentStock} is never written directly by a client. It only changes through
 * {@code InventoryService} stock operations, and each of those writes a matching
 * {@link InventoryTransaction} in the same database transaction, so stock and history can never
 * drift apart.</p>
 */
@Entity
@Table(
        name = "inventory_items",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_inventory_items_item_code", columnNames = "item_code"),
        indexes = {
                @Index(name = "idx_inventory_items_category", columnList = "category"),
                @Index(name = "idx_inventory_items_name", columnList = "item_name")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class InventoryItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Business identifier, either supplied by the client or generated as {@code ITM000001}. */
    @Column(name = "item_code", nullable = false, unique = true, length = 30)
    private String itemCode;

    @Column(name = "item_name", nullable = false, length = 150)
    private String itemName;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 30)
    private InventoryCategory category;

    /** Ownership type: MILL_OWNED can be sold through sales module, FARMER_OWNED belongs to farmer. */
    @Enumerated(EnumType.STRING)
    @Column(name = "ownership_type", nullable = true, length = 20)
    private OwnershipType ownershipType;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit_of_measurement", nullable = false, length = 20)
    private UnitOfMeasurement unitOfMeasurement;

    /** Quantity currently on hand, expressed in {@code unitOfMeasurement}. Never negative. */
    @Column(name = "current_stock", nullable = false, precision = 12, scale = 3)
    private BigDecimal currentStock;

    /** Reorder point: an item at or below this level is reported as low stock. */
    @Column(name = "minimum_stock_level", nullable = false, precision = 12, scale = 3)
    private BigDecimal minimumStockLevel;

    /** Upper bound for stock-in operations, expressed in {@code unitOfMeasurement}. */
    @Column(name = "maximum_stock_level", nullable = false, precision = 12, scale = 3)
    private BigDecimal maximumStockLevel;

    /** Valuation rate per unit, in INR. */
    @Column(name = "unit_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitCost;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /** Soft-deletion flag. Deactivated items keep their history but accept no new movements. */
    @Column(name = "active", nullable = false)
    private Boolean active = true;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.active == null) {
            this.active = true;
        }
        if (this.currentStock == null) {
            this.currentStock = BigDecimal.ZERO;
        }
        if (this.ownershipType == null) {
            this.ownershipType = OwnershipType.MILL_OWNED;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
