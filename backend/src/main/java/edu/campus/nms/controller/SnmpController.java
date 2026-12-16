package edu.campus.nms.controller;

import edu.campus.nms.protocol.snmp.SnmpPollResult;
import edu.campus.nms.service.SnmpMonitoringService;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/protocols/snmp")
public class SnmpController {

    private final SnmpMonitoringService snmpMonitoringService;

    public SnmpController(SnmpMonitoringService snmpMonitoringService) {
        this.snmpMonitoringService = snmpMonitoringService;
    }

    @PostMapping("/{deviceId}/poll")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<SnmpPollResult> pollDevice(@PathVariable Long deviceId) {
        return ResponseEntity.ok(snmpMonitoringService.pollDevice(deviceId, true));
    }

    @PostMapping("/poll-all")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<Map<String, Object>> pollAll() {
        int polledCount = snmpMonitoringService.pollAllSnmpCapableDevices();
        return ResponseEntity.ok(Map.of("polledDevices", polledCount));
    }
}
