package edu.campus.nms.controller;

import edu.campus.nms.protocol.netconf.NetconfOperationRequest;
import edu.campus.nms.protocol.netconf.NetconfOperationResult;
import edu.campus.nms.service.NetconfManagementService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/protocols/netconf")
public class NetconfController {

    private final NetconfManagementService netconfService;

    public NetconfController(NetconfManagementService netconfService) {
        this.netconfService = netconfService;
    }

    @PostMapping("/{deviceId}/get-config")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<NetconfOperationResult> getConfig(
            @PathVariable Long deviceId,
            @RequestBody(required = false) NetconfOperationRequest request
    ) {
        String filter = request != null ? request.filter() : null;
        return ResponseEntity.ok(netconfService.execute(deviceId, "GET_CONFIG", filter));
    }

    @PostMapping("/{deviceId}/get")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<NetconfOperationResult> getOperational(
            @PathVariable Long deviceId,
            @RequestBody(required = false) NetconfOperationRequest request
    ) {
        String filter = request != null ? request.filter() : null;
        return ResponseEntity.ok(netconfService.execute(deviceId, "GET", filter));
    }

    @PostMapping("/{deviceId}/test-connection")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<NetconfOperationResult> testConnection(@PathVariable Long deviceId) {
        return ResponseEntity.ok(netconfService.execute(deviceId, "TEST_CONNECTION", null));
    }
}
