package edu.campus.nms.protocol.restconf;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.campus.nms.domain.DataSourceType;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.security.CredentialEncryptionService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Live RFC 8040 RESTCONF HTTP/HTTPS client supporting application/yang-data+json,
 * HTTP Basic authentication, operational/config datastore queries, and authorized PATCH/PUT edits.
 */
@Component
public class RestconfAdapter {

    private static final String YANG_JSON = "application/yang-data+json";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final CredentialEncryptionService encryptionService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public RestconfAdapter(
            CredentialEncryptionService encryptionService,
            ObjectMapper objectMapper,
            @Value("${nms.restconf.trust-all-certs:true}") boolean trustAllCerts
    ) {
        this.encryptionService = encryptionService;
        this.objectMapper = objectMapper;
        this.httpClient = buildClient(trustAllCerts);
    }

    public RestconfOperationResult executeLive(
            NetworkDevice device,
            String method,
            String resourcePath,
            String jsonBody
    ) {
        long startNanos = System.nanoTime();
        String normalizedMethod = (method != null && !method.isBlank()) ? method.trim().toUpperCase() : "GET";
        String targetUrl = buildTargetUrl(device, resourcePath);

        try {
            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(targetUrl))
                    .timeout(TIMEOUT)
                    .header("Accept", YANG_JSON);

            String username = device.getRestconfUsername();
            String password = encryptionService.decrypt(device.getEncryptedRestconfPassword());
            if (username != null && !username.isBlank()) {
                String rawCreds = username + ":" + (password != null ? password : "");
                String encoded = Base64.getEncoder().encodeToString(rawCreds.getBytes(StandardCharsets.UTF_8));
                reqBuilder.header("Authorization", "Basic " + encoded);
            }

            switch (normalizedMethod) {
                case "PATCH" -> reqBuilder
                        .header("Content-Type", YANG_JSON)
                        .method("PATCH", HttpRequest.BodyPublishers.ofString(jsonBody != null ? jsonBody : "{}"));
                case "PUT" -> reqBuilder
                        .header("Content-Type", YANG_JSON)
                        .PUT(HttpRequest.BodyPublishers.ofString(jsonBody != null ? jsonBody : "{}"));
                case "POST" -> reqBuilder
                        .header("Content-Type", YANG_JSON)
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody != null ? jsonBody : "{}"));
                case "DELETE" -> reqBuilder.DELETE();
                default -> reqBuilder.GET();
            }

            HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());
            double latencyMs = roundTwo((System.nanoTime() - startNanos) / 1_000_000.0);
            int statusCode = response.statusCode();
            boolean ok = statusCode >= 200 && statusCode < 300;
            JsonNode parsed = parseJsonSafely(response.body());

            return new RestconfOperationResult(
                    device.getId(),
                    device.getDeviceName(),
                    targetUrl,
                    normalizedMethod,
                    statusCode,
                    ok,
                    DataSourceType.LIVE,
                    parsed,
                    latencyMs,
                    ok ? null : "RESTCONF HTTP " + statusCode + (response.body() != null && !response.body().isBlank() ? ": " + response.body() : ""),
                    Instant.now()
            );
        } catch (Exception ex) {
            double latencyMs = roundTwo((System.nanoTime() - startNanos) / 1_000_000.0);
            return new RestconfOperationResult(
                    device.getId(),
                    device.getDeviceName(),
                    targetUrl,
                    normalizedMethod,
                    0,
                    false,
                    DataSourceType.LIVE,
                    null,
                    latencyMs,
                    "RESTCONF request failed: " + ex.getMessage(),
                    Instant.now()
            );
        }
    }

    private String buildTargetUrl(NetworkDevice device, String resourcePath) {
        String base = (device.getRestconfBaseUrl() != null && !device.getRestconfBaseUrl().isBlank())
                ? device.getRestconfBaseUrl().trim()
                : "https://" + device.getIpAddress() + ":" + device.getRestconfPort() + "/restconf";

        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }

        String path = (resourcePath != null && !resourcePath.isBlank())
                ? resourcePath.trim()
                : "/data/ietf-interfaces:interfaces";
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        if (base.endsWith("/restconf") && path.startsWith("/restconf/")) {
            path = path.substring("/restconf".length());
        }
        return base + path;
    }

    private JsonNode parseJsonSafely(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(body);
        } catch (Exception ex) {
            return objectMapper.createObjectNode().put("rawBody", body);
        }
    }

    private HttpClient buildClient(boolean trustAllCerts) {
        HttpClient.Builder builder = HttpClient.newBuilder().connectTimeout(TIMEOUT);
        if (!trustAllCerts) {
            return builder.build();
        }
        try {
            TrustManager[] trustAll = new TrustManager[]{
                    new X509TrustManager() {
                        @Override
                        public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
                        @Override
                        public void checkClientTrusted(X509Certificate[] certs, String authType) {}
                        @Override
                        public void checkServerTrusted(X509Certificate[] certs, String authType) {}
                    }
            };
            SSLContext sslContext = SSLContext.getInstance("TLS");
            sslContext.init(null, trustAll, new SecureRandom());
            return builder.sslContext(sslContext).build();
        } catch (Exception ex) {
            return builder.build();
        }
    }

    private double roundTwo(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
