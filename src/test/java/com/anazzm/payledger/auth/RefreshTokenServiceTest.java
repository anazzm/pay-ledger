package com.anazzm.payledger.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.anazzm.payledger.common.ApiException;
import com.anazzm.payledger.common.ErrorCode;
import com.anazzm.payledger.common.Hashing;
import com.anazzm.payledger.security.SecurityProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class RefreshTokenServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");
    private static final long USER = 7L;
    private static final String RAW = "raw-token";

    private final RefreshTokenRepository tokens = mock(RefreshTokenRepository.class);
    private RefreshTokenService service;

    @BeforeEach
    void setUp() {
        SecurityProperties properties = new SecurityProperties("x".repeat(32), "test", Duration.ofMinutes(15),
                Duration.ofDays(7), false);
        service = new RefreshTokenService(tokens, properties, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void storesOnlyTheHashOfANewToken() {
        String raw = service.issue(USER);

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(tokens).save(saved.capture());
        assertThat(saved.getValue()).hasFieldOrPropertyWithValue("tokenHash", Hashing.sha256(raw))
                .hasFieldOrPropertyWithValue("expiresAt", NOW.plus(Duration.ofDays(7)));
        assertThat(service.issue(USER)).isNotEqualTo(raw);
    }

    @Test
    void activeTokenIsUsedUp() {
        stored(NOW.plusSeconds(60), null);
        when(tokens.revoke(1L, NOW)).thenReturn(1);
        assertThat(service.consume(RAW)).isEqualTo(USER);
    }

    @Test
    void expiredTokenIsRejected() {
        stored(NOW, null);
        assertFails(ErrorCode.REFRESH_TOKEN_INVALID);
        verify(tokens, never()).revoke(anyLong(), any());
    }

    @Test
    void unknownTokenIsRejected() {
        when(tokens.findByTokenHash(any())).thenReturn(Optional.empty());
        assertFails(ErrorCode.REFRESH_TOKEN_INVALID);
    }

    @Test
    void losingARaceDoesNotEndTheSession() {
        stored(NOW.plusSeconds(60), null);
        when(tokens.revoke(1L, NOW)).thenReturn(0);
        assertFails(ErrorCode.REFRESH_TOKEN_ROTATED);
        verify(tokens, never()).revokeAll(anyLong(), any());
    }

    @Test
    void reuseWithinTheRaceWindowDoesNotEndTheSession() {
        stored(NOW.plusSeconds(60), NOW.minus(RefreshTokenService.RACE_WINDOW).plusMillis(1));
        assertFails(ErrorCode.REFRESH_TOKEN_ROTATED);
        verify(tokens, never()).revokeAll(anyLong(), any());
    }

    @Test
    void laterReuseEndsEverySessionOfTheUser() {
        stored(NOW.plusSeconds(60), NOW.minus(RefreshTokenService.RACE_WINDOW));
        assertFails(ErrorCode.REFRESH_TOKEN_INVALID);
        verify(tokens).revokeAll(USER, NOW);
    }

    private void stored(Instant expiresAt, Instant revokedAt) {
        RefreshToken token = new RefreshToken(USER, Hashing.sha256(RAW), NOW.minusSeconds(3600), expiresAt);
        ReflectionTestUtils.setField(token, "id", 1L);
        ReflectionTestUtils.setField(token, "revokedAt", revokedAt);
        when(tokens.findByTokenHash(Hashing.sha256(RAW))).thenReturn(Optional.of(token));
    }

    private void assertFails(ErrorCode expected) {
        assertThatThrownBy(() -> service.consume(RAW)).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getCode()).isEqualTo(expected));
    }
}
