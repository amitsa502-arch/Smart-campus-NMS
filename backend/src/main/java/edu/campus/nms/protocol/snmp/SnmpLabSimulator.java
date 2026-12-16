package edu.campus.nms.protocol.snmp;

import edu.campus.nms.domain.DataSourceType;
import edu.campus.nms.domain.NetworkDevice;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

/**
 * Generates explicitly labeled SIMULATED SNMP telemetry for lab demonstration
 * when physical SNMP agents are unavailable and device.simulationMode=true.
 */
@Component
public class SnmpLabSimulator {

    public SnmpPollResult simulate(NetworkDevice device) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        double cpu = roundTwo(22.0 + rnd.nextDouble(58.0));
        double mem = roundTwo(35.0 + rnd.nextDouble(48.0));
        double inboundBps = roundTwo(18_000_000.0 + rnd.nextDouble(120_000_000.0));
        double outboundBps = roundTwo(14_000_000.0 + rnd.nextDouble(95_000_000.0));
        double bwUtil = roundTwo(Math.min(95.0, ((inboundBps + outboundBps) / 1_000_000_000.0) * 100.0));
        double latency = roundTwo(1.2 + rnd.nextDouble(4.5));
        long uptime = Math.max(device.getUptimeSeconds() + 30L, 86_400L + rnd.nextLong(500_000L));

        List<SnmpInterfaceStats> interfaces = List.of(
                new SnmpInterfaceStats(1, "GigabitEthernet0/1", "UP", 1_000_000_000L, 4_250_112_900L, 3_890_440_120L),
                new SnmpInterfaceStats(2, "GigabitEthernet0/2", "UP", 1_000_000_000L, 1_920_330_100L, 1_410_220_000L),
                new SnmpInterfaceStats(3, "TenGigabitEthernet1/0", "UP", 10_000_000_000L, 18_400_550_000L, 15_100_990_000L)
        );

        return new SnmpPollResult(
                device.getId(),
                device.getDeviceName(),
                device.getIpAddress(),
                true,
                DataSourceType.SIMULATED,
                device.getSnmpVersion(),
                device.getVendor() + " " + (device.getModel() != null ? device.getModel() : "") + " [SIMULATED LAB AGENT]",
                device.getDeviceCode() + ".campus.edu",
                uptime,
                cpu,
                mem,
                inboundBps,
                outboundBps,
                bwUtil,
                latency,
                interfaces.size(),
                interfaces.size(),
                interfaces,
                null,
                Instant.now()
        );
    }

    private double roundTwo(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
