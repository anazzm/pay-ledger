package com.anazzm.payledger.user;

public record UserResponse(Long id, String email, String fullName, Role role) {

    public static UserResponse of(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole());
    }
}
