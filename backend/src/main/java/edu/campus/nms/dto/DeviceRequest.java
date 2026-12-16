package edu.campus.nms.dto;

import edu.campus.nms.domain.DeviceType;
import edu.campus.nms.domain.ManagementProtocol;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DeviceRequest(
        @NotBlank(message = "Device code is required")
        @Size(max = 40, message = "Device code must be at most 40 characters")
        String deviceCode,

        @NotBlank(message = "Device name is required")
        @Size(max = 120, message = "Device name must be at most 120 characters")
        String deviceName,

        @NotBlank(message = "IP address is required")
        @Pattern(
                regexp = "^((25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(25[0-5]|2[0-4]\\d|[01]?\\d\\d?)$|^([0-9a-fA-F]{1,4}:){7}[0-9a-fA-F]{1,4}$",
                message = "Must be a valid IPv4 or IPv6 address"
        )
        String ipAddress,

        @NotNull(message = "Device type is required")
        DeviceType deviceType,

        @NotBlank(message = "Vendor is required")
        @Size(max = 80)
        String vendor,

        @Size(max = 80)
        String model,

        @NotBlank(message = "Location is required")
        @Size(max = 150)
        String location,

        @NotNull(message = "Management protocol is required")
        ManagementProtocol managementProtocol,

        boolean simulationMode,

        @Min(value = 1, message = "SNMP port must be >= 1")
        @Max(value = 65535, message = "SNMP port must be <= 65535")
        Integer snmpPort,

        @Size(max = 10)
        String snmpVersion,

        String snmpCommunity,
        String snmpV3Username,
        String snmpV3AuthPass,
        String snmpV3PrivPass,

        @Min(1) @Max(65535)
        Integer netconfPort,
        String netconfUsername,
        String netconfPassword,

        @Min(1) @Max(65535)
        Integer restconfPort,
        String restconfBaseUrl,
        String restconfUsername,
        String restconfPassword,

        @DecimalMin("1.0") @DecimalMax("100.0")
        Double cpuThreshold,

        @DecimalMin("1.0") @DecimalMax("100.0")
        Double memoryThreshold,

        @DecimalMin("1.0") @DecimalMax("100.0")
        Double bandwidthThreshold
) {
}
