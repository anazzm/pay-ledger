package com.anazzm.payledger.transfer;

import com.anazzm.payledger.audit.AuditAction;
import com.anazzm.payledger.audit.AuditService;
import com.anazzm.payledger.common.ApiException;
import com.anazzm.payledger.common.ErrorCode;
import com.anazzm.payledger.common.Times;
import com.anazzm.payledger.ledger.LedgerService;
import com.anazzm.payledger.wallet.Wallet;
import com.anazzm.payledger.wallet.WalletRepository;
import com.anazzm.payledger.wallet.WalletService;
import java.math.BigDecimal;
import java.time.Clock;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moves money. Each public method is one database transaction: the balances, the ledger entries, the
 * idempotency record and any audit entry are all saved, or none are.
 *
 * <p>READ COMMITTED is enough because every balance is read under a row lock, and it avoids the gap locks
 * that MySQL's default level would add.
 */
@Component
class TransferExecutor {

    private final WalletRepository wallets;
    private final TransferRepository transfers;
    private final IdempotencyRepository idempotency;
    private final LedgerService ledger;
    private final AuditService audit;
    private final Clock clock;

    TransferExecutor(WalletRepository wallets, TransferRepository transfers, IdempotencyRepository idempotency,
            LedgerService ledger, AuditService audit, Clock clock) {
        this.wallets = wallets;
        this.transfers = transfers;
        this.idempotency = idempotency;
        this.ledger = ledger;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TransferResponse pay(long userId, String key, String requestHash, TransferRequest request) {
        IdempotencyRecord record = claim(userId, key, requestHash);
        long fromId = wallets.findIdByOwnerId(userId).orElseThrow(WalletService::noWallet);
        long toId = recipientId(request.toWallet());
        if (fromId == toId) {
            throw new ApiException(ErrorCode.SELF_TRANSFER, "You cannot send money to your own wallet.");
        }
        LockedWallets locked = lock(fromId, toId);
        locked.from().requireActive();
        locked.to().requireActive();
        return move(TransferType.PAYMENT, locked, request.amount(), request.note(), userId, null, record);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TransferResponse deposit(long adminId, String key, String requestHash, TransferRequest request) {
        IdempotencyRecord record = claim(adminId, key, requestHash);
        long treasuryId = wallets.findIdByNumber(Wallet.TREASURY_NUMBER).orElseThrow();
        LockedWallets locked = lock(treasuryId, recipientId(request.toWallet()));
        locked.to().requireActive();
        TransferResponse deposit = move(TransferType.DEPOSIT, locked, request.amount(), request.note(), adminId, null,
                record);
        audit.record(adminId, AuditAction.DEPOSIT, request.toWallet(),
                "%s, %s".formatted(deposit.amount(), deposit.reference()));
        return deposit;
    }

    /** Works on frozen wallets too: freezing a suspect wallet must not block returning the money. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TransferResponse reverse(long adminId, String reference, String reason) {
        // Locking the transfer first makes a second, simultaneous reversal wait and then see REVERSED.
        Transfer original = transfers.lockByReference(reference).orElseThrow(TransferService::transferNotFound);
        original.markReversed();
        LockedWallets locked = lock(original.getToWallet().getId(), original.getFromWallet().getId());
        TransferResponse reversal = move(TransferType.REVERSAL, locked, original.getAmount(), reason, adminId,
                original.getId(), null);
        audit.record(adminId, AuditAction.REVERSE_TRANSFER, reference, reason);
        return reversal;
    }

    private TransferResponse move(TransferType type, LockedWallets locked, BigDecimal requested, String note,
            long actorId, Long reversalOfId, IdempotencyRecord record) {
        BigDecimal amount = requested.setScale(2);
        locked.from().debit(amount);
        locked.to().credit(amount);
        // The time is read after the locks are held, so each wallet's statement is in balance order.
        Transfer transfer = transfers.save(new Transfer(type, locked.from(), locked.to(), amount, note, actorId,
                reversalOfId, Times.now(clock)));
        ledger.record(transfer);
        if (record != null) {
            record.complete(transfer.getId());
        }
        return TransferResponse.of(transfer);
    }

    /**
     * Always locks the lower id first. If A pays B while B pays A, both transactions queue on the same row
     * instead of each holding the lock the other one needs.
     */
    private LockedWallets lock(long fromId, long toId) {
        Wallet first = wallets.lockById(Math.min(fromId, toId)).orElseThrow();
        Wallet second = wallets.lockById(Math.max(fromId, toId)).orElseThrow();
        return fromId < toId ? new LockedWallets(first, second) : new LockedWallets(second, first);
    }

    /** The unique index on (user, key) lets only one of several identical requests past this line. */
    private IdempotencyRecord claim(long userId, String key, String requestHash) {
        return idempotency.saveAndFlush(new IdempotencyRecord(userId, key, requestHash, Times.now(clock)));
    }

    private long recipientId(String walletNumber) {
        return wallets.findUserWalletId(walletNumber)
                .orElseThrow(() -> new ApiException(ErrorCode.RECIPIENT_NOT_FOUND, "No wallet has this number."));
    }

    private record LockedWallets(Wallet from, Wallet to) {
    }
}
