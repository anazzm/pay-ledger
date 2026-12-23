package com.anazzm.payledger.transfer;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record TransferRequest(
        @NotBlank(message = "Enter a wallet number.")
        @Size(max = 12, message = "Enter a valid wallet number.")
        String toWallet,

        @NotNull(message = "Enter an amount.")
        @DecimalMin(value = "1.00", message = "Enter at least 1.00.")
        @DecimalMax(value = "100000.00", message = "Enter at most 100000.00.")
        @Digits(integer = 6, fraction = 2, message = "Use at most two decimal places.")
        BigDecimal amount,

        @Size(max = 140, message = "Use at most 140 characters.")
        String note) {
}
