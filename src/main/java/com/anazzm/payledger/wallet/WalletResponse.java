package com.anazzm.payledger.wallet;

import java.math.BigDecimal;
import java.time.Instant;

public record WalletResponse(String walletNumber, BigDecimal balance, WalletStatus status, Instant createdAt) {
}
