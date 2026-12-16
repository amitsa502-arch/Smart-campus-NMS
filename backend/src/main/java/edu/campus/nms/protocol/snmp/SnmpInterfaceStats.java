package edu.campus.nms.protocol.snmp;

public record SnmpInterfaceStats(
        int ifIndex,
        String name,
        String operStatus,
        long speedBps,
        long inOctets,
        long outOctets
) {
}
