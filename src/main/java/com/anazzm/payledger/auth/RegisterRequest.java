package com.anazzm.payledger.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Enter your full name.")
        @Size(max = 100, message = "Use at most 100 characters.")
        String fullName,

        @NotBlank(message = "Enter your email address.")
        @Email(message = "Enter a valid email address.")
        @Size(max = 254, message = "Use at most 254 characters.")
        String email,

        // BCrypt ignores everything after 72 bytes. Limiting to 72 ASCII characters keeps that honest.
        @NotBlank(message = "Choose a password.")
        @Size(min = 10, max = 72, message = "Use 10 to 72 characters.")
        @Pattern(regexp = "[\\x20-\\x7E]*", message = "Use only English letters, digits and symbols.")
        String password) {
}
