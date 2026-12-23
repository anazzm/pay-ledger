package com.anazzm.payledger.auth;

import com.anazzm.payledger.common.ApiException;
import com.anazzm.payledger.common.ErrorCode;
import com.anazzm.payledger.common.Hashing;
import com.anazzm.payledger.common.Times;
import com.anazzm.payledger.security.SecurityProperties;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Refresh tokens work once: using one replaces it. If an already-used token comes back later, it was
 * probably stolen, so every session of that user is ended.
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final int TOKEN_BYTES = 32;
    /** Two browser tabs may refresh at the same moment. That is a race, not a theft. */
    static final Duration RACE_WINDOW = Duration.ofSeconds(10);

    private final RefreshTokenRepository tokens;
    private final SecurityProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    RefreshTokenService(RefreshTokenRepository tokens, SecurityProperties properties, Clock clock) {
        this.tokens = tokens;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public String issue(long userId) {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = Times.now(clock);
        tokens.save(new RefreshToken(userId, Hashing.sha256(raw), now, now.plus(properties.refreshTokenTtl())));
        return raw;
    }

    /** Uses up the token and returns its owner. Revoking sessions must survive the exception that reports it. */
    @Transactional(noRollbackFor = ApiException.class)
    public long consume(String raw) {
        Instant now = Times.now(clock);
        RefreshToken token = tokens.findByTokenHash(Hashing.sha256(raw))
                .orElseThrow(RefreshTokenService::invalid);
        if (token.isExpired(now)) {
            throw invalid();
        }
        if (token.getRevokedAt() == null && tokens.revoke(token.getId(), now) == 1) {
            return token.getUserId();
        }
        // Null here means another request revoked it between our read and our update.
        if (token.getRevokedAt() == null || token.getRevokedAt().plus(RACE_WINDOW).isAfter(now)) {
            throw new ApiException(ErrorCode.REFRESH_TOKEN_ROTATED, "This session was just refreshed elsewhere.");
        }
        tokens.revokeAll(token.getUserId(), now);
        log.warn("auth.refresh_token_reuse userId={}", token.getUserId());
        throw invalid();
    }

    @Transactional
    public void revoke(String raw) {
        // Deleted, not marked as used: a marked token looks like one that was just rotated, which invites a retry.
        tokens.deleteByTokenHash(Hashing.sha256(raw));
    }

    @Transactional
    public void revokeAll(long userId) {
        tokens.revokeAll(userId, Times.now(clock));
    }

    private static ApiException invalid() {
        return new ApiException(ErrorCode.REFRESH_TOKEN_INVALID, "Your session has ended. Sign in again.");
    }
}
