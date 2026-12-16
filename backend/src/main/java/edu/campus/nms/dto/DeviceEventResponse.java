package edu.campus.nms.dto;

import edu.campus.nms.domain.DataSourceType;
import java.time.Instant;

public record DeviceEventResponse(
        Long id,
        Long deviceId,
        String deviceName,
        String eventType,
        String protocol,
        String severity,
        String message,
        DataSourceType dataSource,
        Instant occurredAt
) {
}
