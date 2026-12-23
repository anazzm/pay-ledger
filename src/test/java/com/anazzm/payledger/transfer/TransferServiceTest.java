package com.anazzm.payledger.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.anazzm.payledger.common.ApiException;
import com.anazzm.payledger.common.ErrorCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DuplicateKeyException;

/** The retry and replay rules, without a database. */
@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    private static final long USER = 7L;
    private static final String KEY = "key-12345678";
    private static final TransferRequest REQUEST =
            new TransferRequest("PL0000000002", new BigDecimal("50"), "Lunch");
    private static final TransferResponse RESPONSE = new TransferResponse("ref-1", TransferType.PAYMENT,
            TransferStatus.COMPLETED, "PL0000000001", "PL0000000002", new BigDecimal("50.00"), "Lunch", Instant.EPOCH);

    @Mock
    private TransferExecutor executor;
    @Mock
    private TransferRepository transfers;
    @Mock
    private IdempotencyRepository idempotency;
    @InjectMocks
    private TransferService service;

    @Test
    void newKeyMovesMoneyOnce() {
        when(idempotency.findByUserIdAndIdemKey(USER, KEY)).thenReturn(Optional.empty());
        when(executor.pay(anyLong(), anyString(), anyString(), any())).thenReturn(RESPONSE);

        assertThat(service.pay(USER, KEY, REQUEST)).isEqualTo(new TransferResult(RESPONSE, false));
    }

    @Test
    void usedKeyReturnsTheFirstResultWithoutMovingMoney() {
        when(idempotency.findByUserIdAndIdemKey(USER, KEY)).thenReturn(Optional.of(completedRecord(REQUEST)));
        when(transfers.findResponseById(99L)).thenReturn(Optional.of(RESPONSE));

        assertThat(service.pay(USER, KEY, REQUEST)).isEqualTo(new TransferResult(RESPONSE, true));
        verify(executor, never()).pay(anyLong(), anyString(), anyString(), any());
    }

    @Test
    void usedKeyWithADifferentAmountIsRejected() {
        TransferRequest other = new TransferRequest(REQUEST.toWallet(), new BigDecimal("51"), REQUEST.note());
        when(idempotency.findByUserIdAndIdemKey(USER, KEY)).thenReturn(Optional.of(completedRecord(other)));

        assertThatThrownBy(() -> service.pay(USER, KEY, REQUEST)).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getCode()).isEqualTo(ErrorCode.IDEMPOTENCY_KEY_REUSED));
    }

    @Test
    void losingTheRaceForAKeyReplaysTheWinner() {
        when(idempotency.findByUserIdAndIdemKey(USER, KEY))
                .thenReturn(Optional.empty(), Optional.of(completedRecord(REQUEST)));
        when(executor.pay(anyLong(), anyString(), anyString(), any())).thenThrow(new DuplicateKeyException("taken"));
        when(transfers.findResponseById(99L)).thenReturn(Optional.of(RESPONSE));

        assertThat(service.pay(USER, KEY, REQUEST).replayed()).isTrue();
    }

    @Test
    void deadlockIsRetried() {
        when(idempotency.findByUserIdAndIdemKey(USER, KEY)).thenReturn(Optional.empty());
        when(executor.pay(anyLong(), anyString(), anyString(), any()))
                .thenThrow(new CannotAcquireLockException("deadlock"))
                .thenReturn(RESPONSE);

        assertThat(service.pay(USER, KEY, REQUEST).replayed()).isFalse();
        verify(executor, times(2)).pay(anyLong(), anyString(), anyString(), any());
    }

    @Test
    void givesUpAfterTheLastAttempt() {
        when(idempotency.findByUserIdAndIdemKey(USER, KEY)).thenReturn(Optional.empty());
        when(executor.pay(anyLong(), anyString(), anyString(), any()))
                .thenThrow(new CannotAcquireLockException("deadlock"));

        assertThatThrownBy(() -> service.pay(USER, KEY, REQUEST)).isInstanceOf(CannotAcquireLockException.class);
        verify(executor, times(TransferService.MAX_ATTEMPTS)).pay(anyLong(), anyString(), anyString(), any());
    }

    @Test
    void businessErrorsAreNotRetried() {
        when(idempotency.findByUserIdAndIdemKey(USER, KEY)).thenReturn(Optional.empty());
        when(executor.pay(anyLong(), anyString(), anyString(), any()))
                .thenThrow(new ApiException(ErrorCode.INSUFFICIENT_FUNDS, "too low"));

        assertThatThrownBy(() -> service.pay(USER, KEY, REQUEST)).isInstanceOf(ApiException.class);
        verify(executor, times(1)).pay(anyLong(), anyString(), anyString(), any());
    }

    @Test
    void fingerprintIgnoresHowTheAmountIsWritten() {
        TransferRequest padded = new TransferRequest(REQUEST.toWallet(), new BigDecimal("50.00"), REQUEST.note());
        assertThat(TransferService.fingerprint(TransferType.PAYMENT, padded))
                .isEqualTo(TransferService.fingerprint(TransferType.PAYMENT, REQUEST))
                .isNotEqualTo(TransferService.fingerprint(TransferType.DEPOSIT, REQUEST));
    }

    private static IdempotencyRecord completedRecord(TransferRequest request) {
        IdempotencyRecord record = new IdempotencyRecord(USER, KEY,
                TransferService.fingerprint(TransferType.PAYMENT, request), Instant.EPOCH);
        record.complete(99L);
        return record;
    }
}
