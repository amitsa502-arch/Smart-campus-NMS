package edu.campus.nms.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.repository.NetworkAlarmRepository;
import edu.campus.nms.repository.NetworkDeviceRepository;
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
class AlarmLifecycleIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private NetworkDeviceRepository deviceRepository;

    @Autowired
    private NetworkAlarmRepository alarmRepository;

    @Test
    void enforcesDeduplicationInvalidTransitionGuardAndCompleteLifecycle() throws Exception {
        String adminToken = login("admin", "Admin@123");
        String operatorToken = login("operator", "Operator@123");
        NetworkDevice device = deviceRepository.findAll().get(0);

        String createBody = """
                {
                  "deviceId": %d,
                  "conditionKey": "LINK_FLAP_GE0_1",
                  "title": "Interface Link Flap",
                  "description": "GigabitEthernet0/1 flapping rapidly",
                  "severity": "MAJOR",
                  "metricName": "ifOperStatus",
                  "observedValue": 2.0,
                  "thresholdValue": 1.0
                }
                """.formatted(device.getId());

        // 1. Create alarm
        MvcResult firstRes = mockMvc.perform(post("/api/v1/alarms")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lifecycleStatus").value("ACTIVE"))
                .andExpect(jsonPath("$.severity").value("MAJOR"))
                .andReturn();

        long alarmId = objectMapper.readTree(firstRes.getResponse().getContentAsString()).get("id").asLong();
        String alarmCode = objectMapper.readTree(firstRes.getResponse().getContentAsString()).get("alarmCode").asText();

        // 2. Duplicate ongoing condition updates existing alarm rather than creating a second row
        String escalateBody = createBody.replace("\"MAJOR\"", "\"CRITICAL\"");
        MvcResult dupRes = mockMvc.perform(post("/api/v1/alarms")
                        .header("Authorization", "Bearer " + operatorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(escalateBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(alarmId))
                .andExpect(jsonPath("$.alarmCode").value(alarmCode))
                .andExpect(jsonPath("$.severity").value("CRITICAL"))
                .andReturn();
        assertThat(objectMapper.readTree(dupRes.getResponse().getContentAsString()).get("id").asLong())
                .isEqualTo(alarmId);

        // 3. Cannot close an ACTIVE alarm before resolving it -> 409 Conflict
        mockMvc.perform(post("/api/v1/alarms/" + alarmId + "/close")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());

        // 4. Acknowledge -> Assign -> Resolve -> Close
        mockMvc.perform(post("/api/v1/alarms/" + alarmId + "/acknowledge")
                        .header("Authorization", "Bearer " + operatorToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lifecycleStatus").value("ACKNOWLEDGED"))
                .andExpect(jsonPath("$.acknowledgedBy").value("operator"));

        mockMvc.perform(post("/api/v1/alarms/" + alarmId + "/assign")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignee\":\"operator\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lifecycleStatus").value("ASSIGNED"))
                .andExpect(jsonPath("$.assignedTo").value("operator"));

        mockMvc.perform(post("/api/v1/alarms/" + alarmId + "/resolve")
                        .header("Authorization", "Bearer " + operatorToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolutionDetails\":\"Replaced SFP transceiver on Gi0/1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lifecycleStatus").value("RESOLVED"))
                .andExpect(jsonPath("$.resolvedBy").value("operator"));

        mockMvc.perform(post("/api/v1/alarms/" + alarmId + "/close")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lifecycleStatus").value("CLOSED"))
                .andExpect(jsonPath("$.closedAt").isNotEmpty());

        // 5. Filtering by severity, status, and device
        mockMvc.perform(get("/api/v1/alarms")
                        .param("severity", "CRITICAL")
                        .param("status", "CLOSED")
                        .param("deviceId", String.valueOf(device.getId()))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].alarmCode").value(alarmCode));

        alarmRepository.deleteById(alarmId);
    }

    private String login(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }
}
