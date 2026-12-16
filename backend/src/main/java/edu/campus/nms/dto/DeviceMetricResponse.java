package edu.campus.nms.dto;

import edu.campus.nms.domain.DataSourceType;
import java.time.Instant;

public record DeviceMetricResponse(
        Long id,
        Long deviceId,
        String protocolUsed,
        DataSourceType dataSource,
        boolean reachable,
        double cpuUsage,
        double memoryUsage,
        double inboundBps,
        double outboundBps,
        double bandwidthUtilization,
        double latencyMs,
        double packetLossPct,
        int activeInterfaces,
        int totalInterfaces,
        Instant recordedAt
) {
}
