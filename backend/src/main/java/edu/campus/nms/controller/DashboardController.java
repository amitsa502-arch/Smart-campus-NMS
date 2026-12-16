package edu.campus.nms.controller;

import edu.campus.nms.dto.DashboardOverviewResponse;
import edu.campus.nms.dto.DeviceEventResponse;
import edu.campus.nms.dto.DeviceMetricResponse;
import edu.campus.nms.service.TelemetryQueryService;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class DashboardController {

    private final TelemetryQueryService telemetryQueryService;

    public DashboardController(TelemetryQueryService telemetryQueryService) {
        this.telemetryQueryService = telemetryQueryService;
    }

    @GetMapping("/dashboard/overview")
    public ResponseEntity<DashboardOverviewResponse> getOverview() {
        return ResponseEntity.ok(telemetryQueryService.getDashboardOverview());
    }

    @GetMapping("/devices/{id}/metrics")
    public ResponseEntity<List<DeviceMetricResponse>> getDeviceMetrics(
            @PathVariable Long id,
            @RequestParam(defaultValue = "30") int limit
    ) {
        return ResponseEntity.ok(telemetryQueryService.getDeviceMetrics(id, limit));
    }

    @GetMapping("/events")
    public ResponseEntity<Page<DeviceEventResponse>> listEvents(
            @RequestParam(required = false) Long deviceId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(telemetryQueryService.listEvents(deviceId, pageable));
    }
}
