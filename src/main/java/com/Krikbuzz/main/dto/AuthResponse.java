package com.Krikbuzz.main.dto;

public record AuthResponse(
        String token,
        UserInfo user
) {
    public record UserInfo(
            Long id,
            String name,
            String email,
            String role
    ) {}
}