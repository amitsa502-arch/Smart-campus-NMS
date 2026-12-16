package edu.campus.nms.service;

import edu.campus.nms.domain.DeviceStatus;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.exception.ResourceNotFoundException;
import edu.campus.nms.protocol.netconf.NetconfAdapter;
import edu.campus.nms.protocol.netconf.NetconfLabSimulator;
import edu.campus.nms.protocol.netconf.NetconfOperationResult;
import edu.campus.nms.repository.NetworkDeviceRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Coordinates NETCONF session tests, running configuration retrieval,
 * and operational state queries across live SSH targets or explicit lab simulators.
 */
@Service
public class NetconfManagementService {

    private final NetworkDeviceRepository deviceRepository;
    private final NetconfAdapter netconfAdapter;
    private final NetconfLabSimulator labSimulator;
    private final TelemetryQueryService telemetryQueryService;
    private final AuditLogService auditLogService;

    public NetconfManagementService(
            NetworkDeviceRepository deviceRepository,
            NetconfAdapter netconfAdapter,
            NetconfLabSimulator labSimulator,
            TelemetryQueryService telemetryQueryService,
            AuditLogService auditLogService
    ) {
        this.deviceRepository = deviceRepository;
        this.netconfAdapter = netconfAdapter;
        this.labSimulator = labSimulator;
        this.telemetryQueryService = telemetryQueryService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public NetconfOperationResult execute(Long deviceId, String operation, String filter) {
        NetworkDevice device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Network device not found with id: " + deviceId));

        NetconfOperationResult result = device.isSimulationMode()
                ? labSimulator.simulate(device, operation)
                : netconfAdapter.executeLive(device, operation, filter);

        device.setLastPolledAt(Instant.now());
        if (result.connected()) {
            if (device.getStatus() == DeviceStatus.UNKNOWN || device.getStatus() == DeviceStatus.OFFLINE) {
                device.setStatus(DeviceStatus.ONLINE);
            }
        } else {
            device.setStatus(DeviceStatus.OFFLINE);
            telemetryQueryService.recordEvent(
                    device,
                    "NETCONF_CONNECTION_FAILED",
                    "NETCONF",
                    "CRITICAL",
                    result.errorMessage() != null ? result.errorMessage() : "NETCONF session failed",
                    result.dataSource()
            );
        }
        deviceRepository.save(device);

        auditLogService.record(
                "NETCONF_" + operation.toUpperCase(),
                "network_devices",
                String.valueOf(device.getId()),
                result.connected() ? "SUCCESS" : "FAILURE",
                "NETCONF " + operation + " (" + result.dataSource() + ") connected=" + result.connected()
        );
        return result;
    }
}
