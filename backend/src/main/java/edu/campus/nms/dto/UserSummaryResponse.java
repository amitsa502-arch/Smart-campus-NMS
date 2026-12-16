package edu.campus.nms.dto;

import edu.campus.nms.domain.UserRole;
import java.time.Instant;

public record UserSummaryResponse(
        Long id,
        String username,
        String email,
        String fullName,
        UserRole role,
        boolean enabled,
        Instant lastLoginAt
) {
}
