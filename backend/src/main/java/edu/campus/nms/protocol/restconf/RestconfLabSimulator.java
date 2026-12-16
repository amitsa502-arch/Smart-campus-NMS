package edu.campus.nms.protocol.restconf;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import edu.campus.nms.domain.DataSourceType;
import edu.campus.nms.domain.NetworkDevice;
import java.time.Instant;
import org.springframework.stereotype.Component;

/**
 * Provides explicitly labeled SIMULATED RFC 8040 YANG JSON payloads when device.simulationMode=true.
 */
@Component
public class RestconfLabSimulator {

    private final ObjectMapper objectMapper;

    public RestconfLabSimulator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public RestconfOperationResult simulate(NetworkDevice device, String method, String path) {
        ObjectNode root = objectMapper.createObjectNode();
        ObjectNode interfacesWrapper = root.putObject("ietf-interfaces:interfaces");
        ArrayNode ifaceList = interfacesWrapper.putArray("interface");

        ObjectNode gi01 = ifaceList.addObject();
        gi01.put("name", "GigabitEthernet0/1");
        gi01.put("description", "SIMULATED Campus Access Uplink (" + device.getDeviceCode() + ")");
        gi01.put("type", "iana-if-type:ethernetCsmacd");
        gi01.put("enabled", true);
        gi01.put("oper-status", "up");

        ObjectNode ipv4 = gi01.putObject("ietf-ip:ipv4");
        ArrayNode addresses = ipv4.putArray("address");
        ObjectNode addr = addresses.addObject();
        addr.put("ip", device.getIpAddress());
        addr.put("netmask", "255.255.255.0");

        JsonNode yangData = root;
        return new RestconfOperationResult(
                device.getId(),
                device.getDeviceName(),
                "https://" + device.getIpAddress() + ":" + device.getRestconfPort() + (path != null ? path : "/restconf/data/ietf-interfaces:interfaces"),
                method != null ? method.toUpperCase() : "GET",
                200,
                true,
                DataSourceType.SIMULATED,
                yangData,
                4.1,
                null,
                Instant.now()
        );
    }
}
