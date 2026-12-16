package edu.campus.nms.protocol.snmp;

import edu.campus.nms.domain.DataSourceType;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.security.CredentialEncryptionService;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.snmp4j.CommunityTarget;
import org.snmp4j.PDU;
import org.snmp4j.ScopedPDU;
import org.snmp4j.Snmp;
import org.snmp4j.Target;
import org.snmp4j.UserTarget;
import org.snmp4j.event.ResponseEvent;
import org.snmp4j.mp.MPv3;
import org.snmp4j.mp.SnmpConstants;
import org.snmp4j.security.AuthSHA;
import org.snmp4j.security.PrivAES128;
import org.snmp4j.security.SecurityLevel;
import org.snmp4j.security.SecurityModels;
import org.snmp4j.security.SecurityProtocols;
import org.snmp4j.security.USM;
import org.snmp4j.security.UsmUser;
import org.snmp4j.smi.GenericAddress;
import org.snmp4j.smi.OID;
import org.snmp4j.smi.OctetString;
import org.snmp4j.smi.UdpAddress;
import org.snmp4j.smi.Variable;
import org.snmp4j.smi.VariableBinding;
import org.snmp4j.transport.DefaultUdpTransportMapping;
import org.snmp4j.util.DefaultPDUFactory;
import org.snmp4j.util.TableEvent;
import org.snmp4j.util.TableUtils;
import org.springframework.stereotype.Component;

/**
 * Live SNMPv2c / SNMPv3 adapter powered by SNMP4J.
 * Queries SNMPv2-MIB system OIDs, IF-MIB interface tables, and HOST-RESOURCES-MIB CPU/memory metrics.
 */
@Component
public class SnmpAdapter {

    public static final OID OID_SYS_DESCR = new OID("1.3.6.1.2.1.1.1.0");
    public static final OID OID_SYS_UPTIME = new OID("1.3.6.1.2.1.1.3.0");
    public static final OID OID_SYS_NAME = new OID("1.3.6.1.2.1.1.5.0");

    private static final OID OID_IF_DESCR = new OID("1.3.6.1.2.1.2.2.1.2");
    private static final OID OID_IF_SPEED = new OID("1.3.6.1.2.1.2.2.1.5");
    private static final OID OID_IF_OPER_STATUS = new OID("1.3.6.1.2.1.2.2.1.8");
    private static final OID OID_IF_IN_OCTETS = new OID("1.3.6.1.2.1.2.2.1.10");
    private static final OID OID_IF_OUT_OCTETS = new OID("1.3.6.1.2.1.2.2.1.16");

    private static final OID OID_HR_PROCESSOR_LOAD = new OID("1.3.6.1.2.1.25.3.3.1.2");
    private static final OID OID_HR_STORAGE_SIZE = new OID("1.3.6.1.2.1.25.2.3.1.5");
    private static final OID OID_HR_STORAGE_USED = new OID("1.3.6.1.2.1.25.2.3.1.6");

    private static final int TIMEOUT_MS = 2000;
    private static final int RETRIES = 1;

    private final CredentialEncryptionService encryptionService;

    public SnmpAdapter(CredentialEncryptionService encryptionService) {
        this.encryptionService = encryptionService;
    }

