package edu.campus.nms.protocol.opennms;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;

public record OpenNmsSyncResult(
        boolean enabled,
        boolean reachable,
        String baseUrl,
        int nodeCount,
        JsonNode nodesPreview,
        String message,
        Instant checkedAt
) {
}
