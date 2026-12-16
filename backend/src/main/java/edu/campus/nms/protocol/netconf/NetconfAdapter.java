package edu.campus.nms.protocol.netconf;

import edu.campus.nms.domain.DataSourceType;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.security.CredentialEncryptionService;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.channel.ClientChannel;
import org.apache.sshd.client.channel.ClientChannelEvent;
import org.apache.sshd.client.keyverifier.AcceptAllServerKeyVerifier;
import org.apache.sshd.client.session.ClientSession;
import org.springframework.stereotype.Component;

/**
 * Live NETCONF over SSH (RFC 6241 / RFC 6242) adapter powered by Apache MINA SSHD.
 */
@Component
public class NetconfAdapter {

    private static final String EOM_DELIMITER = "]]>]]>";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(4);
    private static final Pattern CAPABILITY_PATTERN = Pattern.compile("<capability>(.*?)</capability>");

    private static final String CLIENT_HELLO = """
            <?xml version="1.0" encoding="UTF-8"?>
            <hello xmlns="urn:ietf:params:xml:ns:netconf:base:1.0">
              <capabilities>
                <capability>urn:ietf:params:netconf:base:1.0</capability>
              </capabilities>
            </hello>]]>]]>""";

    private final CredentialEncryptionService encryptionService;

    public NetconfAdapter(CredentialEncryptionService encryptionService) {
        this.encryptionService = encryptionService;
    }

    public NetconfOperationResult executeLive(NetworkDevice device, String operation, String subtreeFilter) {
        long startNanos = System.nanoTime();
        String username = device.getNetconfUsername() != null ? device.getNetconfUsername() : "admin";
        String password = encryptionService.decrypt(device.getEncryptedNetconfPassword());
        int port = device.getNetconfPort() > 0 ? device.getNetconfPort() : 830;

        try (SshClient client = SshClient.setUpDefaultClient()) {
            client.setServerKeyVerifier(AcceptAllServerKeyVerifier.INSTANCE);
            client.start();

            try (ClientSession session = client.connect(username, device.getIpAddress(), port)
                    .verify(CONNECT_TIMEOUT)
                    .getSession()) {
                if (password != null && !password.isBlank()) {
                    session.addPasswordIdentity(password);
                }
                session.auth().verify(CONNECT_TIMEOUT);

                try (ClientChannel channel = session.createSubsystemChannel("netconf")) {
                    channel.open().verify(CONNECT_TIMEOUT);

                    OutputStream out = channel.getInvertedIn();
                    InputStream in = channel.getInvertedOut();

                    // Exchange RFC 6241 <hello> capabilities
                    String serverHello = readUntilDelimiter(in, 4000);
                    List<String> capabilities = parseCapabilities(serverHello);

                    out.write(CLIENT_HELLO.getBytes(StandardCharsets.UTF_8));
                    out.flush();

                    String payload = null;
                    if (!"TEST_CONNECTION".equalsIgnoreCase(operation)) {
                        String rpc = buildRpc(operation, subtreeFilter);
                        out.write((rpc + EOM_DELIMITER).getBytes(StandardCharsets.UTF_8));
                        out.flush();
                        payload = readUntilDelimiter(in, 5000);
                    }

                    // Gracefully close NETCONF session
                    String closeRpc = """
                            <?xml version="1.0" encoding="UTF-8"?>
                            <rpc message-id="999" xmlns="urn:ietf:params:xml:ns:netconf:base:1.0">
                              <close-session/>
                            </rpc>]]>]]>""";
                    out.write(closeRpc.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                    channel.waitFor(java.util.EnumSet.of(ClientChannelEvent.CLOSED), 1000L);

                    double latencyMs = roundTwo((System.nanoTime() - startNanos) / 1_000_000.0);
                    return new NetconfOperationResult(
                            device.getId(),
                            device.getDeviceName(),
                            device.getIpAddress(),
                            port,
                            true,
                            DataSourceType.LIVE,
                            operation,
                            capabilities,
                            payload,
                            latencyMs,
                            null,
                            Instant.now()
                    );
                }
            }
        } catch (Exception ex) {
            double latencyMs = roundTwo((System.nanoTime() - startNanos) / 1_000_000.0);
            return new NetconfOperationResult(
                    device.getId(),
                    device.getDeviceName(),
                    device.getIpAddress(),
                    port,
                    false,
                    DataSourceType.LIVE,
                    operation,
                    List.of(),
                    null,
                    latencyMs,
                    "NETCONF connection failed: " + ex.getMessage(),
                    Instant.now()
            );
        }
    }

    private String buildRpc(String operation, String filterXml) {
        String filterBlock = (filterXml != null && !filterXml.isBlank())
                ? "<filter type=\"subtree\">" + filterXml.trim() + "</filter>"
                : "";

        if ("GET_CONFIG".equalsIgnoreCase(operation)) {
            return """
                    <?xml version="1.0" encoding="UTF-8"?>
                    <rpc message-id="101" xmlns="urn:ietf:params:xml:ns:netconf:base:1.0">
                      <get-config>
                        <source><running/></source>
                        %s
                      </get-config>
                    </rpc>""".formatted(filterBlock);
        }

        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <rpc message-id="102" xmlns="urn:ietf:params:xml:ns:netconf:base:1.0">
                  <get>
                    %s
                  </get>
                </rpc>""".formatted(filterBlock);
    }

    private String readUntilDelimiter(InputStream in, long timeoutMs) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[1024];
        long deadline = System.currentTimeMillis() + timeoutMs;

        while (System.currentTimeMillis() < deadline) {
            if (in.available() > 0) {
                int read = in.read(chunk);
                if (read == -1) {
                    break;
                }
                buffer.write(chunk, 0, read);
                String text = buffer.toString(StandardCharsets.UTF_8);
                int idx = text.indexOf(EOM_DELIMITER);
                if (idx >= 0) {
                    return text.substring(0, idx).trim();
                }
            } else {
                try {
                    Thread.sleep(25);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        String partial = buffer.toString(StandardCharsets.UTF_8).trim();
        if (partial.isEmpty()) {
            throw new IOException("Timed out waiting for NETCONF delimiter");
        }
        return partial.replace(EOM_DELIMITER, "").trim();
    }

    private List<String> parseCapabilities(String helloXml) {
        List<String> caps = new ArrayList<>();
        if (helloXml == null) {
            return caps;
        }
        Matcher matcher = CAPABILITY_PATTERN.matcher(helloXml);
        while (matcher.find()) {
            caps.add(matcher.group(1).trim());
        }
        return caps;
    }

    private double roundTwo(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
