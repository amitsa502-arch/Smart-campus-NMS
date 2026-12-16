package edu.campus.nms.protocol.restconf;

import jakarta.validation.constraints.NotBlank;

public record RestconfQueryRequest(
        @NotBlank(message = "YANG resource path is required")
        String path,
        String method,
        String payload
) {
}
