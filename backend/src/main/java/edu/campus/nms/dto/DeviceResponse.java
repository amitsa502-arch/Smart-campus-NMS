package edu.campus.nms.dto;

import edu.campus.nms.domain.DeviceStatus;
import edu.campus.nms.domain.DeviceType;
import edu.campus.nms.domain.ManagementProtocol;
import java.time.Instant;

/**
 * Public API projection of a network device. Raw credentials are never returned;
 * only masked indicators are exposed.
 */
public record DeviceResponse(
        Long id,
        String deviceCode,
        String deviceName,
        String ipAddress,
        DeviceType deviceType,
        String vendor,
        String model,
        String location,
        ManagementProtocol managementProtocol,
        DeviceStatus status,
        boolean simulationMode,
        int snmpPort,
        String snmpVersion,
        String snmpCommunityMasked,
        String snmpV3Username,
        boolean snmpV3CredentialsConfigured,
        int netconfPort,
        String netconfUsername,
        String netconfPasswordMasked,
        int restconfPort,
        String restconfBaseUrl,
        String restconfUsername,
        String restconfPasswordMasked,
        double cpuUsage,
        double memoryUsage,
        double bandwidthUsage,
        long uptimeSeconds,
        double cpuThreshold,
        double memoryThreshold,
        double bandwidthThreshold,
        Instant lastPolledAt,
        Instant createdAt,
        Instant updatedAt
) {
}
