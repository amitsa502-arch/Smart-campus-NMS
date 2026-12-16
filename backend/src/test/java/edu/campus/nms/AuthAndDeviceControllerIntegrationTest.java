package edu.campus.nms;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
class AuthAndDeviceControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void unauthenticatedDeviceAccessReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/devices"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void loginCreateMaskCredentialsAndEnforceRbac() throws Exception {
        String adminToken = loginAndGetToken("admin", "Admin@123");
        String operatorToken = loginAndGetToken("operator", "Operator@123");

        String createPayload = """
                {
                  "deviceCode": "SW-HOSTEL-01",
                  "deviceName": "Hostel Block A Switch",
                  "ipAddress": "10.10.50.10",
                  "deviceType": "SWITCH",
                  "vendor": "Cisco",
                  "model": "Catalyst 9300",
                  "location": "Hostel A IDF-1",
                  "managementProtocol": "SNMP",
                  "simulationMode": true,
                  "snmpPort": 161,
                  "snmpVersion": "v2c",
                  "snmpCommunity": "super-secret-community",
                  "cpuThreshold": 80.0,
                  "memoryThreshold": 85.0,
                  "bandwidthThreshold": 75.0
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/v1/devices")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.deviceCode").value("SW-HOSTEL-01"))
                .andExpect(jsonPath("$.snmpCommunityMasked").value("********"))
                .andExpect(content().string(not(containsString("super-secret-community"))))
                .andReturn();

        long createdId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asLong();

        // Operator cannot delete devices (ADMIN only)
        mockMvc.perform(delete("/api/v1/devices/" + createdId)
                        .header("Authorization", "Bearer " + operatorToken))
                .andExpect(status().isForbidden());

        // Duplicate IP returns 409 Conflict
        mockMvc.perform(post("/api/v1/devices")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createPayload.replace("SW-HOSTEL-01", "SW-HOSTEL-02")))
                .andExpect(status().isConflict());

        // Admin can delete device
        mockMvc.perform(delete("/api/v1/devices/" + createdId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // Audit logs recorded actions
        mockMvc.perform(get("/api/v1/audit-logs")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void invalidDevicePayloadReturns400ValidationError() throws Exception {
        String adminToken = loginAndGetToken("admin", "Admin@123");
        String badPayload = """
                {
                  "deviceCode": "",
                  "deviceName": "Invalid Device",
                  "ipAddress": "999.999.999.999",
                  "deviceType": "SWITCH",
                  "vendor": "Cisco",
                  "location": "Lab",
                  "managementProtocol": "SNMP"
                }
                """;

        mockMvc.perform(post("/api/v1/devices")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.details").isArray());
    }

    private String loginAndGetToken(String username, String password) throws Exception {
        String body = objectMapper.writeValueAsString(new LoginDto(username, password));
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asText();
    }

    private record LoginDto(String username, String password) {}
}
