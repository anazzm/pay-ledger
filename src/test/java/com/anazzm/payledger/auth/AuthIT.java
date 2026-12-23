package com.anazzm.payledger.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.anazzm.payledger.support.IntegrationTest;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

class AuthIT extends IntegrationTest {

    @Autowired
    private JdbcClient jdbc;

    @Test
    void registeringOpensAnEmptyWalletAndSignsIn() throws Exception {
        String email = randomEmail();
        String body = send("/register", """
                {"fullName": "Asha Menon", "email": "%s", "password": "%s"}""".formatted(email.toUpperCase(), PASSWORD))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andExpect(jsonPath("$.expiresInSeconds").value(900))
                .andExpect(cookie().httpOnly("refresh_token", true))
                .andExpect(cookie().sameSite("refresh_token", "Strict"))
                .andExpect(cookie().path("refresh_token", "/api/v1/auth"))
                .andReturn().getResponse().getContentAsString();

        String token = body.replaceAll(".*\"accessToken\":\"([^\"]+)\".*", "$1");
        mvc.perform(get("/api/v1/wallets/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(0.0))
                .andExpect(jsonPath("$.walletNumber").value(matchesPattern("PL\\d{10}")));
        mvc.perform(get("/api/v1/users/me").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.fullName").value("Asha Menon"));
    }

    @Test
    void passwordsAreStoredAsBcryptHashes() {
        String hash = users.findByEmail(customer().email()).orElseThrow().getPasswordHash();
        assertThat(hash).startsWith("$2").doesNotContain(PASSWORD);
    }

    @Test
    void anEmailCanBeRegisteredOnlyOnce() throws Exception {
        send("/register", """
                {"fullName": "Copy Cat", "email": "%s", "password": "%s"}""".formatted(customer().email(), PASSWORD))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_REGISTERED"));
    }

    @Test
    void registrationReportsEveryInvalidField() throws Exception {
        send("/register", """
                {"fullName": " ", "email": "nope", "password": "short"}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").value("Use 10 to 72 characters."));
    }

    @Test
    void wrongPasswordAndUnknownEmailLookTheSame() throws Exception {
        for (String email : new String[] {customer().email(), randomEmail()}) {
            login(email, "wrong-password").andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                    .andExpect(jsonPath("$.detail").value("Email or password is incorrect."));
        }
    }

    @Test
    void refreshingReplacesTheToken() throws Exception {
        Cookie first = signIn(customer());
        Cookie second = refresh(first).andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").exists())
                .andReturn().getResponse().getCookie("refresh_token");
        assertThat(second.getValue()).isNotEqualTo(first.getValue());
        refresh(second).andExpect(status().isOk());
    }

    @Test
    void reusingAnOldRefreshTokenEndsAllSessions() throws Exception {
        Account account = customer();
        Cookie stolen = signIn(account);
        Cookie current = refresh(stolen).andReturn().getResponse().getCookie("refresh_token");
        // Pretend the rotation happened a minute ago, so this is a theft and not two tabs racing.
        jdbc.sql("update refresh_tokens set revoked_at = revoked_at - interval 1 minute where user_id = ?")
                .param(account.id()).update();

        refresh(stolen).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
        refresh(current).andExpect(status().isUnauthorized());
        assertThat(jdbc.sql("select count(*) from refresh_tokens where user_id = ? and revoked_at is null")
                .param(account.id()).query(Long.class).single()).isZero();
    }

    @Test
    void signingOutEndsTheSessionAndClearsTheCookie() throws Exception {
        Cookie session = signIn(customer());
        mvc.perform(post("/api/v1/auth/logout").cookie(session))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("refresh_token", 0));
        refresh(session).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
    }

    @Test
    void refreshAndLogoutWithoutASessionAreHandled() throws Exception {
        mvc.perform(post("/api/v1/auth/refresh")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_INVALID"));
        mvc.perform(post("/api/v1/auth/logout")).andExpect(status().isNoContent());
    }

    private Cookie signIn(Account account) throws Exception {
        return login(account.email(), PASSWORD).andExpect(status().isOk())
                .andReturn().getResponse().getCookie("refresh_token");
    }

    private ResultActions login(String email, String password) throws Exception {
        return send("/login", """
                {"email": "%s", "password": "%s"}""".formatted(email, password));
    }

    private ResultActions refresh(Cookie token) throws Exception {
        return mvc.perform(post("/api/v1/auth/refresh").cookie(token));
    }

    private ResultActions send(String path, String json) throws Exception {
        return mvc.perform(post("/api/v1/auth" + path).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
