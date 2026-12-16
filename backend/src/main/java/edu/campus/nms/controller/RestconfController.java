package edu.campus.nms.controller;

import edu.campus.nms.protocol.restconf.RestconfOperationResult;
import edu.campus.nms.protocol.restconf.RestconfQueryRequest;
import edu.campus.nms.service.RestconfManagementService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/protocols/restconf")
public class RestconfController {

    private final RestconfManagementService restconfService;

    public RestconfController(RestconfManagementService restconfService) {
        this.restconfService = restconfService;
    }

    @PostMapping("/{deviceId}/query")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR')")
    public ResponseEntity<RestconfOperationResult> queryResource(
            @PathVariable Long deviceId,
            @Valid @RequestBody RestconfQueryRequest request
    ) {
        return ResponseEntity.ok(restconfService.query(deviceId, request.path()));
    }

    @PostMapping("/{deviceId}/config")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<RestconfOperationResult> modifyConfig(
            @PathVariable Long deviceId,
            @Valid @RequestBody RestconfQueryRequest request
    ) {
        return ResponseEntity.ok(restconfService.updateConfig(
                deviceId,
                request.method(),
                request.path(),
                request.payload()
        ));
    }
}
