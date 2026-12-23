package com.anazzm.payledger.wallet;

import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface WalletRepository extends JpaRepository<Wallet, Long> {

    @Query("""
            select new com.anazzm.payledger.wallet.WalletResponse(w.walletNumber, w.balance, w.status, w.createdAt)
            from Wallet w where w.owner.id = :ownerId
            """)
    Optional<WalletResponse> findSummaryByOwnerId(long ownerId);

    @Query("select u.fullName from Wallet w join w.owner u where w.walletNumber = :walletNumber")
    Optional<String> findOwnerName(String walletNumber);

    /**
     * Returns the id only. Loading the entity here would leave an unlocked, possibly stale copy in the
     * persistence context, and Hibernate would keep using it after the lock is taken.
     */
    @Query("select w.id from Wallet w where w.owner.id = :ownerId")
    Optional<Long> findIdByOwnerId(long ownerId);

    @Query("""
            select w.id from Wallet w
            where w.walletNumber = :walletNumber and w.type = com.anazzm.payledger.wallet.WalletType.USER
            """)
    Optional<Long> findUserWalletId(String walletNumber);

    @Query("select w.id from Wallet w where w.walletNumber = :walletNumber")
    Optional<Long> findIdByNumber(String walletNumber);

    /** SELECT ... FOR UPDATE: other transfers touching this wallet wait here. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from Wallet w where w.id = :id")
    Optional<Wallet> lockById(long id);

    @Query("select sum(w.balance) from Wallet w")
    BigDecimal sumOfAllBalances();
}
