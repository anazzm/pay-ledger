package com.anazzm.payledger.admin;

import com.anazzm.payledger.user.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

interface AdminUserRepository extends Repository<User, Long> {

    /** One query for users and their wallets, so listing N users never costs N+1 queries. */
    @Query(value = """
            select new com.anazzm.payledger.admin.AdminUserResponse(
                u.id, u.email, u.fullName, u.role, u.createdAt, w.walletNumber, w.balance, w.status)
            from User u left join Wallet w on w.owner = u
            where u.email like concat('%', :query, '%') or u.fullName like concat('%', :query, '%')
               or w.walletNumber = :query
            order by u.id desc
            """,
            countQuery = """
            select count(u) from User u left join Wallet w on w.owner = u
            where u.email like concat('%', :query, '%') or u.fullName like concat('%', :query, '%')
               or w.walletNumber = :query
            """)
    Page<AdminUserResponse> search(String query, Pageable pageable);
}
