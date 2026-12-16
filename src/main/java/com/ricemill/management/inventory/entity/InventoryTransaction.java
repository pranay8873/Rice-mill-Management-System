package com.ricemill.management.inventory.entity;

import com.ricemill.management.inventory.enums.ReferenceType;
import com.ricemill.management.inventory.enums.TransactionType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Immutable audit record of one stock movement.
 *
 * <p>Rows are only inserted, never updated, so the stock of an item at any point in time can be
 * rebuilt from its history. {@code totalCost} is derived from {@code quantity * unitCost} by the
 * service layer.</p>
 *
 * <p>The unique constraint on ({@code referenceType}, {@code referenceId}, item) makes the
 * milling posting idempotent: a batch can contribute at most one transaction per inventory item,
 * and the database rejects a second one even if two requests race.</p>
 */
@Entity
@Table(
        name = "inventory_transactions",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_inventory_transactions_reference",
                columnNames = {"reference_type", "reference_id", "inventory_item_id"}),
        indexes = {
                @Index(name = "idx_inventory_transactions_item", columnList = "inventory_item_id"),
                @Index(name = "idx_inventory_transactions_date", columnList = "transaction_date"),
                @Index(name = "idx_inventory_transactions_reference_type", columnList = "reference_type")
        }
)
@Getter
@Setter
@NoArgsConstructor
public class InventoryTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Not cascaded: deleting an item must never silently erase its movement history. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "inventory_item_id",
            nullable = false,
            foreignKey = @ForeignKey(name = "fk_inventory_transactions_item")
    )
    private InventoryItem inventoryItem;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 20)
    private TransactionType transactionType;

    /** Always positive; the direction is expressed by {@code transactionType}. */
    @Column(name = "quantity", nullable = false, precision = 12, scale = 3)
    private BigDecimal quantity;

    @Column(name = "unit_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitCost;

    /** Calculated as {@code quantity * unitCost}, rounded to two decimals. */
    @Column(name = "total_cost", nullable = false, precision = 14, scale = 2)
    private BigDecimal totalCost;

    @Column(name = "transaction_date", nullable = false)
    private LocalDateTime transactionDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "reference_type", nullable = false, length = 20)
    private ReferenceType referenceType;

    /** Identifier of the source document, e.g. a milling batch id. Null for manual movements. */
    @Column(name = "reference_id")
    private Long referenceId;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        if (this.transactionDate == null) {
            this.transactionDate = now;
        }
        if (this.referenceType == null) {
            this.referenceType = ReferenceType.MANUAL;
        }
    }
}
