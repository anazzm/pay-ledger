package com.anazzm.payledger.admin;

import com.anazzm.payledger.user.Role;
import jakarta.validation.constraints.NotNull;

public record RoleRequest(@NotNull(message = "Choose USER, SUPPORT or ADMIN.") Role role) {
}
