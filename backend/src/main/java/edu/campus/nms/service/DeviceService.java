package edu.campus.nms.service;

import edu.campus.nms.domain.DeviceStatus;
import edu.campus.nms.domain.DeviceType;
import edu.campus.nms.domain.ManagementProtocol;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.dto.DeviceRequest;
import edu.campus.nms.dto.DeviceResponse;
import edu.campus.nms.dto.DeviceSummaryStatsResponse;
import edu.campus.nms.exception.DuplicateResourceException;
import edu.campus.nms.exception.ResourceNotFoundException;
import edu.campus.nms.repository.DeviceEventRepository;
import edu.campus.nms.repository.DeviceMetricRepository;
import edu.campus.nms.repository.NetworkAlarmRepository;
import edu.campus.nms.repository.NetworkDeviceRepository;
import edu.campus.nms.security.CredentialEncryptionService;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages campus network device inventory, encrypted protocol credentials, and aggregate status summaries.
 */
@Service
public class DeviceService {

    private final NetworkDeviceRepository deviceRepository;
    private final DeviceMetricRepository metricRepository;
    private final NetworkAlarmRepository alarmRepository;
    private final DeviceEventRepository eventRepository;
    private final CredentialEncryptionService encryptionService;
    private final AuditLogService auditLogService;

