package edu.campus.nms.service;

import edu.campus.nms.domain.AlarmLifecycleStatus;
import edu.campus.nms.domain.AlarmSeverity;
import edu.campus.nms.domain.DataSourceType;
import edu.campus.nms.domain.NetworkAlarm;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.dto.AlarmResponse;
import edu.campus.nms.dto.CreateAlarmRequest;
import edu.campus.nms.exception.InvalidAlarmTransitionException;
import edu.campus.nms.exception.ResourceNotFoundException;
import edu.campus.nms.repository.NetworkAlarmRepository;
import edu.campus.nms.repository.NetworkDeviceRepository;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages the full 6-stage alarm lifecycle (Detection -> Generation -> Acknowledgement
 * -> Assignment -> Resolution -> Closure) with deduplication and audit logging.
 */
@Service
public class AlarmLifecycleService {

    private static final EnumSet<AlarmLifecycleStatus> ACKNOWLEDGEABLE = EnumSet.of(
            AlarmLifecycleStatus.DETECTED, AlarmLifecycleStatus.ACTIVE
    );
    private static final EnumSet<AlarmLifecycleStatus> ASSIGNABLE = EnumSet.of(
            AlarmLifecycleStatus.DETECTED, AlarmLifecycleStatus.ACTIVE,
            AlarmLifecycleStatus.ACKNOWLEDGED, AlarmLifecycleStatus.ASSIGNED
    );
    private static final EnumSet<AlarmLifecycleStatus> RESOLVABLE = EnumSet.of(
            AlarmLifecycleStatus.DETECTED, AlarmLifecycleStatus.ACTIVE,
            AlarmLifecycleStatus.ACKNOWLEDGED, AlarmLifecycleStatus.ASSIGNED
    );
    private static final EnumSet<AlarmLifecycleStatus> CLOSABLE = EnumSet.of(
            AlarmLifecycleStatus.RESOLVED, AlarmLifecycleStatus.CLEARED
    );

    private final NetworkAlarmRepository alarmRepository;
    private final NetworkDeviceRepository deviceRepository;
    private final TelemetryQueryService telemetryQueryService;
    private final AuditLogService auditLogService;

