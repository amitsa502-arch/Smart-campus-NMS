package edu.campus.nms.protocol.snmp;

import edu.campus.nms.domain.DataSourceType;
import java.time.Instant;
import java.util.List;

public record SnmpPollResult(
        Long deviceId,
        String deviceName,
        String ipAddress,
        boolean reachable,
        DataSourceType dataSource,
        String snmpVersion,
        String sysDescr,
        String sysName,
        long uptimeSeconds,
        double cpuUsage,
        double memoryUsage,
        double inboundBps,
        double outboundBps,
        double bandwidthUtilization,
        double latencyMs,
        int activeInterfaces,
        int totalInterfaces,
        List<SnmpInterfaceStats> interfaces,
        String errorMessage,
        Instant polledAt
) {
}
