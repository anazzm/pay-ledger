package com.anazzm.payledger.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.anazzm.payledger.auth.AuthService;
import com.anazzm.payledger.auth.RegisterRequest;
import com.anazzm.payledger.common.Times;
import com.anazzm.payledger.ledger.LedgerService;
import com.anazzm.payledger.security.TokenService;
import com.anazzm.payledger.transfer.TransferRequest;
import com.anazzm.payledger.transfer.TransferService;
import com.anazzm.payledger.user.Role;
import com.anazzm.payledger.user.User;
import com.anazzm.payledger.user.UserRepository;
import com.anazzm.payledger.wallet.WalletService;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Starts the whole application once against a real MySQL. Tests create their own users and never share them. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestDatabaseConfig.class)
public abstract class IntegrationTest {

    protected static final String PASSWORD = "correct-horse-1";

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected AuthService auth;
    @Autowired
    protected TransferService transfers;
    @Autowired
    protected WalletService wallets;
    @Autowired
    protected LedgerService ledger;
    @Autowired
    protected UserRepository users;
    @Autowired
    private TokenService tokens;
    @Autowired
    private Clock clock;

    protected record Account(long id, String email, String token, String wallet) {
    }

    protected Account customer() {
        String email = randomEmail();
        var session = auth.register(new RegisterRequest("Test Customer", email, PASSWORD)).response();
        long id = session.user().id();
        return new Account(id, email, session.accessToken(), wallets.summary(id).walletNumber());
    }

    protected Account customerWith(String balance) {
        Account account = customer();
        transfers.deposit(staff(Role.ADMIN).id(), key(), new TransferRequest(account.wallet(),
                new BigDecimal(balance), "Test deposit"));
        return account;
    }

    protected Account staff(Role role) {
        String email = randomEmail();
        User user = users.save(new User(email, "not-a-real-hash", "Test " + role, role, Times.now(clock)));
        return new Account(user.getId(), email, tokens.issueAccessToken(user), null);
    }

    protected BigDecimal balanceOf(Account account) {
        return wallets.summary(account.id()).balance();
    }

    protected static String key() {
        return UUID.randomUUID().toString();
    }

    protected static String randomEmail() {
        return UUID.randomUUID() + "@example.test";
    }

    protected static String transferJson(String toWallet, String amount) {
        return """
                {"toWallet": "%s", "amount": %s, "note": "Lunch"}""".formatted(toWallet, amount);
    }

    protected ResultActions pay(Account from, Account to, String amount, String key) throws Exception {
        return mvc.perform(postAs(from, "/api/v1/transfers", transferJson(to.wallet(), amount))
                .header("Idempotency-Key", key));
    }

    protected static MockHttpServletRequestBuilder getAs(Account account, String path, Object... variables) {
        return get(path, variables).header(HttpHeaders.AUTHORIZATION, "Bearer " + account.token());
    }

    protected static MockHttpServletRequestBuilder postAs(Account account, String path, String json) {
        return post(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + account.token())
                .contentType(MediaType.APPLICATION_JSON).content(json);
    }

    protected static MockHttpServletRequestBuilder patchAs(Account account, String path, String json) {
        return patch(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + account.token())
                .contentType(MediaType.APPLICATION_JSON).content(json);
    }
}
