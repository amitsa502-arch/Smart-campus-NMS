package edu.campus.nms.service;

import edu.campus.nms.domain.AlarmLifecycleStatus;
import edu.campus.nms.domain.AlarmSeverity;
import edu.campus.nms.domain.DataSourceType;
import edu.campus.nms.domain.DeviceEvent;
import edu.campus.nms.domain.DeviceMetric;
import edu.campus.nms.domain.DeviceStatus;
import edu.campus.nms.domain.NetworkDevice;
import edu.campus.nms.dto.DashboardOverviewResponse;
import edu.campus.nms.dto.DeviceEventResponse;
import edu.campus.nms.dto.DeviceMetricResponse;
import edu.campus.nms.exception.ResourceNotFoundException;
import edu.campus.nms.repository.DeviceEventRepository;
import edu.campus.nms.repository.DeviceMetricRepository;
import edu.campus.nms.repository.NetworkAlarmRepository;
import edu.campus.nms.repository.NetworkDeviceRepository;
import java.util.EnumSet;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Provides read-only telemetry, event stream, and dashboard KPI aggregations backed by MySQL/JPA.
 */
@Service
public class TelemetryQueryService {

    public static final EnumSet<AlarmLifecycleStatus> OPEN_ALARM_STATUSES = EnumSet.of(
            AlarmLifecycleStatus.DETECTED,
            AlarmLifecycleStatus.ACTIVE,
            AlarmLifecycleStatus.ACKNOWLEDGED,
            AlarmLifecycleStatus.ASSIGNED
    );

    private final NetworkDeviceRepository deviceRepository;
    private final DeviceMetricRepository metricRepository;
    private final NetworkAlarmRepository alarmRepository;
    private final DeviceEventRepository eventRepository;

    public TelemetryQueryService(
            NetworkDeviceRepository deviceRepository,
            DeviceMetricRepository metricRepository,
            NetworkAlarmRepository alarmRepository,
            DeviceEventRepository eventRepository
    ) {
        this.deviceRepository = deviceRepository;
        this.metricRepository = metricRepository;
        this.alarmRepository = alarmRepository;
        this.eventRepository = eventRepository;
    }

    @Transactional(readOnly = true)
    public DashboardOverviewResponse getDashboardOverview() {
        List<NetworkDevice> devices = deviceRepository.findAll();
        long total = devices.size();
        long online = devices.stream().filter(d -> d.getStatus() == DeviceStatus.ONLINE).count();
        long offline = devices.stream().filter(d -> d.getStatus() == DeviceStatus.OFFLINE).count();
        long degraded = devices.stream().filter(d -> d.getStatus() == DeviceStatus.DEGRADED).count();

        long activeAlarms = alarmRepository.countByLifecycleStatusIn(OPEN_ALARM_STATUSES);
        long criticalAlarms = alarmRepository.countBySeverityAndLifecycleStatusIn(
                AlarmSeverity.CRITICAL, OPEN_ALARM_STATUSES
        );

        double avgCpu = roundTwo(devices.stream().mapToDouble(NetworkDevice::getCpuUsage).average().orElse(0.0));
        double avgMem = roundTwo(devices.stream().mapToDouble(NetworkDevice::getMemoryUsage).average().orElse(0.0));
        double avgBw = roundTwo(devices.stream().mapToDouble(NetworkDevice::getBandwidthUsage).average().orElse(0.0));

        double availability = total > 0 ? roundTwo(((online + degraded) * 100.0) / total) : 0.0;

        List<DeviceEventResponse> recentEvents = eventRepository
                .findRecentEvents(null, PageRequest.of(0, 10))
                .getContent()
                .stream()
                .map(this::toEventResponse)
                .toList();

        return new DashboardOverviewResponse(
                total,
                online,
                offline,
                degraded,
                activeAlarms,
                criticalAlarms,
                avgCpu,
                avgMem,
                avgBw,
                availability,
                recentEvents
        );
    }

    @Transactional(readOnly = true)
    public List<DeviceMetricResponse> getDeviceMetrics(Long deviceId, int limit) {
        if (!deviceRepository.existsById(deviceId)) {
            throw new ResourceNotFoundException("Network device not found with id: " + deviceId);
        }
        int safeLimit = Math.max(1, Math.min(limit, 200));
        return metricRepository.findByDeviceIdOrderByRecordedAtDesc(deviceId, PageRequest.of(0, safeLimit))
                .stream()
                .map(this::toMetricResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<DeviceEventResponse> listEvents(Long deviceId, Pageable pageable) {
        return eventRepository.findRecentEvents(deviceId, pageable).map(this::toEventResponse);
    }

    @Transactional
    public void recordEvent(
            NetworkDevice device,
            String eventType,
            String protocol,
            String severity,
            String message,
            DataSourceType dataSource
    ) {
        DeviceEvent event = new DeviceEvent();
        event.setDevice(device);
        event.setEventType(eventType);
        event.setProtocol(protocol);
        event.setSeverity(severity);
        event.setMessage(message);
        event.setDataSource(dataSource);
        eventRepository.save(event);
    }

    private DeviceMetricResponse toMetricResponse(DeviceMetric m) {
        return new DeviceMetricResponse(
                m.getId(),
                m.getDevice().getId(),
                m.getProtocolUsed(),
                m.getDataSource(),
                m.isReachable(),
                m.getCpuUsage(),
                m.getMemoryUsage(),
                m.getInboundBps(),
                m.getOutboundBps(),
                m.getBandwidthUtilization(),
                m.getLatencyMs(),
                m.getPacketLossPct(),
                m.getActiveInterfaces(),
                m.getTotalInterfaces(),
                m.getRecordedAt()
        );
    }

    private DeviceEventResponse toEventResponse(DeviceEvent e) {
        NetworkDevice d = e.getDevice();
        return new DeviceEventResponse(
                e.getId(),
                d != null ? d.getId() : null,
                d != null ? d.getDeviceName() : "System",
                e.getEventType(),
                e.getProtocol(),
                e.getSeverity(),
                e.getMessage(),
                e.getDataSource(),
                e.getOccurredAt()
        );
    }

    private double roundTwo(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
