package edu.campus.nms.protocol.restconf;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import edu.campus.nms.domain.DeviceType;
import edu.campus.nms.domain.ManagementProtocol;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.repository.NetworkDeviceRepository;
import edu.campus.nms.security.CredentialEncryptionService;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = "nms.polling.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class RestconfAndOpenNmsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private NetworkDeviceRepository deviceRepository;

    @Autowired
    private CredentialEncryptionService encryptionService;

    @Test
    void executesLiveRfc8040RestconfQueriesEditsErrorHandlingAndOpenNmsStatus() throws Exception {
        String adminToken = loginAndGetToken("admin", "Admin@123");
        String operatorToken = loginAndGetToken("operator", "Operator@123");

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/restconf/data/ietf-interfaces:interfaces", exchange -> {
            String auth = exchange.getRequestHeaders().getFirst("Authorization");
            if (auth == null || !auth.startsWith("Basic ")) {
                exchange.sendResponseHeaders(401, -1);
                return;
            }
            if ("PATCH".equalsIgnoreCase(exchange.getRequestMethod())) {
                byte[] resp = "{\"status\":\"patched\"}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/yang-data+json");
                exchange.sendResponseHeaders(200, resp.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(resp);
                }
                return;
            }
            byte[] body = """
                    {"ietf-interfaces:interfaces":{"interface":[{"name":"GigabitEthernet0/1","enabled":true}]}}
                    """.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/yang-data+json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        server.createContext("/restconf/data/missing-resource", exchange -> {
            byte[] err = "{\"errors\":{\"error\":[{\"error-tag\":\"invalid-value\"}]}}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(404, err.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(err);
            }
        });
        server.start();

        int port = server.getAddress().getPort();

        NetworkDevice liveDevice = new NetworkDevice();
        liveDevice.setDeviceCode("AP-RESTCONF-LIVE");
        liveDevice.setDeviceName("Live RESTCONF Lab AP");
        liveDevice.setIpAddress("127.0.0.1");
        liveDevice.setDeviceType(DeviceType.ACCESS_POINT);
        liveDevice.setVendor("Cisco");
        liveDevice.setLocation("Local Lab");
        liveDevice.setManagementProtocol(ManagementProtocol.RESTCONF);
        liveDevice.setSimulationMode(false);
        liveDevice.setRestconfPort(port);
        liveDevice.setRestconfBaseUrl("http://127.0.0.1:" + port + "/restconf");
        liveDevice.setRestconfUsername("restconf-admin");
        liveDevice.setEncryptedRestconfPassword(encryptionService.encrypt("restconf-pass"));
        liveDevice = deviceRepository.save(liveDevice);

        try {
            // 1. Live RFC 8040 GET query
            mockMvc.perform(post("/api/v1/protocols/restconf/" + liveDevice.getId() + "/query")
                            .header("Authorization", "Bearer " + operatorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"path\":\"/restconf/data/ietf-interfaces:interfaces\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.connected").value(true))
                    .andExpect(jsonPath("$.httpStatus").value(200))
                    .andExpect(jsonPath("$.dataSource").value("LIVE"))
                    .andExpect(jsonPath("$.yangData['ietf-interfaces:interfaces'].interface[0].name").value("GigabitEthernet0/1"));

            // 2. Operator cannot modify RESTCONF configuration (ADMIN only -> 403)
            mockMvc.perform(post("/api/v1/protocols/restconf/" + liveDevice.getId() + "/config")
                            .header("Authorization", "Bearer " + operatorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"path\":\"/restconf/data/ietf-interfaces:interfaces\",\"method\":\"PATCH\",\"payload\":\"{}\"}"))
                    .andExpect(status().isForbidden());

            // 3. Admin can execute PATCH configuration update
            mockMvc.perform(post("/api/v1/protocols/restconf/" + liveDevice.getId() + "/config")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"path\":\"/restconf/data/ietf-interfaces:interfaces\",\"method\":\"PATCH\",\"payload\":\"{\\\"enabled\\\":true}\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.connected").value(true))
                    .andExpect(jsonPath("$.httpStatus").value(200))
                    .andExpect(jsonPath("$.yangData.status").value("patched"));

            // 4. HTTP 404 from RESTCONF server is reported honestly
            mockMvc.perform(post("/api/v1/protocols/restconf/" + liveDevice.getId() + "/query")
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"path\":\"/restconf/data/missing-resource\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.connected").value(false))
                    .andExpect(jsonPath("$.httpStatus").value(404));
        } finally {
            server.stop(0);
        }

        // 5. OpenNMS status reports disabled honestly when OPENNMS_ENABLED=false
        mockMvc.perform(get("/api/v1/protocols/opennms/status")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.reachable").value(false));

        mockMvc.perform(delete("/api/v1/devices/" + liveDevice.getId())
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
