package edu.campus.nms.protocol.snmp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.campus.nms.domain.AlarmLifecycleStatus;
import edu.campus.nms.domain.DeviceStatus;
import edu.campus.nms.domain.DeviceType;
import edu.campus.nms.domain.ManagementProtocol;
import edu.campus.nms.domain.NetworkAlarm;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.repository.NetworkAlarmRepository;
import edu.campus.nms.repository.NetworkDeviceRepository;
import edu.campus.nms.security.CredentialEncryptionService;
import edu.campus.nms.service.TelemetryQueryService;
import java.io.IOException;
import java.net.DatagramSocket;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.snmp4j.CommandResponder;
import org.snmp4j.CommandResponderEvent;
import org.snmp4j.MessageDispatcherImpl;
import org.snmp4j.PDU;
import org.snmp4j.Snmp;
import org.snmp4j.mp.MPv2c;
import org.snmp4j.smi.Integer32;
import org.snmp4j.smi.OID;
import org.snmp4j.smi.OctetString;
import org.snmp4j.smi.TimeTicks;
import org.snmp4j.smi.UdpAddress;
import org.snmp4j.smi.VariableBinding;
import org.snmp4j.transport.DefaultUdpTransportMapping;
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
class SnmpMonitoringIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private NetworkDeviceRepository deviceRepository;

    @Autowired
    private NetworkAlarmRepository alarmRepository;

    @Autowired
    private CredentialEncryptionService encryptionService;

    @Test
    void pollsLiveInProcessSnmp4jAgentAndHandlesUnreachableAndSimulatedModes() throws Exception {
        String token = loginAsAdmin();

        // 1. Start a real in-process SNMP4J v2c CommandResponder on an ephemeral localhost UDP port
        DefaultUdpTransportMapping agentTransport = new DefaultUdpTransportMapping(new UdpAddress("127.0.0.1/0"));
        MessageDispatcherImpl dispatcher = new MessageDispatcherImpl();
        dispatcher.addMessageProcessingModel(new MPv2c());
        Snmp agentSnmp = new Snmp(dispatcher, agentTransport);
        agentSnmp.addCommandResponder(new TestSnmpAgentResponder(agentSnmp));
        agentTransport.listen();

        int agentPort = agentTransport.getListenAddress().getPort();

        NetworkDevice liveDevice = new NetworkDevice();
        liveDevice.setDeviceCode("RTR-SNMP-LIVE");
        liveDevice.setDeviceName("Live SNMP Test Router");
        liveDevice.setIpAddress("127.0.0.1");
        liveDevice.setDeviceType(DeviceType.ROUTER);
        liveDevice.setVendor("Cisco");
        liveDevice.setLocation("Local Lab");
        liveDevice.setManagementProtocol(ManagementProtocol.SNMP);
        liveDevice.setSimulationMode(false);
        liveDevice.setSnmpPort(agentPort);
        liveDevice.setSnmpVersion("v2c");
        liveDevice.setEncryptedSnmpCommunity(encryptionService.encrypt("campus-test"));
        liveDevice = deviceRepository.save(liveDevice);

        try {
            // Live SNMP4J UDP poll should succeed and return real agent OIDs
            mockMvc.perform(post("/api/v1/protocols/snmp/" + liveDevice.getId() + "/poll")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.reachable").value(true))
                    .andExpect(jsonPath("$.dataSource").value("LIVE"))
                    .andExpect(jsonPath("$.sysDescr").value("Cisco IOS XE Lab Agent"))
                    .andExpect(jsonPath("$.sysName").value("campus-live-rtr.edu"))
                    .andExpect(jsonPath("$.uptimeSeconds").value(3600));

            NetworkDevice refreshed = deviceRepository.findById(liveDevice.getId()).orElseThrow();
            assertThat(refreshed.getStatus()).isEqualTo(DeviceStatus.ONLINE);
        } finally {
            agentSnmp.close();
            agentTransport.close();
        }

        // 2. Now agent is closed -> polling same live device must report OFFLINE + raise DEVICE_UNREACHABLE alarm
        mockMvc.perform(post("/api/v1/protocols/snmp/" + liveDevice.getId() + "/poll")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reachable").value(false))
                .andExpect(jsonPath("$.dataSource").value("LIVE"));

        NetworkDevice offlineDevice = deviceRepository.findById(liveDevice.getId()).orElseThrow();
        assertThat(offlineDevice.getStatus()).isEqualTo(DeviceStatus.OFFLINE);

        Optional<NetworkAlarm> unreachableAlarm = alarmRepository
                .findFirstByDeviceIdAndConditionKeyAndLifecycleStatusIn(
                        liveDevice.getId(), "DEVICE_UNREACHABLE", TelemetryQueryService.OPEN_ALARM_STATUSES
                );
        assertThat(unreachableAlarm).isPresent();
        assertThat(unreachableAlarm.get().getLifecycleStatus()).isEqualTo(AlarmLifecycleStatus.ACTIVE);

        // 3. Explicit simulationMode=true device returns SIMULATED tag clearly
        NetworkDevice simDevice = deviceRepository.findAll().stream()
                .filter(NetworkDevice::isSimulationMode)
                .findFirst()
                .orElseThrow();

        mockMvc.perform(post("/api/v1/protocols/snmp/" + simDevice.getId() + "/poll")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reachable").value(true))
                .andExpect(jsonPath("$.dataSource").value("SIMULATED"));

        // Delete live test device via API (verifying FK cleanup across metrics, alarms, and events)
        mockMvc.perform(delete("/api/v1/devices/" + offlineDevice.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    private int findFreeUdpPort() throws IOException {
        try (DatagramSocket socket = new DatagramSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private String loginAsAdmin() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"Admin@123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private static final class TestSnmpAgentResponder implements CommandResponder {
        private final Snmp snmp;

        private TestSnmpAgentResponder(Snmp snmp) {
            this.snmp = snmp;
        }

        @Override
        public <A extends org.snmp4j.smi.Address> void processPdu(CommandResponderEvent<A> event) {
            PDU req = event.getPDU();
            if (req == null) return;

            PDU resp = new PDU();
            resp.setType(PDU.RESPONSE);
            resp.setRequestID(req.getRequestID());
            resp.setErrorStatus(PDU.noError);
            resp.setErrorIndex(0);

            if (req.getType() == PDU.GET) {
                for (VariableBinding vb : req.getVariableBindings()) {
                    OID oid = vb.getOid();
                    if (oid.equals(SnmpAdapter.OID_SYS_DESCR)) {
                        resp.add(new VariableBinding(oid, new OctetString("Cisco IOS XE Lab Agent")));
                    } else if (oid.equals(SnmpAdapter.OID_SYS_UPTIME)) {
                        resp.add(new VariableBinding(oid, new TimeTicks(360_000L))); // 3600s
                    } else if (oid.equals(SnmpAdapter.OID_SYS_NAME)) {
                        resp.add(new VariableBinding(oid, new OctetString("campus-live-rtr.edu")));
                    } else {
                        resp.add(new VariableBinding(oid, new Integer32(0)));
                    }
                }
            } else {
                // End-of-MIB-View for table walks in minimal unit responder
                for (VariableBinding vb : req.getVariableBindings()) {
                    resp.add(new VariableBinding(vb.getOid(), org.snmp4j.smi.Null.endOfMibView));
                }
            }

            try {
                snmp.getMessageDispatcher().returnResponsePdu(
                        event.getMessageProcessingModel(),
                        event.getSecurityModel(),
                        event.getSecurityName(),
                        event.getSecurityLevel(),
                        resp,
                        event.getMaxSizeResponsePDU(),
                        event.getStateReference(),
                        new org.snmp4j.mp.StatusInformation()
                );
            } catch (Exception ignored) {}
        }
    }
}
