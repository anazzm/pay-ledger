package com.anazzm.payledger.wallet;

import com.anazzm.payledger.common.ApiException;
import com.anazzm.payledger.common.ErrorCode;
import com.anazzm.payledger.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "wallets")
public class Wallet {

    /** Issues money to users. Its negative balance always mirrors what users hold. */
    public static final String TREASURY_NUMBER = "PLTREASURY";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String walletNumber;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private User owner;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(16)")
    private WalletType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(16)")
    private WalletStatus status;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal balance;

    @Column(nullable = false)
    private Instant createdAt;

    protected Wallet() {
    }

    public Wallet(String walletNumber, User owner, Instant createdAt) {
        this.walletNumber = walletNumber;
        this.owner = owner;
        this.type = WalletType.USER;
        this.status = WalletStatus.ACTIVE;
        this.balance = BigDecimal.ZERO.setScale(2);
        this.createdAt = createdAt;
    }

    /** Call only while holding the row lock; otherwise two payments could spend the same money. */
    public void debit(BigDecimal amount) {
        if (type == WalletType.USER && balance.compareTo(amount) < 0) {
            throw new ApiException(ErrorCode.INSUFFICIENT_FUNDS, "The wallet balance is too low for this amount.");
        }
        balance = balance.subtract(amount);
    }

    /** Call only while holding the row lock. */
    public void credit(BigDecimal amount) {
        balance = balance.add(amount);
    }

    public void requireActive() {
        if (status == WalletStatus.FROZEN) {
            throw new ApiException(ErrorCode.WALLET_FROZEN, "Wallet " + walletNumber + " is frozen.");
        }
    }

    public void changeStatus(WalletStatus newStatus) {
        this.status = newStatus;
    }

    public Long getId() {
        return id;
    }

    public String getWalletNumber() {
        return walletNumber;
    }

    public WalletStatus getStatus() {
        return status;
    }

    public BigDecimal getBalance() {
        return balance;
    }
}
