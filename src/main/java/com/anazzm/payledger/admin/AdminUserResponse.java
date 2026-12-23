package com.anazzm.payledger.admin;

import com.anazzm.payledger.user.Role;
import com.anazzm.payledger.wallet.WalletStatus;
import java.math.BigDecimal;
import java.time.Instant;

/** The wallet fields are null for staff, who have no wallet. */
public record AdminUserResponse(Long id, String email, String fullName, Role role, Instant createdAt,
        String walletNumber, BigDecimal balance, WalletStatus walletStatus) {
}