    public SnmpPollResult pollLive(NetworkDevice device) {
        long startNanos = System.nanoTime();
        boolean isV3 = "v3".equalsIgnoreCase(device.getSnmpVersion());
        Snmp snmp = null;
        DefaultUdpTransportMapping transport = null;

        try {
            transport = new DefaultUdpTransportMapping();
            snmp = new Snmp(transport);
            if (isV3) {
                configureUsm(snmp, device);
            }
            transport.listen();

            Target<?> target = buildTarget(device, isV3);
            PDU pdu = createPdu(isV3, PDU.GET);
            pdu.add(new VariableBinding(OID_SYS_DESCR));
            pdu.add(new VariableBinding(OID_SYS_UPTIME));
            pdu.add(new VariableBinding(OID_SYS_NAME));

            ResponseEvent<?> response = snmp.send(pdu, target);
            double latencyMs = roundTwo((System.nanoTime() - startNanos) / 1_000_000.0);

            if (response == null || response.getResponse() == null) {
                return unreachableResult(device, latencyMs, "SNMP timeout waiting for response from " + device.getIpAddress());
            }

            PDU respPdu = response.getResponse();
            if (respPdu.getErrorStatus() != PDU.noError) {
                return unreachableResult(device, latencyMs, "SNMP error: " + respPdu.getErrorStatusText());
            }

            String sysDescr = extractString(respPdu, OID_SYS_DESCR);
            long uptimeSeconds = extractUptimeSeconds(respPdu, OID_SYS_UPTIME);
            String sysName = extractString(respPdu, OID_SYS_NAME);

            List<SnmpInterfaceStats> interfaces = queryInterfaces(snmp, target, isV3);
            int totalIf = interfaces.size();
            int activeIf = (int) interfaces.stream().filter(i -> "UP".equals(i.operStatus())).count();

            double cpuUsage = queryCpuLoad(snmp, target, isV3);
            double memoryUsage = queryMemoryUtilization(snmp, target, isV3);

            long totalInOctets = interfaces.stream().mapToLong(SnmpInterfaceStats::inOctets).sum();
            long totalOutOctets = interfaces.stream().mapToLong(SnmpInterfaceStats::outOctets).sum();
            long totalSpeedBps = interfaces.stream()
                    .filter(i -> "UP".equals(i.operStatus()))
                    .mapToLong(SnmpInterfaceStats::speedBps)
                    .sum();

            // Convert counter octets over default sample window or report 0 if no interfaces exposed
            double inboundBps = totalInOctets > 0 ? roundTwo(totalInOctets * 8.0 / Math.max(1, uptimeSeconds)) : 0.0;
            double outboundBps = totalOutOctets > 0 ? roundTwo(totalOutOctets * 8.0 / Math.max(1, uptimeSeconds)) : 0.0;
            double bwUtil = totalSpeedBps > 0
                    ? roundTwo(Math.min(100.0, ((inboundBps + outboundBps) / totalSpeedBps) * 100.0))
                    : 0.0;

            return new SnmpPollResult(
                    device.getId(),
                    device.getDeviceName(),
                    device.getIpAddress(),
                    true,
                    DataSourceType.LIVE,
                    device.getSnmpVersion(),
                    sysDescr,
                    sysName,
                    uptimeSeconds,
                    cpuUsage,
                    memoryUsage,
                    inboundBps,
                    outboundBps,
                    bwUtil,
                    latencyMs,
                    activeIf,
                    totalIf,
                    interfaces,
                    null,
                    Instant.now()
            );
        } catch (Exception ex) {
            double latencyMs = roundTwo((System.nanoTime() - startNanos) / 1_000_000.0);
            return unreachableResult(device, latencyMs, "SNMP poll failed: " + ex.getMessage());
        } finally {
            closeQuietly(snmp, transport);
        }
    }

    private void configureUsm(Snmp snmp, NetworkDevice device) {
        USM usm = new USM(SecurityProtocols.getInstance(), new OctetString(MPv3.createLocalEngineID()), 0);
        SecurityModels.getInstance().addSecurityModel(usm);

        String username = device.getSnmpV3Username() != null ? device.getSnmpV3Username() : "nms-v3";
        String authPass = encryptionService.decrypt(device.getEncryptedSnmpV3AuthPass());
        String privPass = encryptionService.decrypt(device.getEncryptedSnmpV3PrivPass());

        UsmUser user = new UsmUser(
                new OctetString(username),
                authPass != null ? AuthSHA.ID : null,
                authPass != null ? new OctetString(authPass) : null,
                privPass != null ? PrivAES128.ID : null,
                privPass != null ? new OctetString(privPass) : null
        );
        snmp.getUSM().addUser(new OctetString(username), user);
    }

    private Target<?> buildTarget(NetworkDevice device, boolean isV3) {
        UdpAddress address = (UdpAddress) GenericAddress.parse("udp:" + device.getIpAddress() + "/" + device.getSnmpPort());
        if (isV3) {
            UserTarget<UdpAddress> target = new UserTarget<>();
            target.setAddress(address);
            target.setRetries(RETRIES);
            target.setTimeout(TIMEOUT_MS);
            target.setVersion(SnmpConstants.version3);
            String username = device.getSnmpV3Username() != null ? device.getSnmpV3Username() : "nms-v3";
            target.setSecurityName(new OctetString(username));
            boolean hasAuth = device.getEncryptedSnmpV3AuthPass() != null;
            boolean hasPriv = device.getEncryptedSnmpV3PrivPass() != null;
            int level = (hasAuth && hasPriv) ? SecurityLevel.AUTH_PRIV
                    : hasAuth ? SecurityLevel.AUTH_NOPRIV
                    : SecurityLevel.NOAUTH_NOPRIV;
            target.setSecurityLevel(level);
            return target;
        }

        String community = encryptionService.decrypt(device.getEncryptedSnmpCommunity());
        CommunityTarget<UdpAddress> target = new CommunityTarget<>();
        target.setCommunity(new OctetString(community != null ? community : "public"));
        target.setAddress(address);
        target.setRetries(RETRIES);
        target.setTimeout(TIMEOUT_MS);
        target.setVersion(SnmpConstants.version2c);
        return target;
    }

    private PDU createPdu(boolean isV3, int type) {
        PDU pdu = isV3 ? new ScopedPDU() : new PDU();
        pdu.setType(type);
        return pdu;
    }

