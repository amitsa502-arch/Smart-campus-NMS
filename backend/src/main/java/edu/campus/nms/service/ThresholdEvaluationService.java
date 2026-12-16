package edu.campus.nms.service;

import edu.campus.nms.domain.AlarmLifecycleStatus;
import edu.campus.nms.domain.AlarmSeverity;
import edu.campus.nms.domain.DataSourceType;
import edu.campus.nms.domain.NetworkAlarm;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.repository.NetworkAlarmRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Evaluates device reachability and resource thresholds after polling,
 * generating or clearing deduplicated alarms.
 */
@Service
public class ThresholdEvaluationService {

    private final NetworkAlarmRepository alarmRepository;
    private final TelemetryQueryService telemetryQueryService;

    public ThresholdEvaluationService(
            NetworkAlarmRepository alarmRepository,
            TelemetryQueryService telemetryQueryService
    ) {
        this.alarmRepository = alarmRepository;
        this.telemetryQueryService = telemetryQueryService;
    }

    @Transactional
    public void evaluate(
            NetworkDevice device,
            boolean reachable,
            double cpuUsage,
            double memoryUsage,
            double bandwidthUsage,
            String protocolUsed,
            DataSourceType dataSource,
            String reachabilityError
    ) {
        if (!reachable) {
            raiseOrUpdateAlarm(
                    device,
                    "DEVICE_UNREACHABLE",
                    "Device Unreachable: " + device.getDeviceName(),
                    reachabilityError != null ? reachabilityError : "Device failed reachability check on " + device.getIpAddress(),
                    AlarmSeverity.CRITICAL,
                    "reachability",
                    0.0,
                    1.0,
                    protocolUsed,
                    dataSource
            );
            return;
        }

        clearIfOpen(device, "DEVICE_UNREACHABLE", protocolUsed, dataSource);

        evaluateThreshold(
                device, "HIGH_CPU", "High CPU Utilization",
                "cpu_usage", cpuUsage, device.getCpuThreshold(),
                cpuUsage >= 95.0 ? AlarmSeverity.CRITICAL : AlarmSeverity.MAJOR,
                protocolUsed, dataSource
        );
        evaluateThreshold(
                device, "HIGH_MEMORY", "High Memory Utilization",
                "memory_usage", memoryUsage, device.getMemoryThreshold(),
                memoryUsage >= 95.0 ? AlarmSeverity.CRITICAL : AlarmSeverity.MAJOR,
                protocolUsed, dataSource
        );
        evaluateThreshold(
                device, "HIGH_BANDWIDTH", "High Bandwidth Utilization",
                "bandwidth_utilization", bandwidthUsage, device.getBandwidthThreshold(),
                AlarmSeverity.MINOR,
                protocolUsed, dataSource
        );
    }

    private void evaluateThreshold(
            NetworkDevice device,
            String conditionKey,
            String titlePrefix,
            String metricName,
            double observed,
            double threshold,
            AlarmSeverity severity,
            String protocolUsed,
            DataSourceType dataSource
    ) {
        if (observed >= threshold) {
            raiseOrUpdateAlarm(
                    device,
                    conditionKey,
                    titlePrefix + " on " + device.getDeviceName(),
                    String.format("%s reached %.2f%% (threshold %.2f%%)", metricName, observed, threshold),
                    severity,
                    metricName,
                    observed,
                    threshold,
                    protocolUsed,
                    dataSource
            );
        } else {
            clearIfOpen(device, conditionKey, protocolUsed, dataSource);
        }
    }

    private void raiseOrUpdateAlarm(
            NetworkDevice device,
            String conditionKey,
            String title,
            String description,
            AlarmSeverity severity,
            String metricName,
            double observed,
            double threshold,
            String protocolUsed,
            DataSourceType dataSource
    ) {
        Optional<NetworkAlarm> existing = alarmRepository.findFirstByDeviceIdAndConditionKeyAndLifecycleStatusIn(
                device.getId(), conditionKey, TelemetryQueryService.OPEN_ALARM_STATUSES
        );

        if (existing.isPresent()) {
            NetworkAlarm alarm = existing.get();
            alarm.setObservedValue(observed);
            alarm.setThresholdValue(threshold);
            alarm.setDescription(description);
            alarm.setSeverity(severity);
            alarmRepository.save(alarm);
            return;
        }

        NetworkAlarm alarm = new NetworkAlarm();
        alarm.setAlarmCode("ALM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        alarm.setDevice(device);
        alarm.setConditionKey(conditionKey);
        alarm.setTitle(title);
        alarm.setDescription(description);
        alarm.setSeverity(severity);
        alarm.setLifecycleStatus(AlarmLifecycleStatus.ACTIVE);
        alarm.setMetricName(metricName);
        alarm.setObservedValue(observed);
        alarm.setThresholdValue(threshold);
        alarmRepository.save(alarm);

        telemetryQueryService.recordEvent(
                device,
                "ALARM_RAISED_" + conditionKey,
                protocolUsed,
                severity.name(),
                description,
                dataSource
        );
    }

    private void clearIfOpen(
            NetworkDevice device,
            String conditionKey,
            String protocolUsed,
            DataSourceType dataSource
    ) {
        Optional<NetworkAlarm> existing = alarmRepository.findFirstByDeviceIdAndConditionKeyAndLifecycleStatusIn(
                device.getId(), conditionKey, TelemetryQueryService.OPEN_ALARM_STATUSES
        );
        if (existing.isEmpty()) {
            return;
        }

        NetworkAlarm alarm = existing.get();
        alarm.setLifecycleStatus(AlarmLifecycleStatus.CLEARED);
        alarm.setSeverity(AlarmSeverity.CLEARED);
        alarm.setResolvedAt(Instant.now());
        alarm.setResolutionDetails("Auto-cleared after condition recovered below threshold");
        alarmRepository.save(alarm);

        telemetryQueryService.recordEvent(
                device,
                "ALARM_CLEARED_" + conditionKey,
                protocolUsed,
                "INFO",
                "Cleared alarm " + alarm.getAlarmCode() + " after recovery",
                dataSource
        );
    }
}
