package com.anazzm.payledger.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Enter your email address.") @Size(max = 254) String email,
        @NotBlank(message = "Enter your password.") @Size(max = 72, message = "Use at most 72 characters.")
        String password) {
}
