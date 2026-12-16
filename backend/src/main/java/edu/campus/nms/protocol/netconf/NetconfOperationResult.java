package edu.campus.nms.protocol.netconf;

import edu.campus.nms.domain.DataSourceType;
import java.time.Instant;
import java.util.List;

public record NetconfOperationResult(
        Long deviceId,
        String deviceName,
        String ipAddress,
        int port,
        boolean connected,
        DataSourceType dataSource,
        String operation,
        List<String> capabilities,
        String xmlPayload,
        double latencyMs,
        String errorMessage,
        Instant executedAt
) {
}