    public DeviceService(
            NetworkDeviceRepository deviceRepository,
            DeviceMetricRepository metricRepository,
            NetworkAlarmRepository alarmRepository,
            DeviceEventRepository eventRepository,
            CredentialEncryptionService encryptionService,
            AuditLogService auditLogService
    ) {
        this.deviceRepository = deviceRepository;
        this.metricRepository = metricRepository;
        this.alarmRepository = alarmRepository;
        this.eventRepository = eventRepository;
        this.encryptionService = encryptionService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public Page<DeviceResponse> listDevices(
            DeviceStatus status,
            DeviceType deviceType,
            ManagementProtocol protocol,
            String search,
            Pageable pageable
    ) {
        String normalizedSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        return deviceRepository.searchDevices(status, deviceType, protocol, normalizedSearch, pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public DeviceResponse getDevice(Long id) {
        return toResponse(findDeviceOrThrow(id));
    }

    @Transactional
    public DeviceResponse createDevice(DeviceRequest request) {
        String code = request.deviceCode().trim();
        String ip = request.ipAddress().trim();

        if (deviceRepository.existsByDeviceCode(code)) {
            throw new DuplicateResourceException("Device code already exists: " + code);
        }
        if (deviceRepository.existsByIpAddress(ip)) {
            throw new DuplicateResourceException("IP address already registered: " + ip);
        }

        NetworkDevice device = new NetworkDevice();
        applyRequest(device, request, true);
        NetworkDevice saved = deviceRepository.save(device);

        auditLogService.record(
                "DEVICE_CREATE",
                "network_devices",
                String.valueOf(saved.getId()),
                "SUCCESS",
                "Added device " + saved.getDeviceName() + " (" + saved.getIpAddress() + ")"
        );
        return toResponse(saved);
    }

    @Transactional
    public DeviceResponse updateDevice(Long id, DeviceRequest request) {
        NetworkDevice device = findDeviceOrThrow(id);
        String newCode = request.deviceCode().trim();
        String newIp = request.ipAddress().trim();

        if (!device.getDeviceCode().equals(newCode) && deviceRepository.existsByDeviceCode(newCode)) {
            throw new DuplicateResourceException("Device code already exists: " + newCode);
        }
        if (!device.getIpAddress().equals(newIp) && deviceRepository.existsByIpAddress(newIp)) {
            throw new DuplicateResourceException("IP address already registered: " + newIp);
        }

        applyRequest(device, request, false);
        NetworkDevice saved = deviceRepository.save(device);

        auditLogService.record(
                "DEVICE_UPDATE",
                "network_devices",
                String.valueOf(saved.getId()),
                "SUCCESS",
                "Updated device " + saved.getDeviceName() + " (" + saved.getIpAddress() + ")"
        );
        return toResponse(saved);
    }

    @Transactional
    public void deleteDevice(Long id) {
        NetworkDevice device = findDeviceOrThrow(id);
        eventRepository.detachDevice(id);
        metricRepository.deleteByDeviceId(id);
        alarmRepository.deleteByDeviceId(id);
        deviceRepository.delete(device);
        auditLogService.record(
                "DEVICE_DELETE",
                "network_devices",
                String.valueOf(id),
                "SUCCESS",
                "Deleted device " + device.getDeviceName() + " (" + device.getIpAddress() + ")"
        );
    }

    @Transactional(readOnly = true)
    public DeviceSummaryStatsResponse getSummaryStats() {
        List<NetworkDevice> devices = deviceRepository.findAll();
        long total = devices.size();
        long online = countStatus(devices, DeviceStatus.ONLINE);
        long offline = countStatus(devices, DeviceStatus.OFFLINE);
        long degraded = countStatus(devices, DeviceStatus.DEGRADED);
        long unknown = countStatus(devices, DeviceStatus.UNKNOWN);

        double avgCpu = devices.stream().mapToDouble(NetworkDevice::getCpuUsage).average().orElse(0.0);
        double avgMem = devices.stream().mapToDouble(NetworkDevice::getMemoryUsage).average().orElse(0.0);
        double avgBw = devices.stream().mapToDouble(NetworkDevice::getBandwidthUsage).average().orElse(0.0);

        Map<String, Long> byType = new LinkedHashMap<>();
        for (DeviceType type : DeviceType.values()) {
            byType.put(type.name(), devices.stream().filter(d -> d.getDeviceType() == type).count());
        }

        Map<String, Long> byProtocol = new LinkedHashMap<>();
        for (ManagementProtocol proto : ManagementProtocol.values()) {
            byProtocol.put(proto.name(), devices.stream().filter(d -> d.getManagementProtocol() == proto).count());
        }

        return new DeviceSummaryStatsResponse(
                total,
                online,
                offline,
                degraded,
                unknown,
                roundTwoDecimals(avgCpu),
                roundTwoDecimals(avgMem),
                roundTwoDecimals(avgBw),
                byType,
                byProtocol
        );
    }

    private NetworkDevice findDeviceOrThrow(Long id) {
        return deviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Network device not found with id: " + id));
    }

    private void applyRequest(NetworkDevice device, DeviceRequest req, boolean isCreate) {
        device.setDeviceCode(req.deviceCode().trim());
        device.setDeviceName(req.deviceName().trim());
        device.setIpAddress(req.ipAddress().trim());
        device.setDeviceType(req.deviceType());
        device.setVendor(req.vendor().trim());
        device.setModel(req.model() != null ? req.model().trim() : null);
        device.setLocation(req.location().trim());
        device.setManagementProtocol(req.managementProtocol());
        device.setSimulationMode(req.simulationMode());

        device.setSnmpPort(req.snmpPort() != null ? req.snmpPort() : 161);
        device.setSnmpVersion(req.snmpVersion() != null && !req.snmpVersion().isBlank() ? req.snmpVersion().trim() : "v2c");
        device.setSnmpV3Username(req.snmpV3Username() != null ? req.snmpV3Username().trim() : null);

        device.setNetconfPort(req.netconfPort() != null ? req.netconfPort() : 830);
        device.setNetconfUsername(req.netconfUsername() != null ? req.netconfUsername().trim() : null);

        device.setRestconfPort(req.restconfPort() != null ? req.restconfPort() : 443);
        device.setRestconfBaseUrl(req.restconfBaseUrl() != null ? req.restconfBaseUrl().trim() : null);
        device.setRestconfUsername(req.restconfUsername() != null ? req.restconfUsername().trim() : null);

        device.setCpuThreshold(req.cpuThreshold() != null ? req.cpuThreshold() : 85.0);
        device.setMemoryThreshold(req.memoryThreshold() != null ? req.memoryThreshold() : 85.0);
        device.setBandwidthThreshold(req.bandwidthThreshold() != null ? req.bandwidthThreshold() : 80.0);

        updateSecretIfProvided(req.snmpCommunity(), isCreate, device::setEncryptedSnmpCommunity);
        updateSecretIfProvided(req.snmpV3AuthPass(), isCreate, device::setEncryptedSnmpV3AuthPass);
        updateSecretIfProvided(req.snmpV3PrivPass(), isCreate, device::setEncryptedSnmpV3PrivPass);
        updateSecretIfProvided(req.netconfPassword(), isCreate, device::setEncryptedNetconfPassword);
        updateSecretIfProvided(req.restconfPassword(), isCreate, device::setEncryptedRestconfPassword);
    }

    private void updateSecretIfProvided(String rawSecret, boolean clearIfBlank, Consumer<String> setter) {
        if (rawSecret != null && !rawSecret.isBlank()) {
            setter.accept(encryptionService.encrypt(rawSecret.trim()));
        } else if (clearIfBlank) {
            setter.accept(null);
        }
    }

    private DeviceResponse toResponse(NetworkDevice d) {
        boolean snmpV3Configured = d.getEncryptedSnmpV3AuthPass() != null || d.getEncryptedSnmpV3PrivPass() != null;
        return new DeviceResponse(
                d.getId(),
                d.getDeviceCode(),
                d.getDeviceName(),
                d.getIpAddress(),
                d.getDeviceType(),
                d.getVendor(),
                d.getModel(),
                d.getLocation(),
                d.getManagementProtocol(),
                d.getStatus(),
                d.isSimulationMode(),
                d.getSnmpPort(),
                d.getSnmpVersion(),
                CredentialEncryptionService.maskConfigured(d.getEncryptedSnmpCommunity()),
                d.getSnmpV3Username(),
                snmpV3Configured,
                d.getNetconfPort(),
                d.getNetconfUsername(),
                CredentialEncryptionService.maskConfigured(d.getEncryptedNetconfPassword()),
                d.getRestconfPort(),
                d.getRestconfBaseUrl(),
                d.getRestconfUsername(),
                CredentialEncryptionService.maskConfigured(d.getEncryptedRestconfPassword()),
                d.getCpuUsage(),
                d.getMemoryUsage(),
                d.getBandwidthUsage(),
                d.getUptimeSeconds(),
                d.getCpuThreshold(),
                d.getMemoryThreshold(),
                d.getBandwidthThreshold(),
                d.getLastPolledAt(),
                d.getCreatedAt(),
                d.getUpdatedAt()
        );
    }

    private long countStatus(List<NetworkDevice> devices, DeviceStatus status) {
        return devices.stream().filter(d -> d.getStatus() == status).count();
    }

    private double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
