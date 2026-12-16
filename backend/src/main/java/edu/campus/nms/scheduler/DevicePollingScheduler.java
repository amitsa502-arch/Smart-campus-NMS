package edu.campus.nms.scheduler;

import edu.campus.nms.service.SnmpMonitoringService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Periodically polls SNMP-capable devices when nms.polling.enabled=true.
 */
@Component
@ConditionalOnProperty(name = "nms.polling.enabled", havingValue = "true")
public class DevicePollingScheduler {

    private static final Logger log = LoggerFactory.getLogger(DevicePollingScheduler.class);

    private final SnmpMonitoringService snmpMonitoringService;

    public DevicePollingScheduler(SnmpMonitoringService snmpMonitoringService) {
        this.snmpMonitoringService = snmpMonitoringService;
    }

    @Scheduled(initialDelay = 10_000L, fixedDelayString = "${nms.polling.interval-ms:30000}")
    public void runSnmpPollingCycle() {
        int polled = snmpMonitoringService.pollAllSnmpCapableDevices();
        log.debug("Completed scheduled SNMP polling cycle across {} devices", polled);
    }
}
