package edu.campus.nms.dto;

import jakarta.validation.constraints.NotBlank;

public record ResolveAlarmRequest(
        @NotBlank(message = "Resolution details are required")
        String resolutionDetails
) {
}
