package com.anazzm.payledger.audit;

import com.anazzm.payledger.common.PageResponse;
import com.anazzm.payledger.common.Times;
import java.time.Clock;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository entries;
    private final Clock clock;

    AuditService(AuditLogRepository entries, Clock clock) {
        this.entries = entries;
        this.clock = clock;
    }

    /** MANDATORY: an action and its audit entry are saved together, so neither can exist alone. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void record(long actorId, AuditAction action, String target, String detail) {
        entries.save(new AuditLog(actorId, action, target, detail, Times.now(clock)));
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditEntryResponse> latest(int page, int size) {
        return PageResponse.of(entries.latest(PageRequest.of(page, size)));
    }
}
