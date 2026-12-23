package com.anazzm.payledger.audit;

import java.time.Instant;

public record AuditEntryResponse(Long id, String actorEmail, AuditAction action, String target, String detail,
        Instant createdAt) {
}
