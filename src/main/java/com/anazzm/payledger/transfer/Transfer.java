package com.anazzm.payledger.transfer;

import com.anazzm.payledger.common.ApiException;
import com.anazzm.payledger.common.ErrorCode;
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
import java.util.UUID;

@Entity
@Table(name = "transfers")
public class Transfer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String reference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(16)")
    private TransferType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(16)")
    private TransferStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "from_wallet_id")
    private Wallet fromWallet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "to_wallet_id")
    private Wallet toWallet;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    private String note;

    @Column(nullable = false)
    private Long initiatedBy;

    private Long reversalOfId;

    @Column(nullable = false)
    private Instant createdAt;

    protected Transfer() {
    }

    public Transfer(TransferType type, Wallet fromWallet, Wallet toWallet, BigDecimal amount, String note,
            long initiatedBy, Long reversalOfId, Instant createdAt) {
        this.reference = UUID.randomUUID().toString();
        this.type = type;
        this.status = TransferStatus.COMPLETED;
        this.fromWallet = fromWallet;
        this.toWallet = toWallet;
        this.amount = amount;
        this.note = note;
        this.initiatedBy = initiatedBy;
        this.reversalOfId = reversalOfId;
        this.createdAt = createdAt;
    }

    public void markReversed() {
        if (type == TransferType.REVERSAL) {
            throw new ApiException(ErrorCode.TRANSFER_NOT_REVERSIBLE, "A reversal cannot itself be reversed.");
        }
        if (status == TransferStatus.REVERSED) {
            throw new ApiException(ErrorCode.TRANSFER_NOT_REVERSIBLE, "This transfer was already reversed.");
        }
        status = TransferStatus.REVERSED;
    }

    public Long getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public TransferType getType() {
        return type;
    }

    public TransferStatus getStatus() {
        return status;
    }

    public Wallet getFromWallet() {
        return fromWallet;
    }

    public Wallet getToWallet() {
        return toWallet;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
