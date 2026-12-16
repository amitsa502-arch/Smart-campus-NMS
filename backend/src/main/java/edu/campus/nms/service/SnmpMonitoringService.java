package edu.campus.nms.service;

import edu.campus.nms.domain.DeviceMetric;
import edu.campus.nms.domain.DeviceStatus;
import edu.campus.nms.domain.ManagementProtocol;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.exception.ResourceNotFoundException;
import edu.campus.nms.protocol.snmp.SnmpAdapter;
import edu.campus.nms.protocol.snmp.SnmpLabSimulator;
import edu.campus.nms.protocol.snmp.SnmpPollResult;
import edu.campus.nms.repository.DeviceMetricRepository;
import edu.campus.nms.repository.NetworkDeviceRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orchestrates SNMP polling (real SNMP4J UDP or explicit lab simulation),
 * persists device metrics, updates device state, and triggers threshold evaluation.
 */
@Service
public class SnmpMonitoringService {

    private final NetworkDeviceRepository deviceRepository;
    private final DeviceMetricRepository metricRepository;
    private final SnmpAdapter snmpAdapter;
    private final SnmpLabSimulator labSimulator;
    private final ThresholdEvaluationService thresholdService;
    private final TelemetryQueryService telemetryQueryService;
    private final AuditLogService auditLogService;

    public SnmpMonitoringService(
            NetworkDeviceRepository deviceRepository,
            DeviceMetricRepository metricRepository,
            SnmpAdapter snmpAdapter,
            SnmpLabSimulator labSimulator,
            ThresholdEvaluationService thresholdService,
            TelemetryQueryService telemetryQueryService,
            AuditLogService auditLogService
    ) {
        this.deviceRepository = deviceRepository;
        this.metricRepository = metricRepository;
        this.snmpAdapter = snmpAdapter;
        this.labSimulator = labSimulator;
        this.thresholdService = thresholdService;
        this.telemetryQueryService = telemetryQueryService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public SnmpPollResult pollDevice(Long deviceId, boolean manualTrigger) {
        NetworkDevice device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Network device not found with id: " + deviceId));

        SnmpPollResult result = device.isSimulationMode()
                ? labSimulator.simulate(device)
                : snmpAdapter.pollLive(device);

        persistTelemetry(device, result);

        if (manualTrigger) {
            auditLogService.record(
                    "SNMP_POLL",
                    "network_devices",
                    String.valueOf(device.getId()),
                    result.reachable() ? "SUCCESS" : "FAILURE",
                    "SNMP poll (" + result.dataSource() + ") reachable=" + result.reachable()
            );
        }
        return result;
    }

    @Transactional
    public int pollAllSnmpCapableDevices() {
        List<NetworkDevice> targets = deviceRepository.findAll().stream()
                .filter(d -> d.getManagementProtocol() == ManagementProtocol.SNMP
                        || d.getManagementProtocol() == ManagementProtocol.MULTI)
                .toList();

        for (NetworkDevice device : targets) {
            pollDevice(device.getId(), false);
        }
        return targets.size();
    }

    private void persistTelemetry(NetworkDevice device, SnmpPollResult result) {
        DeviceMetric metric = new DeviceMetric();
        metric.setDevice(device);
        metric.setProtocolUsed("SNMP");
        metric.setDataSource(result.dataSource());
        metric.setReachable(result.reachable());
        metric.setCpuUsage(result.cpuUsage());
        metric.setMemoryUsage(result.memoryUsage());
        metric.setInboundBps(result.inboundBps());
        metric.setOutboundBps(result.outboundBps());
        metric.setBandwidthUtilization(result.bandwidthUtilization());
        metric.setLatencyMs(result.latencyMs());
        metric.setPacketLossPct(result.reachable() ? 0.0 : 100.0);
        metric.setActiveInterfaces(result.activeInterfaces());
        metric.setTotalInterfaces(result.totalInterfaces());
        metricRepository.save(metric);

        if (result.reachable()) {
            boolean highLoad = result.cpuUsage() >= device.getCpuThreshold()
                    || result.memoryUsage() >= device.getMemoryThreshold()
                    || result.bandwidthUtilization() >= device.getBandwidthThreshold();
            device.setStatus(highLoad ? DeviceStatus.DEGRADED : DeviceStatus.ONLINE);
            device.setCpuUsage(result.cpuUsage());
            device.setMemoryUsage(result.memoryUsage());
            device.setBandwidthUsage(result.bandwidthUtilization());
            device.setUptimeSeconds(result.uptimeSeconds());
        } else {
            device.setStatus(DeviceStatus.OFFLINE);
            telemetryQueryService.recordEvent(
                    device,
                    "SNMP_POLL_FAILED",
                    "SNMP",
                    "CRITICAL",
                    result.errorMessage() != null ? result.errorMessage() : "SNMP poll unreachable",
                    result.dataSource()
            );
        }
        device.setLastPolledAt(Instant.now());
        deviceRepository.save(device);

        thresholdService.evaluate(
                device,
                result.reachable(),
                result.cpuUsage(),
                result.memoryUsage(),
                result.bandwidthUtilization(),
                "SNMP",
                result.dataSource(),
                result.errorMessage()
        );
    }
}
