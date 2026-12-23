package com.anazzm.payledger.transfer;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface IdempotencyRepository extends JpaRepository<IdempotencyRecord, Long> {

    Optional<IdempotencyRecord> findByUserIdAndIdemKey(long userId, String idemKey);
}
