package com.anazzm.payledger.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.anazzm.payledger.support.IntegrationTest;
import com.anazzm.payledger.transfer.TransferRequest;
import com.anazzm.payledger.user.Role;
import jakarta.servlet.http.Cookie;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class AdminIT extends IntegrationTest {

    @Test
    void depositCreditsTheWalletAndIsAudited() throws Exception {
        Account admin = staff(Role.ADMIN);
        Account asha = customer();
        String key = key();
        for (int expected : new int[] {201, 200}) {
            mvc.perform(postAs(admin, "/api/v1/admin/deposits", transferJson(asha.wallet(), "500.00"))
                    .header("Idempotency-Key", key)).andExpect(status().is(expected));
        }
        assertThat(balanceOf(asha)).isEqualByComparingTo("500.00");
        mvc.perform(getAs(admin, "/api/v1/admin/audit-log?size=1"))
                .andExpect(jsonPath("$.items[0].action").value("DEPOSIT"))
                .andExpect(jsonPath("$.items[0].actorEmail").value(admin.email()))
                .andExpect(jsonPath("$.items[0].target").value(asha.wallet()));
    }

    @Test
    void reversalReturnsTheMoneyOnce() throws Exception {
        Account admin = staff(Role.ADMIN);
        Account asha = customerWith("100.00");
        Account ravi = customer();
        String reference = payReference(asha, ravi, "30.00");
        String path = "/api/v1/admin/transfers/" + reference + "/reversal";

        mvc.perform(postAs(admin, path, """
                {"reason": "Sent by mistake"}""")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("REVERSAL"))
                .andExpect(jsonPath("$.fromWallet").value(ravi.wallet()));
        assertThat(balanceOf(asha)).isEqualByComparingTo("100.00");
        assertThat(balanceOf(ravi)).isEqualByComparingTo("0.00");

        mvc.perform(postAs(admin, path, """
                {"reason": "Again"}""")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TRANSFER_NOT_REVERSIBLE"));
        mvc.perform(getAs(admin, "/api/v1/admin/transfers?status=REVERSED&type=PAYMENT&size=100"))
                .andExpect(jsonPath("$.items[*].reference", hasItem(reference)));
        assertThat(ledger.checkIntegrity().balanced()).isTrue();
    }

    @Test
    void aReversalCannotBeReversed() throws Exception {
        Account admin = staff(Role.ADMIN);
        String payment = payReference(customerWith("100.00"), customer(), "30.00");
        String reversal = transfers.reverse(admin.id(), payment, "Mistake").reference();
        mvc.perform(postAs(admin, "/api/v1/admin/transfers/" + reversal + "/reversal", """
                {"reason": "Undo"}""")).andExpect(status().isConflict());
    }

    @Test
    void reversalFailsCleanlyWhenTheMoneyIsSpent() throws Exception {
        Account admin = staff(Role.ADMIN);
        Account asha = customerWith("100.00");
        Account ravi = customer();
        String reference = payReference(asha, ravi, "30.00");
        pay(ravi, customer(), "30.00", key());

        mvc.perform(postAs(admin, "/api/v1/admin/transfers/" + reference + "/reversal", """
                {"reason": "Too late"}""")).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_FUNDS"));
        mvc.perform(getAs(asha, "/api/v1/transfers/{ref}", reference))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }

    @Test
    void frozenWalletCannotSendOrReceiveUntilUnfrozen() throws Exception {
        Account admin = staff(Role.ADMIN);
        Account asha = customerWith("100.00");
        Account ravi = customerWith("100.00");
        setStatus(admin, asha, "FROZEN");
        for (Account[] parties : new Account[][] {{asha, ravi}, {ravi, asha}}) {
            pay(parties[0], parties[1], "10.00", key()).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("WALLET_FROZEN"));
        }
        setStatus(admin, asha, "ACTIVE");
        pay(asha, ravi, "10.00", key()).andExpect(status().isCreated());
    }

    @Test
    void changingARoleEndsTheUsersSessions() throws Exception {
        Account admin = staff(Role.ADMIN);
        Account asha = customer();
        String refresh = auth.login(new com.anazzm.payledger.auth.LoginRequest(asha.email(), PASSWORD)).refreshToken();

        mvc.perform(patchAs(admin, "/api/v1/admin/users/" + asha.id() + "/role", """
                {"role": "SUPPORT"}""")).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("SUPPORT"));
        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", refresh)))
                .andExpect(status().isUnauthorized());
        mvc.perform(patchAs(admin, "/api/v1/admin/users/" + admin.id() + "/role", """
                {"role": "USER"}""")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CANNOT_CHANGE_OWN_ROLE"));
    }

    @Test
    void usersCanBeFoundByEmailNameOrWallet() throws Exception {
        Account support = staff(Role.SUPPORT);
        Account asha = customerWith("42.00");
        for (String query : new String[] {asha.email(), asha.wallet()}) {
            mvc.perform(getAs(support, "/api/v1/admin/users?query={q}", query)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.items", hasSize(1)))
                    .andExpect(jsonPath("$.items[0].balance").value(42.0))
                    .andExpect(jsonPath("$.items[0].walletStatus").value("ACTIVE"));
        }
    }

    @Test
    void missingTargetsReturn404() throws Exception {
        Account admin = staff(Role.ADMIN);
        mvc.perform(postAs(admin, "/api/v1/admin/transfers/none/reversal", """
                {"reason": "x"}""")).andExpect(status().isNotFound());
        mvc.perform(patchAs(admin, "/api/v1/admin/users/999999999/role", """
                {"role": "USER"}""")).andExpect(status().isNotFound());
        mvc.perform(patchAs(admin, "/api/v1/admin/wallets/PLTREASURY/status", """
                {"status": "FROZEN", "reason": "x"}""")).andExpect(status().isNotFound());
    }

    @Test
    void integrityReportIsBalanced() throws Exception {
        customerWith("10.00");
        mvc.perform(getAs(staff(Role.SUPPORT), "/api/v1/admin/ledger/integrity")).andExpect(status().isOk())
                .andExpect(jsonPath("$.balanced").value(true))
                .andExpect(jsonPath("$.sumOfAllBalances").value(0.0))
                .andExpect(jsonPath("$.mismatchedWallets").value(0));
    }

    private String payReference(Account from, Account to, String amount) {
        return transfers.pay(from.id(), key(), new TransferRequest(to.wallet(), new BigDecimal(amount), null))
                .transfer().reference();
    }

    private void setStatus(Account admin, Account target, String status) throws Exception {
        mvc.perform(patchAs(admin, "/api/v1/admin/wallets/" + target.wallet() + "/status", """
                {"status": "%s", "reason": "Suspicious activity"}""".formatted(status)))
                .andExpect(status().isNoContent());
    }
}
