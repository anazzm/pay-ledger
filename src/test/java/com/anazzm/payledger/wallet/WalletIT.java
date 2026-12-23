package com.anazzm.payledger.wallet;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.anazzm.payledger.ledger.LedgerService;
import com.anazzm.payledger.support.IntegrationTest;
import com.anazzm.payledger.user.Role;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WalletIT extends IntegrationTest {

    private static final String ENTRIES = "/api/v1/wallets/me/entries";

    @Test
    void statementIsPagedNewestFirst() throws Exception {
        Account asha = customerWith("100.00");
        Account ravi = customer();
        for (int amount = 1; amount <= 5; amount++) {
            pay(asha, ravi, amount + ".00", key());
        }
        mvc.perform(getAs(asha, ENTRIES + "?page=0&size=4")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(4)))
                .andExpect(jsonPath("$.items[0].amount").value(5.0))
                .andExpect(jsonPath("$.items[0].balanceAfter").value(85.0))
                .andExpect(jsonPath("$.totalItems").value(6))
                .andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(getAs(asha, ENTRIES + "?page=1&size=4"))
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[1].type").value("DEPOSIT"))
                .andExpect(jsonPath("$.items[1].counterpartyName").value("PayLedger"));
    }

    @Test
    void statementCanBeFilteredByDirectionAndDate() throws Exception {
        Account asha = customerWith("100.00");
        pay(asha, customer(), "1.00", key());
        LocalDate today = LocalDate.now(LedgerService.STATEMENT_ZONE);

        mvc.perform(getAs(asha, ENTRIES + "?direction=DEBIT"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[*].direction", everyItem(is("DEBIT"))));
        // One day of slack keeps the test valid when it runs across midnight.
        mvc.perform(getAs(asha, ENTRIES + "?from={from}&to={to}", today.minusDays(1), today.plusDays(1)))
                .andExpect(jsonPath("$.totalItems").value(2));
        mvc.perform(getAs(asha, ENTRIES + "?to={to}", today.minusDays(2)))
                .andExpect(jsonPath("$.totalItems").value(0));
        mvc.perform(getAs(asha, ENTRIES + "?from={from}&to={to}", today, today.minusDays(1)))
                .andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "size=0", "size=101", "page=abc", "direction=SIDEWAYS", "from=yesterday"})
    void invalidQueryParametersAreRejected(String query) throws Exception {
        mvc.perform(getAs(customer(), ENTRIES + "?" + query)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").exists());
    }

    @Test
    void recipientLookupShowsAShortenedName() throws Exception {
        mvc.perform(getAs(customer(), "/api/v1/wallets/{number}/recipient", customer().wallet()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Test C."));
        mvc.perform(getAs(customer(), "/api/v1/wallets/{number}/recipient", Wallet.TREASURY_NUMBER))
                .andExpect(status().isNotFound());
    }

    @Test
    void staffHaveNoWallet() throws Exception {
        mvc.perform(getAs(staff(Role.ADMIN), "/api/v1/wallets/me")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("WALLET_NOT_FOUND"));
    }
}
