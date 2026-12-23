package com.anazzm.payledger.ledger;

import java.math.BigDecimal;

public record LedgerIntegrity(boolean balanced, BigDecimal sumOfAllBalances, long mismatchedWallets, long entries) {
}
