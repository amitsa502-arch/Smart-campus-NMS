package edu.campus.nms.service;

import edu.campus.nms.domain.DeviceStatus;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.exception.ResourceNotFoundException;
import edu.campus.nms.protocol.restconf.RestconfAdapter;
import edu.campus.nms.protocol.restconf.RestconfLabSimulator;
import edu.campus.nms.protocol.restconf.RestconfOperationResult;
import edu.campus.nms.repository.NetworkDeviceRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Coordinates RFC 8040 RESTCONF operational/configuration reads and authorized updates.
 */
@Service
public class RestconfManagementService {

    private final NetworkDeviceRepository deviceRepository;
    private final RestconfAdapter restconfAdapter;
    private final RestconfLabSimulator labSimulator;
    private final TelemetryQueryService telemetryQueryService;
    private final AuditLogService auditLogService;

    public RestconfManagementService(
            NetworkDeviceRepository deviceRepository,
            RestconfAdapter restconfAdapter,
            RestconfLabSimulator labSimulator,
            TelemetryQueryService telemetryQueryService,
            AuditLogService auditLogService
    ) {
        this.deviceRepository = deviceRepository;
        this.restconfAdapter = restconfAdapter;
        this.labSimulator = labSimulator;
        this.telemetryQueryService = telemetryQueryService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public RestconfOperationResult query(Long deviceId, String path) {
        return executeOperation(deviceId, "GET", path, null);
    }

    @Transactional
    public RestconfOperationResult updateConfig(Long deviceId, String method, String path, String payload) {
        String safeMethod = ("PUT".equalsIgnoreCase(method) || "PATCH".equalsIgnoreCase(method))
                ? method.toUpperCase()
                : "PATCH";
        return executeOperation(deviceId, safeMethod, path, payload);
    }

    private RestconfOperationResult executeOperation(Long deviceId, String method, String path, String payload) {
        NetworkDevice device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Network device not found with id: " + deviceId));

        RestconfOperationResult result = device.isSimulationMode()
                ? labSimulator.simulate(device, method, path)
                : restconfAdapter.executeLive(device, method, path, payload);

        device.setLastPolledAt(Instant.now());
        if (result.connected()) {
            if (device.getStatus() == DeviceStatus.UNKNOWN || device.getStatus() == DeviceStatus.OFFLINE) {
                device.setStatus(DeviceStatus.ONLINE);
            }
        } else {
            if (result.httpStatus() == 0) {
                device.setStatus(DeviceStatus.OFFLINE);
            }
            telemetryQueryService.recordEvent(
                    device,
                    "RESTCONF_REQUEST_FAILED",
                    "RESTCONF",
                    "MAJOR",
                    result.errorMessage() != null ? result.errorMessage() : "RESTCONF request failed",
                    result.dataSource()
            );
        }
        deviceRepository.save(device);

        auditLogService.record(
                "RESTCONF_" + method,
                "network_devices",
                String.valueOf(device.getId()),
                result.connected() ? "SUCCESS" : "FAILURE",
                "RESTCONF " + method + " " + path + " (" + result.dataSource() + ") HTTP " + result.httpStatus()
        );
        return result;
    }
}
