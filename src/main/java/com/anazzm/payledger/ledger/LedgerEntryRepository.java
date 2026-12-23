package com.anazzm.payledger.ledger;

import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {

    /** Everything a statement page shows in one query. Uses ix_ledger_wallet_created. */
    @Query(value = """
            select new com.anazzm.payledger.ledger.StatementEntry(
                t.reference, t.type, t.status, e.direction, e.amount, e.balanceAfter,
                c.walletNumber, coalesce(o.fullName, 'PayLedger'), t.note, e.createdAt)
            from LedgerEntry e join e.transfer t join e.counterparty c left join c.owner o
            where e.wallet.id = :walletId and e.createdAt >= :from and e.createdAt < :to
              and (:direction is null or e.direction = :direction)
            order by e.createdAt desc, e.id desc
            """,
            countQuery = """
            select count(e) from LedgerEntry e
            where e.wallet.id = :walletId and e.createdAt >= :from and e.createdAt < :to
              and (:direction is null or e.direction = :direction)
            """)
    Page<StatementEntry> statement(long walletId, EntryDirection direction, Instant from, Instant to,
            Pageable pageable);

    /** Wallets whose stored balance differs from what their entries add up to. Must always be zero. */
    @Query(value = """
            select count(*) from (
                select w.id from wallets w left join ledger_entries e on e.wallet_id = w.id
                group by w.id, w.balance
                having w.balance <> coalesce(sum(case when e.direction = 'CREDIT' then e.amount else -e.amount end), 0)
            ) mismatched
            """, nativeQuery = true)
    long countMismatchedWallets();
}
