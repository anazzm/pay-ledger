package com.anazzm.payledger.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query(value = """
            select new com.anazzm.payledger.audit.AuditEntryResponse(
                a.id, u.email, a.action, a.target, a.detail, a.createdAt)
            from AuditLog a join User u on u.id = a.actorId
            order by a.createdAt desc, a.id desc
            """,
            countQuery = "select count(a) from AuditLog a")
    Page<AuditEntryResponse> latest(Pageable pageable);
}
