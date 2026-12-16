package edu.campus.nms.dto;

import edu.campus.nms.domain.AlarmSeverity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateAlarmRequest(
        @NotNull(message = "Device ID is required")
        Long deviceId,

        @NotBlank(message = "Condition key is required")
        @Size(max = 120)
        String conditionKey,

        @NotBlank(message = "Title is required")
        @Size(max = 180)
        String title,

        @NotBlank(message = "Description is required")
        String description,

        @NotNull(message = "Severity is required")
        AlarmSeverity severity,

        String metricName,
        Double observedValue,
        Double thresholdValue
) {
}
