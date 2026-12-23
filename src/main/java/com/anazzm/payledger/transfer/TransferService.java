package com.anazzm.payledger.transfer;

import com.anazzm.payledger.common.ApiException;
import com.anazzm.payledger.common.ErrorCode;
import com.anazzm.payledger.common.Hashing;
import com.anazzm.payledger.common.PageResponse;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

/** Adds safe retries around {@link TransferExecutor}, which does the actual work in one transaction. */
@Service
public class TransferService {

    static final int MAX_ATTEMPTS = 4;

    private static final Logger log = LoggerFactory.getLogger(TransferService.class);

    private final TransferExecutor executor;
    private final TransferRepository transfers;
    private final IdempotencyRepository idempotency;

    TransferService(TransferExecutor executor, TransferRepository transfers, IdempotencyRepository idempotency) {
        this.executor = executor;
        this.transfers = transfers;
        this.idempotency = idempotency;
    }

    public TransferResult pay(long userId, String key, TransferRequest request) {
        String hash = fingerprint(TransferType.PAYMENT, request);
        return once(userId, key, hash, () -> executor.pay(userId, key, hash, request));
    }

    public TransferResult deposit(long adminId, String key, TransferRequest request) {
        String hash = fingerprint(TransferType.DEPOSIT, request);
        return once(adminId, key, hash, () -> executor.deposit(adminId, key, hash, request));
    }

    public TransferResponse reverse(long adminId, String reference, String reason) {
        TransferResponse reversal = executor.reverse(adminId, reference, reason);
        logCompleted(reversal);
        return reversal;
    }

    /** People see only their own transfers. A stranger's reference looks exactly like a missing one. */
    public TransferResponse find(long userId, boolean staff, String reference) {
        Optional<TransferResponse> found = staff
                ? transfers.findResponseByReference(reference)
                : transfers.findOwnResponse(reference, userId);
        return found.orElseThrow(TransferService::transferNotFound);
    }

    public PageResponse<TransferResponse> search(TransferType type, TransferStatus status, int page, int size) {
        return PageResponse.of(transfers.search(type, status, PageRequest.of(page, size)));
    }

    /**
     * Runs the action at most once per key. A rejected payment rolls back its claim on the key, so the client
     * may fix the cause (for example, add money) and retry with the same key.
     */
    private TransferResult once(long userId, String key, String hash, Supplier<TransferResponse> action) {
        DataAccessException lastFailure = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            Optional<IdempotencyRecord> earlier = idempotency.findByUserIdAndIdemKey(userId, key);
            if (earlier.isPresent()) {
                return replay(earlier.get(), hash);
            }
            try {
                TransferResponse transfer = action.get();
                logCompleted(transfer);
                return new TransferResult(transfer, false);
            } catch (DataIntegrityViolationException | PessimisticLockingFailureException e) {
                // Either an identical request won the race for the key (the next loop replays its result),
                // or MySQL ended this transaction to break a deadlock (the next loop runs it again).
                lastFailure = e;
                log.info("transfer.retry attempt={} cause={}", attempt, e.getClass().getSimpleName());
            }
        }
        throw lastFailure;
    }

    private TransferResult replay(IdempotencyRecord record, String hash) {
        if (!record.getRequestHash().equals(hash)) {
            throw new ApiException(ErrorCode.IDEMPOTENCY_KEY_REUSED,
                    "This Idempotency-Key was already used for a different request.");
        }
        return new TransferResult(transfers.findResponseById(record.getTransferId()).orElseThrow(), true);
    }

    static String fingerprint(TransferType type, TransferRequest request) {
        return Hashing.sha256(String.join("\n", type.name(), request.toWallet(),
                request.amount().setScale(2).toPlainString(), request.note() == null ? "" : request.note()));
    }

    static ApiException transferNotFound() {
        return new ApiException(ErrorCode.TRANSFER_NOT_FOUND, "No transfer has this reference.");
    }

    private static void logCompleted(TransferResponse transfer) {
        log.info("transfer.completed type={} reference={} amount={}", transfer.type(), transfer.reference(),
                transfer.amount());
    }
}
