package edu.campus.nms.dto;

import edu.campus.nms.domain.AlarmLifecycleStatus;
import edu.campus.nms.domain.AlarmSeverity;
import java.time.Instant;

public record AlarmResponse(
        Long id,
        String alarmCode,
        Long deviceId,
        String deviceName,
        String deviceIp,
        String conditionKey,
        String title,
        String description,
        AlarmSeverity severity,
        AlarmLifecycleStatus lifecycleStatus,
        String metricName,
        Double observedValue,
        Double thresholdValue,
        String acknowledgedBy,
        Instant acknowledgedAt,
        String assignedTo,
        String resolvedBy,
        String resolutionDetails,
        Instant resolvedAt,
        Instant closedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
