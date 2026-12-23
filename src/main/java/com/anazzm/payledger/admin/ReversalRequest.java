package com.anazzm.payledger.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReversalRequest(
        @NotBlank(message = "Give a reason.") @Size(max = 140, message = "Use at most 140 characters.")
        String reason) {
}
