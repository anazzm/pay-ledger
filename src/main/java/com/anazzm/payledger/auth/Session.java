package com.anazzm.payledger.auth;

/** What a successful sign-in produces. The refresh token leaves only as an HttpOnly cookie. */
public record Session(AuthResponse response, String refreshToken) {
}
