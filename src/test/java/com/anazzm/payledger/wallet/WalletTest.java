package com.anazzm.payledger.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anazzm.payledger.common.ApiException;
import com.anazzm.payledger.common.ErrorCode;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WalletTest {

    private final Wallet wallet = new Wallet("PL0000000001", null, Instant.EPOCH);

    @Test
    void startsEmptyAndActive() {
        assertThat(wallet.getBalance()).isEqualByComparingTo("0.00");
        assertThat(wallet.getStatus()).isEqualTo(WalletStatus.ACTIVE);
    }

    @Test
    void canSpendExactlyTheWholeBalance() {
        wallet.credit(new BigDecimal("10.00"));
        wallet.debit(new BigDecimal("10.00"));
        assertThat(wallet.getBalance()).isEqualByComparingTo("0.00");
    }

    @Test
    void cannotSpendOnePaisaMoreThanTheBalance() {
        wallet.credit(new BigDecimal("10.00"));
        assertThatThrownBy(() -> wallet.debit(new BigDecimal("10.01")))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.INSUFFICIENT_FUNDS));
        assertThat(wallet.getBalance()).isEqualByComparingTo("10.00");
    }

    @Test
    void addsDecimalsExactly() {
        for (int i = 0; i < 10; i++) {
            wallet.credit(new BigDecimal("0.10"));
        }
        assertThat(wallet.getBalance()).isEqualTo(new BigDecimal("1.00"));
    }

    @Test
    void frozenWalletIsRejectedUntilUnfrozen() {
        wallet.changeStatus(WalletStatus.FROZEN);
        assertThatThrownBy(wallet::requireActive).isInstanceOf(ApiException.class);
        wallet.changeStatus(WalletStatus.ACTIVE);
        wallet.requireActive();
    }

    @ParameterizedTest
    @CsvSource({"Bina Kumari Nair,Bina N.", "Asha Menon,Asha M.", "Madonna,Madonna", "'  Ravi   Iyer ',Ravi I."})
    void shortensNamesForPrivacy(String fullName, String expected) {
        assertThat(WalletService.shorten(fullName)).isEqualTo(expected);
    }
}
