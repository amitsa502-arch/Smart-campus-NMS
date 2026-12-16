package edu.campus.nms.dto;

public record LoginResponse(
        String token,
        String tokenType,
        long expiresInMs,
        UserSummaryResponse user
) {
}
