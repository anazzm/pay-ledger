package com.anazzm.payledger.security;

import com.anazzm.payledger.user.Role;
import org.springframework.security.oauth2.jwt.Jwt;

/** Reads the caller's identity from the verified token, never from the request body. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static long id(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }

    public static boolean isStaff(Jwt jwt) {
        return Role.valueOf(jwt.getClaimAsString(TokenService.ROLE_CLAIM)) != Role.USER;
    }
}
