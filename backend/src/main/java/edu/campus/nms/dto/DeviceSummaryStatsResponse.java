package edu.campus.nms.dto;

import java.util.Map;

public record DeviceSummaryStatsResponse(
        long totalDevices,
        long onlineDevices,
        long offlineDevices,
        long degradedDevices,
        long unknownDevices,
        double averageCpuUsage,
        double averageMemoryUsage,
        double averageBandwidthUsage,
        Map<String, Long> byType,
        Map<String, Long> byProtocol
) {
}
