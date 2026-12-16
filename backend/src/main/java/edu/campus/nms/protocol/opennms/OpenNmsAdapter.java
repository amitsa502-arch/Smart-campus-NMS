package edu.campus.nms.protocol.opennms;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Optional OpenNMS REST v2 integration client.
 * Reports disabled or unreachable states honestly without fabricating nodes.
 */
@Component
public class OpenNmsAdapter {

    private final boolean enabled;
    private final String baseUrl;
    private final String username;
    private final String password;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build();

    public OpenNmsAdapter(
            @Value("${nms.opennms.enabled:false}") boolean enabled,
            @Value("${nms.opennms.base-url:http://localhost:8980/opennms}") String baseUrl,
            @Value("${nms.opennms.username:admin}") String username,
            @Value("${nms.opennms.password:admin}") String password,
            ObjectMapper objectMapper
    ) {
        this.enabled = enabled;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.username = username;
        this.password = password;
        this.objectMapper = objectMapper;
    }

    public OpenNmsSyncResult fetchNodesStatus() {
        if (!enabled) {
            return new OpenNmsSyncResult(
                    false,
                    false,
                    baseUrl,
                    0,
                    null,
                    "OpenNMS integration is disabled (set OPENNMS_ENABLED=true to connect to an OpenNMS Horizon/Meridian instance).",
                    Instant.now()
            );
        }

        try {
            String creds = Base64.getEncoder().encodeToString(
                    (username + ":" + password).getBytes(StandardCharsets.UTF_8)
            );
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/v2/nodes?limit=25"))
                    .timeout(Duration.ofSeconds(5))
                    .header("Accept", "application/json")
                    .header("Authorization", "Basic " + creds)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                JsonNode json = objectMapper.readTree(response.body());
                int count = json.has("node") && json.get("node").isArray() ? json.get("node").size() : 0;
                return new OpenNmsSyncResult(
                        true,
                        true,
                        baseUrl,
                        count,
                        json,
                        "Connected to OpenNMS REST v2 API.",
                        Instant.now()
                );
            }
            return new OpenNmsSyncResult(
                    true,
                    false,
                    baseUrl,
                    0,
                    null,
                    "OpenNMS returned HTTP " + response.statusCode(),
                    Instant.now()
            );
        } catch (Exception ex) {
            return new OpenNmsSyncResult(
                    true,
                    false,
                    baseUrl,
                    0,
                    null,
                    "Unable to reach OpenNMS: " + ex.getMessage(),
                    Instant.now()
            );
        }
    }
}