    public AlarmLifecycleService(
            NetworkAlarmRepository alarmRepository,
            NetworkDeviceRepository deviceRepository,
            TelemetryQueryService telemetryQueryService,
            AuditLogService auditLogService
    ) {
        this.alarmRepository = alarmRepository;
        this.deviceRepository = deviceRepository;
        this.telemetryQueryService = telemetryQueryService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public Page<AlarmResponse> listAlarms(
            AlarmSeverity severity,
            AlarmLifecycleStatus status,
            Long deviceId,
            Pageable pageable
    ) {
        return alarmRepository.searchAlarms(severity, status, deviceId, pageable)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public AlarmResponse getAlarm(Long id) {
        return toResponse(findAlarmOrThrow(id));
    }

    @Transactional
    public AlarmResponse detectAndGenerate(CreateAlarmRequest request) {
        NetworkDevice device = deviceRepository.findById(request.deviceId())
                .orElseThrow(() -> new ResourceNotFoundException("Network device not found with id: " + request.deviceId()));

        String conditionKey = request.conditionKey().trim().toUpperCase();
        Optional<NetworkAlarm> existing = alarmRepository.findFirstByDeviceIdAndConditionKeyAndLifecycleStatusIn(
                device.getId(), conditionKey, TelemetryQueryService.OPEN_ALARM_STATUSES
        );

        if (existing.isPresent()) {
            NetworkAlarm current = existing.get();
            current.setSeverity(request.severity());
            current.setDescription(request.description().trim());
            current.setObservedValue(request.observedValue());
            current.setThresholdValue(request.thresholdValue());
            NetworkAlarm updated = alarmRepository.save(current);
            auditLogService.record(
                    "ALARM_DEDUPLICATED",
                    "network_alarms",
                    String.valueOf(updated.getId()),
                    "SUCCESS",
                    "Merged ongoing condition " + conditionKey + " into " + updated.getAlarmCode()
            );
            return toResponse(updated);
        }

        // Stage 1 (DETECTED) -> Stage 2 (ACTIVE / Generated)
        NetworkAlarm alarm = new NetworkAlarm();
        alarm.setAlarmCode("ALM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        alarm.setDevice(device);
        alarm.setConditionKey(conditionKey);
        alarm.setTitle(request.title().trim());
        alarm.setDescription(request.description().trim());
        alarm.setSeverity(request.severity());
        alarm.setLifecycleStatus(AlarmLifecycleStatus.DETECTED);
        alarm.setMetricName(request.metricName());
        alarm.setObservedValue(request.observedValue());
        alarm.setThresholdValue(request.thresholdValue());
        alarm.setLifecycleStatus(AlarmLifecycleStatus.ACTIVE);

        NetworkAlarm saved = alarmRepository.save(alarm);

        telemetryQueryService.recordEvent(
                device,
                "ALARM_GENERATED",
                device.getManagementProtocol().name(),
                saved.getSeverity().name(),
                saved.getTitle() + ": " + saved.getDescription(),
                device.isSimulationMode() ? DataSourceType.SIMULATED : DataSourceType.SYSTEM
        );
        auditLogService.record(
                "ALARM_CREATE",
                "network_alarms",
                String.valueOf(saved.getId()),
                "SUCCESS",
                "Generated alarm " + saved.getAlarmCode() + " (" + saved.getSeverity() + ")"
        );
        return toResponse(saved);
    }

    @Transactional
    public AlarmResponse acknowledge(Long id, String actorUsername) {
        NetworkAlarm alarm = findAlarmOrThrow(id);
        if (!ACKNOWLEDGEABLE.contains(alarm.getLifecycleStatus())) {
            throw new InvalidAlarmTransitionException(
                    "Cannot acknowledge alarm in status " + alarm.getLifecycleStatus()
            );
        }
        alarm.setLifecycleStatus(AlarmLifecycleStatus.ACKNOWLEDGED);
        alarm.setAcknowledgedBy(actorUsername);
        alarm.setAcknowledgedAt(Instant.now());
        NetworkAlarm saved = alarmRepository.save(alarm);

        auditLogService.record(
                "ALARM_ACKNOWLEDGE",
                "network_alarms",
                String.valueOf(saved.getId()),
                "SUCCESS",
                "Acknowledged alarm " + saved.getAlarmCode()
        );
        return toResponse(saved);
    }

    @Transactional
    public AlarmResponse assign(Long id, String assignee) {
        NetworkAlarm alarm = findAlarmOrThrow(id);
        if (!ASSIGNABLE.contains(alarm.getLifecycleStatus())) {
            throw new InvalidAlarmTransitionException(
                    "Cannot assign alarm in status " + alarm.getLifecycleStatus()
            );
        }
        alarm.setLifecycleStatus(AlarmLifecycleStatus.ASSIGNED);
        alarm.setAssignedTo(assignee.trim());
        NetworkAlarm saved = alarmRepository.save(alarm);

        auditLogService.record(
                "ALARM_ASSIGN",
                "network_alarms",
                String.valueOf(saved.getId()),
                "SUCCESS",
                "Assigned alarm " + saved.getAlarmCode() + " to " + saved.getAssignedTo()
        );
        return toResponse(saved);
    }

    @Transactional
    public AlarmResponse resolve(Long id, String resolutionDetails, String actorUsername) {
        NetworkAlarm alarm = findAlarmOrThrow(id);
        if (!RESOLVABLE.contains(alarm.getLifecycleStatus())) {
            throw new InvalidAlarmTransitionException(
                    "Cannot resolve alarm in status " + alarm.getLifecycleStatus()
            );
        }
        alarm.setLifecycleStatus(AlarmLifecycleStatus.RESOLVED);
        alarm.setResolvedBy(actorUsername);
        alarm.setResolutionDetails(resolutionDetails.trim());
        alarm.setResolvedAt(Instant.now());
        NetworkAlarm saved = alarmRepository.save(alarm);

        telemetryQueryService.recordEvent(
                alarm.getDevice(),
                "ALARM_RESOLVED",
                alarm.getDevice().getManagementProtocol().name(),
                "INFO",
                "Resolved " + saved.getAlarmCode() + ": " + saved.getResolutionDetails(),
                DataSourceType.SYSTEM
        );
        auditLogService.record(
                "ALARM_RESOLVE",
                "network_alarms",
                String.valueOf(saved.getId()),
                "SUCCESS",
                "Resolved alarm " + saved.getAlarmCode()
        );
        return toResponse(saved);
    }

    @Transactional
    public AlarmResponse close(Long id) {
        NetworkAlarm alarm = findAlarmOrThrow(id);
        if (!CLOSABLE.contains(alarm.getLifecycleStatus())) {
            throw new InvalidAlarmTransitionException(
                    "Alarm must be RESOLVED or CLEARED before closing (current status: " + alarm.getLifecycleStatus() + ")"
            );
        }
        alarm.setLifecycleStatus(AlarmLifecycleStatus.CLOSED);
        alarm.setClosedAt(Instant.now());
        NetworkAlarm saved = alarmRepository.save(alarm);

        auditLogService.record(
                "ALARM_CLOSE",
                "network_alarms",
                String.valueOf(saved.getId()),
                "SUCCESS",
                "Closed alarm " + saved.getAlarmCode()
        );
        return toResponse(saved);
    }

    private NetworkAlarm findAlarmOrThrow(Long id) {
        return alarmRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Network alarm not found with id: " + id));
    }

    private AlarmResponse toResponse(NetworkAlarm a) {
        NetworkDevice d = a.getDevice();
        return new AlarmResponse(
                a.getId(),
                a.getAlarmCode(),
                d.getId(),
                d.getDeviceName(),
                d.getIpAddress(),
                a.getConditionKey(),
                a.getTitle(),
                a.getDescription(),
                a.getSeverity(),
                a.getLifecycleStatus(),
                a.getMetricName(),
                a.getObservedValue(),
                a.getThresholdValue(),
                a.getAcknowledgedBy(),
                a.getAcknowledgedAt(),
                a.getAssignedTo(),
                a.getResolvedBy(),
                a.getResolutionDetails(),
                a.getResolvedAt(),
                a.getClosedAt(),
                a.getCreatedAt(),
                a.getUpdatedAt()
        );
    }
}
