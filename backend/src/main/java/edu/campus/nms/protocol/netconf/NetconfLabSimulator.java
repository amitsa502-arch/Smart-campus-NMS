package edu.campus.nms.protocol.netconf;

import edu.campus.nms.domain.DataSourceType;
import edu.campus.nms.domain.NetworkDevice;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Provides explicitly labeled SIMULATED NETCONF XML payloads when device.simulationMode=true.
 */
@Component
public class NetconfLabSimulator {

    private static final List<String> LAB_CAPABILITIES = List.of(
            "urn:ietf:params:netconf:base:1.0",
            "urn:ietf:params:netconf:capability:writable-running:1.0",
            "urn:ietf:params:xml:ns:yang:ietf-interfaces?module=ietf-interfaces&revision=2018-02-20"
    );

    public NetconfOperationResult simulate(NetworkDevice device, String operation) {
        String xmlPayload = switch (operation.toUpperCase()) {
            case "TEST_CONNECTION" -> null;
            case "GET" -> """
                    <rpc-reply message-id="102" xmlns="urn:ietf:params:xml:ns:netconf:base:1.0">
                      <data>
                        <interfaces-state xmlns="urn:ietf:params:xml:ns:yang:ietf-interfaces">
                          <interface>
                            <name>GigabitEthernet0/1</name>
                            <oper-status>up</oper-status>
                            <statistics><in-octets>4250112900</in-octets><out-octets>3890440120</out-octets></statistics>
                          </interface>
                        </interfaces-state>
                      </data>
                    </rpc-reply>""";
            default -> """
                    <rpc-reply message-id="101" xmlns="urn:ietf:params:xml:ns:netconf:base:1.0">
                      <data>
                        <interfaces xmlns="urn:ietf:params:xml:ns:yang:ietf-interfaces">
                          <interface>
                            <name>GigabitEthernet0/1</name>
                            <description>SIMULATED Campus Uplink (%s)</description>
                            <enabled>true</enabled>
                          </interface>
                        </interfaces>
                      </data>
                    </rpc-reply>""".formatted(device.getDeviceCode());
        };

        return new NetconfOperationResult(
                device.getId(),
                device.getDeviceName(),
                device.getIpAddress(),
                device.getNetconfPort(),
                true,
                DataSourceType.SIMULATED,
                operation,
                LAB_CAPABILITIES,
                xmlPayload,
                3.4,
                null,
                Instant.now()
        );
    }
}
