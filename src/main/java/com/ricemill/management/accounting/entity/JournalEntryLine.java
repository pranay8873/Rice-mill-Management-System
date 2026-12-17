package com.ricemill.management.accounting.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;

@Entity
@Table(name = "journal_entry_lines")
@Getter
@Setter
@NoArgsConstructor
public class JournalEntryLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "journal_entry_id", nullable = false, foreignKey = @ForeignKey(name = "fk_lines_journal_entry"))
    private JournalEntry journalEntry;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, foreignKey = @ForeignKey(name = "fk_lines_account"))
    private Account account;

    @Column(name = "debit_amount", precision = 14, scale = 2)
    private BigDecimal debitAmount;

    @Column(name = "credit_amount", precision = 14, scale = 2)
    private BigDecimal creditAmount;

    @PrePersist
    protected void onCreate() {
        if (this.debitAmount == null) {
            this.debitAmount = BigDecimal.ZERO;
        }
        if (this.creditAmount == null) {
            this.creditAmount = BigDecimal.ZERO;
        }
    }
}