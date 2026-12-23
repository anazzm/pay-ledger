package com.anazzm.payledger.ledger;

import com.anazzm.payledger.transfer.Transfer;
import com.anazzm.payledger.wallet.Wallet;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/** One side of a transfer. Never updated or deleted: mistakes are corrected by a reversal. */
@Entity
@Immutable
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transfer_id")
    private Transfer transfer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "wallet_id")
    private Wallet wallet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "counterparty_wallet_id")
    private Wallet counterparty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(8)")
    private EntryDirection direction;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balanceAfter;

    @Column(nullable = false)
    private Instant createdAt;

    protected LedgerEntry() {
    }

    LedgerEntry(Transfer transfer, Wallet wallet, Wallet counterparty, EntryDirection direction) {
        this.transfer = transfer;
        this.wallet = wallet;
        this.counterparty = counterparty;
        this.direction = direction;
        this.amount = transfer.getAmount();
        this.balanceAfter = wallet.getBalance();
        this.createdAt = transfer.getCreatedAt();
    }

    public Wallet getWallet() {
        return wallet;
    }

    public EntryDirection getDirection() {
        return direction;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getBalanceAfter() {
        return balanceAfter;
    }
}