    private List<SnmpInterfaceStats> queryInterfaces(Snmp snmp, Target<?> target, boolean isV3) {
        TableUtils tableUtils = new TableUtils(snmp, new DefaultPDUFactory(isV3 ? PDU.GETNEXT : PDU.GETBULK));
        OID[] columns = new OID[]{OID_IF_DESCR, OID_IF_SPEED, OID_IF_OPER_STATUS, OID_IF_IN_OCTETS, OID_IF_OUT_OCTETS};
        List<TableEvent> events = tableUtils.getTable(target, columns, null, null);
        List<SnmpInterfaceStats> interfaces = new ArrayList<>();
        if (events == null) {
            return interfaces;
        }
        for (TableEvent event : events) {
            if (event.isError() || event.getColumns() == null) {
                continue;
            }
            VariableBinding[] cols = event.getColumns();
            int ifIndex = event.getIndex() != null && event.getIndex().size() > 0
                    ? event.getIndex().get(0) : interfaces.size() + 1;
            String name = cols[0] != null ? cols[0].getVariable().toString() : "if-" + ifIndex;
            long speed = cols[1] != null ? safeLong(cols[1].getVariable()) : 0L;
            long operCode = cols[2] != null ? safeLong(cols[2].getVariable()) : 2L;
            long inOctets = cols[3] != null ? safeLong(cols[3].getVariable()) : 0L;
            long outOctets = cols[4] != null ? safeLong(cols[4].getVariable()) : 0L;
            interfaces.add(new SnmpInterfaceStats(
                    ifIndex,
                    name,
                    operCode == 1L ? "UP" : "DOWN",
                    speed,
                    inOctets,
                    outOctets
            ));
        }
        return interfaces;
    }

    private double queryCpuLoad(Snmp snmp, Target<?> target, boolean isV3) {
        TableUtils tableUtils = new TableUtils(snmp, new DefaultPDUFactory(isV3 ? PDU.GETNEXT : PDU.GETBULK));
        List<TableEvent> events = tableUtils.getTable(target, new OID[]{OID_HR_PROCESSOR_LOAD}, null, null);
        if (events == null || events.isEmpty()) {
            return 0.0;
        }
        double sum = 0.0;
        int count = 0;
        for (TableEvent event : events) {
            if (!event.isError() && event.getColumns() != null && event.getColumns()[0] != null) {
                sum += safeLong(event.getColumns()[0].getVariable());
                count++;
            }
        }
        return count > 0 ? roundTwo(sum / count) : 0.0;
    }

    private double queryMemoryUtilization(Snmp snmp, Target<?> target, boolean isV3) {
        TableUtils tableUtils = new TableUtils(snmp, new DefaultPDUFactory(isV3 ? PDU.GETNEXT : PDU.GETBULK));
        List<TableEvent> events = tableUtils.getTable(target, new OID[]{OID_HR_STORAGE_SIZE, OID_HR_STORAGE_USED}, null, null);
        if (events == null || events.isEmpty()) {
            return 0.0;
        }
        long totalUnits = 0L;
        long usedUnits = 0L;
        for (TableEvent event : events) {
            if (!event.isError() && event.getColumns() != null) {
                long size = event.getColumns()[0] != null ? safeLong(event.getColumns()[0].getVariable()) : 0L;
                long used = event.getColumns()[1] != null ? safeLong(event.getColumns()[1].getVariable()) : 0L;
                if (size > 0) {
                    totalUnits += size;
                    usedUnits += used;
                }
            }
        }
        return totalUnits > 0 ? roundTwo((usedUnits * 100.0) / totalUnits) : 0.0;
    }

    private SnmpPollResult unreachableResult(NetworkDevice device, double latencyMs, String error) {
        return new SnmpPollResult(
                device.getId(),
                device.getDeviceName(),
                device.getIpAddress(),
                false,
                DataSourceType.LIVE,
                device.getSnmpVersion(),
                null,
                null,
                0L,
                0.0,
                0.0,
                0.0,
                0.0,
                0.0,
                latencyMs,
                0,
                0,
                List.of(),
                error,
                Instant.now()
        );
    }

    private String extractString(PDU pdu, OID oid) {
        Variable var = pdu.getVariable(oid);
        return var != null ? var.toString() : null;
    }

    private long extractUptimeSeconds(PDU pdu, OID oid) {
        Variable var = pdu.getVariable(oid);
        if (var == null) {
            return 0L;
        }
        return safeLong(var) / 100L;
    }

    private long safeLong(Variable var) {
        try {
            return var.toLong();
        } catch (Exception ex) {
            return 0L;
        }
    }

    private void closeQuietly(Snmp snmp, DefaultUdpTransportMapping transport) {
        try {
            if (snmp != null) snmp.close();
        } catch (IOException ignored) {}
        try {
            if (transport != null) transport.close();
        } catch (IOException ignored) {}
    }

    private double roundTwo(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
