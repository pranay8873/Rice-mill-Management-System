package com.ricemill.management.sales.entity;

import com.ricemill.management.sales.entity.SalesOrder;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Ledger entry recording one payment received against a sales order. */
@Entity
@Table(name = "sales_payments")
@Getter
@Setter
@NoArgsConstructor
public class SalesPayment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sales_order_id", nullable = false, foreignKey = @ForeignKey(name = "fk_sales_payments_order"))
    private SalesOrder salesOrder;

    @Column(name = "amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Column(name = "payment_date", nullable = false)
    private LocalDateTime paymentDate;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        if (this.paymentDate == null) {
            this.paymentDate = now;
        }
        if (this.amount == null) {
            this.amount = BigDecimal.ZERO;
        }
    }
}