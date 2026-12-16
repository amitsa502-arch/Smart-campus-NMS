package edu.campus.nms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.campus.nms.domain.AlarmLifecycleStatus;
import edu.campus.nms.domain.AlarmSeverity;
import edu.campus.nms.domain.DataSourceType;
import edu.campus.nms.domain.DeviceEvent;
import edu.campus.nms.domain.DeviceMetric;
import edu.campus.nms.domain.NetworkAlarm;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.repository.DeviceEventRepository;
import edu.campus.nms.repository.DeviceMetricRepository;
import edu.campus.nms.repository.NetworkAlarmRepository;
import edu.campus.nms.repository.NetworkDeviceRepository;
import edu.campus.nms.service.TelemetryQueryService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = "nms.polling.enabled=false")
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class SchemaAndRepositoryIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private NetworkDeviceRepository deviceRepository;

    @Autowired
    private DeviceMetricRepository metricRepository;

    @Autowired
    private NetworkAlarmRepository alarmRepository;

    @Autowired
    private DeviceEventRepository eventRepository;

    @Test
    void persistsMetricsAlarmsEventsAndExposesDashboardEndpoints() throws Exception {
        List<NetworkDevice> devices = deviceRepository.findAll();
        assertThat(devices).isNotEmpty();
        NetworkDevice device = devices.get(0);

        DeviceMetric metric = new DeviceMetric();
        metric.setDevice(device);
        metric.setProtocolUsed("SNMP");
        metric.setDataSource(DataSourceType.SIMULATED);
        metric.setReachable(true);
        metric.setCpuUsage(42.5);
        metric.setMemoryUsage(58.0);
        metric.setInboundBps(12_500_000.0);
        metric.setOutboundBps(9_800_000.0);
        metric.setBandwidthUtilization(34.2);
        metric.setLatencyMs(2.4);
        metric.setActiveInterfaces(24);
        metric.setTotalInterfaces(28);
        metricRepository.save(metric);

        NetworkAlarm alarm = new NetworkAlarm();
        alarm.setAlarmCode("ALM-TEST-001");
        alarm.setDevice(device);
        alarm.setConditionKey("HIGH_CPU");
        alarm.setTitle("High CPU Utilization");
        alarm.setDescription("CPU exceeded 85% threshold");
        alarm.setSeverity(AlarmSeverity.CRITICAL);
        alarm.setLifecycleStatus(AlarmLifecycleStatus.ACTIVE);
        alarm.setMetricName("cpu_usage");
        alarm.setObservedValue(91.0);
        alarm.setThresholdValue(85.0);
        alarmRepository.save(alarm);

        Optional<NetworkAlarm> dedupMatch = alarmRepository
                .findFirstByDeviceIdAndConditionKeyAndLifecycleStatusIn(
                        device.getId(),
                        "HIGH_CPU",
                        TelemetryQueryService.OPEN_ALARM_STATUSES
                );
        assertThat(dedupMatch).isPresent();
        assertThat(dedupMatch.get().getAlarmCode()).isEqualTo("ALM-TEST-001");

        DeviceEvent event = new DeviceEvent();
        event.setDevice(device);
        event.setEventType("THRESHOLD_BREACH");
        event.setProtocol("SNMP");
        event.setSeverity("CRITICAL");
        event.setDataSource(DataSourceType.SIMULATED);
        event.setMessage("Test threshold event recorded");
        eventRepository.save(event);

        String token = loginAsAdmin();

        mockMvc.perform(get("/api/v1/dashboard/overview")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDevices").isNumber())
                .andExpect(jsonPath("$.activeAlarms").value(1))
                .andExpect(jsonPath("$.criticalAlarms").value(1))
                .andExpect(jsonPath("$.recentEvents").isArray());

        mockMvc.perform(get("/api/v1/devices/" + device.getId() + "/metrics")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].protocolUsed").value("SNMP"))
                .andExpect(jsonPath("$[0].dataSource").value("SIMULATED"));

        mockMvc.perform(get("/api/v1/events")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());

        assertThat(metricRepository.findByDeviceIdOrderByRecordedAtDesc(device.getId(), PageRequest.of(0, 5)))
                .isNotEmpty();

        // Clean up test records so other tests remain independent
        alarmRepository.delete(alarm);
        metricRepository.delete(metric);
        eventRepository.delete(event);
    }

    private String loginAsAdmin() throws Exception {
        String body = """
                {"username":"admin","password":"Admin@123"}
                """;
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
