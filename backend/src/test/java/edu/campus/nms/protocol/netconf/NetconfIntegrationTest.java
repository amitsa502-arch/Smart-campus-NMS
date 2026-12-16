package edu.campus.nms.protocol.netconf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import edu.campus.nms.domain.DeviceStatus;
import edu.campus.nms.domain.DeviceType;
import edu.campus.nms.domain.ManagementProtocol;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.repository.NetworkDeviceRepository;
import edu.campus.nms.security.CredentialEncryptionService;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.apache.sshd.server.Environment;
import org.apache.sshd.server.ExitCallback;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.channel.ChannelSession;
import org.apache.sshd.server.command.Command;
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider;
import org.apache.sshd.server.subsystem.SubsystemFactory;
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
class NetconfIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private NetworkDeviceRepository deviceRepository;

    @Autowired
    private CredentialEncryptionService encryptionService;

    @Test
    void connectsToLiveApacheMinaNetconfServerAndHandlesFailureAndSimulatedMode() throws Exception {
        String token = loginAsAdmin();

        SshServer sshd = SshServer.setUpDefaultServer();
        sshd.setHost("127.0.0.1");
        sshd.setPort(0);
        sshd.setKeyPairProvider(new SimpleGeneratorHostKeyProvider());
        sshd.setPasswordAuthenticator((username, password, session) ->
                "netconf-user".equals(username) && "netconf-secret".equals(password));
        sshd.setSubsystemFactories(List.of(new TestNetconfSubsystemFactory()));
        sshd.start();

        int port = sshd.getPort();

        NetworkDevice device = new NetworkDevice();
        device.setDeviceCode("FW-NETCONF-LIVE");
        device.setDeviceName("Live NETCONF Test Firewall");
        device.setIpAddress("127.0.0.1");
        device.setDeviceType(DeviceType.FIREWALL);
        device.setVendor("Juniper");
        device.setLocation("Local Lab");
        device.setManagementProtocol(ManagementProtocol.NETCONF);
        device.setSimulationMode(false);
        device.setNetconfPort(port);
        device.setNetconfUsername("netconf-user");
        device.setEncryptedNetconfPassword(encryptionService.encrypt("netconf-secret"));
        device = deviceRepository.save(device);

        try {
            mockMvc.perform(post("/api/v1/protocols/netconf/" + device.getId() + "/get-config")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.connected").value(true))
                    .andExpect(jsonPath("$.dataSource").value("LIVE"))
                    .andExpect(jsonPath("$.capabilities[0]").value("urn:ietf:params:netconf:base:1.0"))
                    .andExpect(jsonPath("$.xmlPayload").value(org.hamcrest.Matchers.containsString("<running-cfg-ok/>")));

            mockMvc.perform(post("/api/v1/protocols/netconf/" + device.getId() + "/get")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.connected").value(true))
                    .andExpect(jsonPath("$.xmlPayload").value(org.hamcrest.Matchers.containsString("<oper-state-ok/>")));
        } finally {
            sshd.stop(true);
        }

        // Server stopped -> connection failure must be honestly reported and device marked OFFLINE
        mockMvc.perform(post("/api/v1/protocols/netconf/" + device.getId() + "/test-connection")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connected").value(false))
                .andExpect(jsonPath("$.dataSource").value("LIVE"));

        NetworkDevice failed = deviceRepository.findById(device.getId()).orElseThrow();
        assertThat(failed.getStatus()).isEqualTo(DeviceStatus.OFFLINE);

        // Explicit simulationMode=true device returns SIMULATED response
        NetworkDevice simDevice = deviceRepository.findAll().stream()
                .filter(NetworkDevice::isSimulationMode)
                .findFirst()
                .orElseThrow();

        mockMvc.perform(post("/api/v1/protocols/netconf/" + simDevice.getId() + "/get-config")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connected").value(true))
                .andExpect(jsonPath("$.dataSource").value("SIMULATED"));

        mockMvc.perform(delete("/api/v1/devices/" + device.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    private String loginAsAdmin() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"Admin@123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private static final class TestNetconfSubsystemFactory implements SubsystemFactory {
        @Override
        public String getName() {
            return "netconf";
        }

        @Override
        public Command createSubsystem(ChannelSession channel) {
            return new Command() {
                private InputStream in;
                private OutputStream out;
                private ExitCallback exitCallback;
                private Thread worker;

                @Override
                public void setInputStream(InputStream in) { this.in = in; }

                @Override
                public void setOutputStream(OutputStream out) { this.out = out; }

                @Override
                public void setErrorStream(OutputStream err) {}

                @Override
                public void setExitCallback(ExitCallback callback) { this.exitCallback = callback; }

                @Override
                public void start(ChannelSession ch, Environment env) {
                    worker = new Thread(() -> {
                        try {
                            String hello = """
                                    <hello xmlns="urn:ietf:params:xml:ns:netconf:base:1.0">
                                      <capabilities>
                                        <capability>urn:ietf:params:netconf:base:1.0</capability>
                                      </capabilities>
                                    </hello>]]>]]>""";
                            out.write(hello.getBytes(StandardCharsets.UTF_8));
                            out.flush();

                            StringBuilder buf = new StringBuilder();
                            byte[] chunk = new byte[1024];
                            int n;
                            while ((n = in.read(chunk)) != -1) {
                                buf.append(new String(chunk, 0, n, StandardCharsets.UTF_8));
                                int idx;
                                while ((idx = buf.indexOf("]]>]]>")) >= 0) {
                                    String msg = buf.substring(0, idx);
                                    buf.delete(0, idx + 6);
                                    if (msg.contains("<get-config>")) {
                                        out.write("<rpc-reply message-id=\"101\"><data><running-cfg-ok/></data></rpc-reply>]]>]]>".getBytes(StandardCharsets.UTF_8));
                                        out.flush();
                                    } else if (msg.contains("<get>")) {
                                        out.write("<rpc-reply message-id=\"102\"><data><oper-state-ok/></data></rpc-reply>]]>]]>".getBytes(StandardCharsets.UTF_8));
                                        out.flush();
                                    } else if (msg.contains("<close-session/>")) {
                                        out.write("<rpc-reply message-id=\"999\"><ok/></rpc-reply>]]>]]>".getBytes(StandardCharsets.UTF_8));
                                        out.flush();
                                        exitCallback.onExit(0);
                                        return;
                                    }
                                }
                            }
                        } catch (IOException ignored) {
                            exitCallback.onExit(1);
                        }
                    });
                    worker.setDaemon(true);
                    worker.start();
                }

                @Override
                public void destroy(ChannelSession ch) {
                    if (worker != null) worker.interrupt();
                }
            };
        }
    }
}
