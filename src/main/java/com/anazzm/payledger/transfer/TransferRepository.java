package com.anazzm.payledger.transfer;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface TransferRepository extends JpaRepository<Transfer, Long> {

    String AS_RESPONSE = """
            select new com.anazzm.payledger.transfer.TransferResponse(
                t.reference, t.type, t.status, f.walletNumber, r.walletNumber, t.amount, t.note, t.createdAt)
            from Transfer t join t.fromWallet f join t.toWallet r
            """;

    @Query(AS_RESPONSE + "where t.id = :id")
    Optional<TransferResponse> findResponseById(long id);

    @Query(AS_RESPONSE + "where t.reference = :reference")
    Optional<TransferResponse> findResponseByReference(String reference);

    /** The same transfer, but only if the user is one of its two parties. */
    @Query(AS_RESPONSE + "where t.reference = :reference and (f.owner.id = :userId or r.owner.id = :userId)")
    Optional<TransferResponse> findOwnResponse(String reference, long userId);

    @Query(value = AS_RESPONSE + """
            where (:type is null or t.type = :type) and (:status is null or t.status = :status)
            order by t.createdAt desc, t.id desc
            """,
            countQuery = """
            select count(t) from Transfer t
            where (:type is null or t.type = :type) and (:status is null or t.status = :status)
            """)
    Page<TransferResponse> search(TransferType type, TransferStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Transfer t where t.reference = :reference")
    Optional<Transfer> lockByReference(String reference);
}
