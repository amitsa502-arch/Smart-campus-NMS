package edu.campus.nms.protocol.restconf;

import com.fasterxml.jackson.databind.JsonNode;
import edu.campus.nms.domain.DataSourceType;
import java.time.Instant;

public record RestconfOperationResult(
        Long deviceId,
        String deviceName,
        String targetUrl,
        String method,
        int httpStatus,
        boolean connected,
        DataSourceType dataSource,
        JsonNode yangData,
        double latencyMs,
        String errorMessage,
        Instant executedAt
) {
}
