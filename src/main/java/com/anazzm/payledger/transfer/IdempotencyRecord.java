package com.anazzm.payledger.transfer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Remembers which transfer a client's Idempotency-Key produced. */
@Entity
@Table(name = "idempotency_records")
class IdempotencyRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private String idemKey;

    @Column(nullable = false)
    private String requestHash;

    private Long transferId;

    @Column(nullable = false)
    private Instant createdAt;

    protected IdempotencyRecord() {
    }

    IdempotencyRecord(long userId, String idemKey, String requestHash, Instant createdAt) {
        this.userId = userId;
        this.idemKey = idemKey;
        this.requestHash = requestHash;
        this.createdAt = createdAt;
    }

    void complete(Long completedTransferId) {
        this.transferId = completedTransferId;
    }

    String getRequestHash() {
        return requestHash;
    }

    Long getTransferId() {
        return transferId;
    }
}
