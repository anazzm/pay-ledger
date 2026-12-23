package com.anazzm.payledger.admin;

import com.anazzm.payledger.wallet.WalletStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record WalletStatusRequest(
        @NotNull(message = "Choose ACTIVE or FROZEN.") WalletStatus status,
        @NotBlank(message = "Give a reason.") @Size(max = 140, message = "Use at most 140 characters.")
        String reason) {
}
