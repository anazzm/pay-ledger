package com.anazzm.payledger.auth;

import com.anazzm.payledger.user.UserResponse;

public record AuthResponse(String accessToken, String tokenType, long expiresInSeconds, UserResponse user) {
}
