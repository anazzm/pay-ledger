package com.anazzm.payledger.ledger;

import com.anazzm.payledger.transfer.TransferStatus;
import com.anazzm.payledger.transfer.TransferType;
import java.math.BigDecimal;
import java.time.Instant;

public record StatementEntry(String reference, TransferType type, TransferStatus status, EntryDirection direction,
        BigDecimal amount, BigDecimal balanceAfter, String counterpartyWallet, String counterpartyName, String note,
        Instant createdAt) {
}
