package com.anazzm.payledger.ledger;

import com.anazzm.payledger.common.ApiException;
import com.anazzm.payledger.common.ErrorCode;
import com.anazzm.payledger.common.PageResponse;
import com.anazzm.payledger.transfer.Transfer;
import com.anazzm.payledger.wallet.WalletRepository;
import com.anazzm.payledger.wallet.WalletService;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LedgerService {

    /** Statement dates are Indian calendar days, whatever timezone the server runs in. */
    public static final ZoneId STATEMENT_ZONE = ZoneId.of("Asia/Kolkata");

    private static final LocalDate EARLIEST = LocalDate.of(2000, 1, 1);
    private static final LocalDate LATEST = LocalDate.of(2999, 12, 30);

    private final LedgerEntryRepository entries;
    private final WalletRepository wallets;

    LedgerService(LedgerEntryRepository entries, WalletRepository wallets) {
        this.entries = entries;
        this.wallets = wallets;
    }

    /** MANDATORY: entries may only be written inside the transaction that moved the money. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Transfer transfer) {
        entries.saveAll(List.of(
                new LedgerEntry(transfer, transfer.getFromWallet(), transfer.getToWallet(), EntryDirection.DEBIT),
                new LedgerEntry(transfer, transfer.getToWallet(), transfer.getFromWallet(), EntryDirection.CREDIT)));
    }

    @Transactional(readOnly = true)
    public PageResponse<StatementEntry> statement(long ownerId, EntryDirection direction, LocalDate from,
            LocalDate to, int page, int size) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ApiException(ErrorCode.BAD_REQUEST, "The start date must not be after the end date.");
        }
        long walletId = wallets.findIdByOwnerId(ownerId).orElseThrow(WalletService::noWallet);
        return PageResponse.of(entries.statement(walletId, direction, startOf(clamp(from, EARLIEST)),
                startOf(clamp(to, LATEST).plusDays(1)), PageRequest.of(page, size)));
    }

    /** REPEATABLE READ makes all three queries see one snapshot, even while transfers keep running. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public LedgerIntegrity checkIntegrity() {
        BigDecimal sum = wallets.sumOfAllBalances();
        long mismatched = entries.countMismatchedWallets();
        return new LedgerIntegrity(sum.signum() == 0 && mismatched == 0, sum, mismatched, entries.count());
    }

    private static LocalDate clamp(LocalDate date, LocalDate fallback) {
        return date == null || date.isBefore(EARLIEST) || date.isAfter(LATEST) ? fallback : date;
    }

    private static Instant startOf(LocalDate date) {
        return date.atStartOfDay(STATEMENT_ZONE).toInstant();
    }
}
