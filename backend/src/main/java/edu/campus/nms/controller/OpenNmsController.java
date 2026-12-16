package edu.campus.nms.controller;

import edu.campus.nms.protocol.opennms.OpenNmsAdapter;
import edu.campus.nms.protocol.opennms.OpenNmsSyncResult;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/protocols/opennms")
public class OpenNmsController {

    private final OpenNmsAdapter openNmsAdapter;

    public OpenNmsController(OpenNmsAdapter openNmsAdapter) {
        this.openNmsAdapter = openNmsAdapter;
    }

    @GetMapping("/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERATOR', 'VIEWER')")
    public ResponseEntity<OpenNmsSyncResult> getStatus() {
        return ResponseEntity.ok(openNmsAdapter.fetchNodesStatus());
    }
}
