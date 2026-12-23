package com.anazzm.payledger.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.Immutable;

/** Who used a staff power, on what, and why. */
@Entity
@Immutable
@Table(name = "audit_log")
class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long actorId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(32)")
    private AuditAction action;

    @Column(nullable = false)
    private String target;

    private String detail;

    @Column(nullable = false)
    private Instant createdAt;

    protected AuditLog() {
    }

    AuditLog(long actorId, AuditAction action, String target, String detail, Instant createdAt) {
        this.actorId = actorId;
        this.action = action;
        this.target = target;
        this.detail = detail;
        this.createdAt = createdAt;
    }
}
