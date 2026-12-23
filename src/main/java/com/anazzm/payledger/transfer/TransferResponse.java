package com.anazzm.payledger.transfer;

import java.math.BigDecimal;
import java.time.Instant;

public record TransferResponse(String reference, TransferType type, TransferStatus status, String fromWallet,
        String toWallet, BigDecimal amount, String note, Instant createdAt) {

    static TransferResponse of(Transfer transfer) {
        return new TransferResponse(transfer.getReference(), transfer.getType(), transfer.getStatus(),
                transfer.getFromWallet().getWalletNumber(), transfer.getToWallet().getWalletNumber(),
                transfer.getAmount(), transfer.getNote(), transfer.getCreatedAt());
    }
}
