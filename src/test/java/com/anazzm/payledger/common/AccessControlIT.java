package com.anazzm.payledger.common;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.anazzm.payledger.support.IntegrationTest;
import com.anazzm.payledger.user.Role;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/** Who may call what, and the one error shape every failure uses. */
class AccessControlIT extends IntegrationTest {

    @Autowired
    private JwtEncoder encoder;

    /** 400 and 404 mean the caller got past the security check and the empty request was then rejected. */
    @ParameterizedTest(name = "{0} {1}: user {2}, support {3}, admin {4}")
    @CsvSource({
            "GET,   /api/v1/admin/users,                       403, 200, 200",
            "GET,   /api/v1/admin/transfers,                   403, 200, 200",
            "GET,   /api/v1/admin/audit-log,                   403, 200, 200",
            "GET,   /api/v1/admin/ledger/integrity,            403, 200, 200",
            "POST,  /api/v1/admin/deposits,                    403, 403, 400",
            "POST,  /api/v1/admin/transfers/any/reversal,      403, 403, 400",
            "PATCH, /api/v1/admin/wallets/PL0000000000/status, 403, 403, 400",
            "PATCH, /api/v1/admin/users/1/role,                403, 403, 400",
    })
    void adminEndpointsFollowTheRoleMatrix(String method, String path, int user, int support, int admin)
            throws Exception {
        check(customer(), method, path, user);
        check(staff(Role.SUPPORT), method, path, support);
        check(staff(Role.ADMIN), method, path, admin);
        mvc.perform(request(HttpMethod.valueOf(method), path)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    private void check(Account account, String method, String path, int expected) throws Exception {
        var result = mvc.perform(request(HttpMethod.valueOf(method), path)
                .header("Authorization", "Bearer " + account.token())
                .header("Idempotency-Key", key())
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().is(expected));
        if (expected == 403) {
            result.andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
    }

    @Test
    void forgedExpiredAndForeignTokensAreRejected() throws Exception {
        long id = customer().id();
        JwtEncoder attacker = new NimbusJwtEncoder(new ImmutableSecret<>("z".repeat(48).getBytes()));
        Instant now = Instant.now();
        String[] tokens = {
                "garbage",
                token(attacker, id, "pay-ledger", now.plusSeconds(60)),
                token(encoder, id, "pay-ledger", now.minusSeconds(120)),
                token(encoder, id, "someone-else", now.plusSeconds(60)),
        };
        for (String token : tokens) {
            mvc.perform(get("/api/v1/wallets/me").header("Authorization", "Bearer " + token))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string("WWW-Authenticate", "Bearer"));
        }
        mvc.perform(get("/api/v1/wallets/me")
                        .header("Authorization", "Bearer " + token(encoder, id, "pay-ledger", now.plusSeconds(60))))
                .andExpect(status().isOk());
    }

    private static String token(JwtEncoder encoder, long userId, String issuer, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(issuer).subject(Long.toString(userId))
                .issuedAt(expiresAt.minusSeconds(900)).expiresAt(expiresAt).claim("role", "USER").build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    void frameworkErrorsUseTheSameShape() throws Exception {
        Account asha = customer();
        mvc.perform(getAs(asha, "/api/v1/nothing-here")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(postAs(asha, "/api/v1/wallets/me", "{}")).andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        mvc.perform(postAs(asha, "/api/v1/transfers", "{broken").header("Idempotency-Key", key()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void everyResponseCarriesARequestIdAndUnsafeOnesAreReplaced() throws Exception {
        mvc.perform(get("/api/v1/wallets/me").header("X-Request-Id", "trace-12345"))
                .andExpect(header().string("X-Request-Id", "trace-12345"))
                .andExpect(jsonPath("$.requestId").value("trace-12345"));
        mvc.perform(get("/api/v1/wallets/me").header("X-Request-Id", "bad id\tERROR fake"))
                .andExpect(header().string("X-Request-Id", org.hamcrest.Matchers.matchesPattern("[0-9a-f-]{36}")));
    }

    @Test
    void healthAndDocsArePublicButOtherActuatorEndpointsAreNot() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("PayLedger API"));
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health"))
                .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")));
    }
}
