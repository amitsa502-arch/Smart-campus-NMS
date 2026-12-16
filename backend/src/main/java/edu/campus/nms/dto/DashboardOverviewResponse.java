package edu.campus.nms.dto;

import java.util.List;

public record DashboardOverviewResponse(
        long totalDevices,
        long onlineDevices,
        long offlineDevices,
        long degradedDevices,
        long activeAlarms,
        long criticalAlarms,
        double averageCpuUsage,
        double averageMemoryUsage,
        double averageBandwidthUsage,
        double deviceAvailabilityPct,
        List<DeviceEventResponse> recentEvents
) {
}
