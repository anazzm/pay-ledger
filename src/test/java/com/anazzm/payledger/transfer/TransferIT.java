package com.anazzm.payledger.transfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.anazzm.payledger.support.IntegrationTest;
import com.anazzm.payledger.user.Role;
import com.anazzm.payledger.wallet.Wallet;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TransferIT extends IntegrationTest {

    @Test
    void movesMoneyAndWritesBothSidesOfTheLedger() throws Exception {
        Account asha = customerWith("1000.00");
        Account ravi = customer();

        pay(asha, ravi, "250.75", key()).andExpect(status().isCreated())
                .andExpect(header().string("Idempotency-Replayed", "false"))
                .andExpect(jsonPath("$.type").value("PAYMENT"))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.amount").value(250.75))
                .andExpect(jsonPath("$.fromWallet").value(asha.wallet()))
                .andExpect(jsonPath("$.toWallet").value(ravi.wallet()));

        assertThat(balanceOf(asha)).isEqualByComparingTo("749.25");
        assertThat(balanceOf(ravi)).isEqualByComparingTo("250.75");
        mvc.perform(getAs(asha, "/api/v1/wallets/me/entries"))
                .andExpect(jsonPath("$.items[0].direction").value("DEBIT"))
                .andExpect(jsonPath("$.items[0].balanceAfter").value(749.25))
                .andExpect(jsonPath("$.items[0].counterpartyWallet").value(ravi.wallet()));
        mvc.perform(getAs(ravi, "/api/v1/wallets/me/entries"))
                .andExpect(jsonPath("$.items[0].direction").value("CREDIT"))
                .andExpect(jsonPath("$.items[0].balanceAfter").value(250.75));
        assertThat(ledger.checkIntegrity().balanced()).isTrue();
    }

    @Test
    void repeatingARequestDoesNotPayTwice() throws Exception {
        Account asha = customerWith("100.00");
        Account ravi = customer();
        String key = key();

        String first = pay(asha, ravi, "40.00", key).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String second = pay(asha, ravi, "40.00", key).andExpect(status().isOk())
                .andExpect(header().string("Idempotency-Replayed", "true"))
                .andReturn().getResponse().getContentAsString();

        assertThat(second).isEqualTo(first);
        assertThat(balanceOf(asha)).isEqualByComparingTo("60.00");
    }

    @Test
    void aKeyCannotBeReusedForADifferentPayment() throws Exception {
        Account asha = customerWith("100.00");
        Account ravi = customer();
        String key = key();
        pay(asha, ravi, "40.00", key).andExpect(status().isCreated());
        pay(asha, ravi, "41.00", key).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
        assertThat(balanceOf(asha)).isEqualByComparingTo("60.00");
    }

    @Test
    void twoUsersMayPickTheSameKey() throws Exception {
        Account asha = customerWith("100.00");
        Account ravi = customerWith("100.00");
        String key = key();
        pay(asha, ravi, "10.00", key).andExpect(status().isCreated());
        pay(ravi, asha, "20.00", key).andExpect(status().isCreated());
        assertThat(balanceOf(asha)).isEqualByComparingTo("110.00");
    }

    @Test
    void aRejectedPaymentChangesNothingAndItsKeyStaysUsable() throws Exception {
        Account asha = customerWith("10.00");
        Account ravi = customer();
        String key = key();
        pay(asha, ravi, "10.01", key).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_FUNDS"));
        assertThat(balanceOf(asha)).isEqualByComparingTo("10.00");
        assertThat(balanceOf(ravi)).isEqualByComparingTo("0.00");

        transfers.deposit(staff(Role.ADMIN).id(), key(),
                new TransferRequest(asha.wallet(), new BigDecimal("5.00"), null));
        pay(asha, ravi, "10.01", key).andExpect(status().isCreated());
    }

    @Test
    void cannotPayYourselfAMissingWalletOrTheTreasury() throws Exception {
        Account asha = customerWith("100.00");
        pay(asha, asha, "10.00", key()).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("SELF_TRANSFER"));
        for (String wallet : new String[] {"PL-MISSING", Wallet.TREASURY_NUMBER}) {
            mvc.perform(postAs(asha, "/api/v1/transfers", transferJson(wallet, "10.00"))
                            .header("Idempotency-Key", key()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("RECIPIENT_NOT_FOUND"));
        }
        assertThat(balanceOf(asha)).isEqualByComparingTo("100.00");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.99", "-5", "10.001", "100000.01", "null"})
    void invalidAmountsAreRejected(String amount) throws Exception {
        Account asha = customerWith("100.00");
        pay(asha, customer(), amount, key()).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.amount").exists());
    }

    @Test
    void theIdempotencyKeyIsRequiredAndChecked() throws Exception {
        Account asha = customerWith("100.00");
        String json = transferJson(customer().wallet(), "10.00");
        mvc.perform(postAs(asha, "/api/v1/transfers", json)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        mvc.perform(postAs(asha, "/api/v1/transfers", json).header("Idempotency-Key", "short"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.idempotencyKey").exists());
    }

    @Test
    void onlyThePartiesAndStaffCanSeeATransfer() throws Exception {
        Account asha = customerWith("100.00");
        Account ravi = customer();
        String body = pay(asha, ravi, "10.00", key()).andReturn().getResponse().getContentAsString();
        String reference = body.replaceAll(".*\"reference\":\"([^\"]+)\".*", "$1");

        for (Account allowed : new Account[] {asha, ravi, staff(Role.SUPPORT), staff(Role.ADMIN)}) {
            mvc.perform(getAs(allowed, "/api/v1/transfers/{ref}", reference)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.reference").value(reference));
        }
        mvc.perform(getAs(customer(), "/api/v1/transfers/{ref}", reference)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TRANSFER_NOT_FOUND"));
    }
}
