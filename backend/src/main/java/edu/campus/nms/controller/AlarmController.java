package edu.campus.nms.controller;

import edu.campus.nms.domain.AlarmLifecycleStatus;
import edu.campus.nms.domain.AlarmSeverity;
import edu.campus.nms.dto.AlarmResponse;
import edu.campus.nms.dto.AssignAlarmRequest;
import edu.campus.nms.dto.CreateAlarmRequest;
import edu.campus.nms.dto.ResolveAlarmRequest;
import edu.campus.nms.service.AlarmLifecycleService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/alarms")
public class AlarmController {

    private final AlarmLifecycleService alarmService;

    public AlarmController(AlarmLifecycleService alarmService) {
        this.alarmService = alarmService;
    }

    @GetMapping
    public ResponseEntity<Page<AlarmResponse>> listAlarms(
            @RequestParam(required = false) AlarmSeverity severity,
            @RequestParam(required = false) AlarmLifecycleStatus status,
            @RequestParam(required = false) Long deviceId,
            @PageableDefault(size = 25) Pageable pageable
    ) {
        return ResponseEntity.ok(alarmService.listAlarms(severity, status, deviceId, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AlarmResponse> getAlarm(@PathVariable Long id) {
        return ResponseEntity.ok(alarmService.getAlarm(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<AlarmResponse> createAlarm(@Valid @RequestBody CreateAlarmRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(alarmService.detectAndGenerate(request));
    }

    @PostMapping("/{id}/acknowledge")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<AlarmResponse> acknowledge(
            @PathVariable Long id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(alarmService.acknowledge(id, authentication.getName()));
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<AlarmResponse> assign(
            @PathVariable Long id,
            @Valid @RequestBody AssignAlarmRequest request
    ) {
        return ResponseEntity.ok(alarmService.assign(id, request.assignee()));
    }

    @PostMapping("/{id}/resolve")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<AlarmResponse> resolve(
            @PathVariable Long id,
            @Valid @RequestBody ResolveAlarmRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(alarmService.resolve(id, request.resolutionDetails(), authentication.getName()));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<AlarmResponse> close(@PathVariable Long id) {
        return ResponseEntity.ok(alarmService.close(id));
    }
}
