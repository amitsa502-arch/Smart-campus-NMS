package edu.campus.nms.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssignAlarmRequest(
        @NotBlank(message = "Assignee username is required")
        @Size(max = 64)
        String assignee
) {
}
