package edu.campus.nms.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "network_devices")
public class NetworkDevice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_code", nullable = false, unique = true, length = 40)
    private String deviceCode;

    @Column(name = "device_name", nullable = false, length = 120)
    private String deviceName;

    @Column(name = "ip_address", nullable = false, unique = true, length = 45)
    private String ipAddress;

    @Enumerated(EnumType.STRING)
    @Column(name = "device_type", nullable = false, length = 32)
    private DeviceType deviceType;

    @Column(nullable = false, length = 80)
    private String vendor;

    @Column(length = 80)
    private String model;

    @Column(nullable = false, length = 150)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(name = "management_protocol", nullable = false, length = 24)
    private ManagementProtocol managementProtocol;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private DeviceStatus status = DeviceStatus.UNKNOWN;

    @Column(name = "simulation_mode", nullable = false)
    private boolean simulationMode = false;

    @Column(name = "snmp_port", nullable = false)
    private int snmpPort = 161;

    @Column(name = "snmp_version", nullable = false, length = 10)
    private String snmpVersion = "v2c";

    @Column(name = "encrypted_snmp_community", length = 512)
    private String encryptedSnmpCommunity;

    @Column(name = "snmp_v3_username", length = 100)
    private String snmpV3Username;

    @Column(name = "encrypted_snmp_v3_auth_pass", length = 512)
    private String encryptedSnmpV3AuthPass;

    @Column(name = "encrypted_snmp_v3_priv_pass", length = 512)
    private String encryptedSnmpV3PrivPass;

    @Column(name = "netconf_port", nullable = false)
    private int netconfPort = 830;

    @Column(name = "netconf_username", length = 100)
    private String netconfUsername;

    @Column(name = "encrypted_netconf_password", length = 512)
    private String encryptedNetconfPassword;

    @Column(name = "restconf_port", nullable = false)
    private int restconfPort = 443;

    @Column(name = "restconf_base_url", length = 255)
    private String restconfBaseUrl;

    @Column(name = "restconf_username", length = 100)
    private String restconfUsername;

    @Column(name = "encrypted_restconf_password", length = 512)
    private String encryptedRestconfPassword;

    @Column(name = "cpu_usage", nullable = false)
    private double cpuUsage = 0.0;

    @Column(name = "memory_usage", nullable = false)
    private double memoryUsage = 0.0;

    @Column(name = "bandwidth_usage", nullable = false)
    private double bandwidthUsage = 0.0;

    @Column(name = "uptime_seconds", nullable = false)
    private long uptimeSeconds = 0L;

    @Column(name = "cpu_threshold", nullable = false)
    private double cpuThreshold = 85.0;

    @Column(name = "memory_threshold", nullable = false)
    private double memoryThreshold = 85.0;

    @Column(name = "bandwidth_threshold", nullable = false)
    private double bandwidthThreshold = 80.0;

    @Column(name = "last_polled_at")
    private Instant lastPolledAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getDeviceCode() { return deviceCode; }
    public void setDeviceCode(String deviceCode) { this.deviceCode = deviceCode; }

    public String getDeviceName() { return deviceName; }
    public void setDeviceName(String deviceName) { this.deviceName = deviceName; }

    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }

    public DeviceType getDeviceType() { return deviceType; }
    public void setDeviceType(DeviceType deviceType) { this.deviceType = deviceType; }

    public String getVendor() { return vendor; }
    public void setVendor(String vendor) { this.vendor = vendor; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public ManagementProtocol getManagementProtocol() { return managementProtocol; }
    public void setManagementProtocol(ManagementProtocol managementProtocol) { this.managementProtocol = managementProtocol; }

    public DeviceStatus getStatus() { return status; }
    public void setStatus(DeviceStatus status) { this.status = status; }

    public boolean isSimulationMode() { return simulationMode; }
    public void setSimulationMode(boolean simulationMode) { this.simulationMode = simulationMode; }

    public int getSnmpPort() { return snmpPort; }
    public void setSnmpPort(int snmpPort) { this.snmpPort = snmpPort; }

    public String getSnmpVersion() { return snmpVersion; }
    public void setSnmpVersion(String snmpVersion) { this.snmpVersion = snmpVersion; }

    public String getEncryptedSnmpCommunity() { return encryptedSnmpCommunity; }
    public void setEncryptedSnmpCommunity(String encryptedSnmpCommunity) { this.encryptedSnmpCommunity = encryptedSnmpCommunity; }

    public String getSnmpV3Username() { return snmpV3Username; }
    public void setSnmpV3Username(String snmpV3Username) { this.snmpV3Username = snmpV3Username; }

    public String getEncryptedSnmpV3AuthPass() { return encryptedSnmpV3AuthPass; }
    public void setEncryptedSnmpV3AuthPass(String encryptedSnmpV3AuthPass) { this.encryptedSnmpV3AuthPass = encryptedSnmpV3AuthPass; }

    public String getEncryptedSnmpV3PrivPass() { return encryptedSnmpV3PrivPass; }
    public void setEncryptedSnmpV3PrivPass(String encryptedSnmpV3PrivPass) { this.encryptedSnmpV3PrivPass = encryptedSnmpV3PrivPass; }

    public int getNetconfPort() { return netconfPort; }
    public void setNetconfPort(int netconfPort) { this.netconfPort = netconfPort; }

    public String getNetconfUsername() { return netconfUsername; }
    public void setNetconfUsername(String netconfUsername) { this.netconfUsername = netconfUsername; }

    public String getEncryptedNetconfPassword() { return encryptedNetconfPassword; }
    public void setEncryptedNetconfPassword(String encryptedNetconfPassword) { this.encryptedNetconfPassword = encryptedNetconfPassword; }

    public int getRestconfPort() { return restconfPort; }
    public void setRestconfPort(int restconfPort) { this.restconfPort = restconfPort; }

    public String getRestconfBaseUrl() { return restconfBaseUrl; }
    public void setRestconfBaseUrl(String restconfBaseUrl) { this.restconfBaseUrl = restconfBaseUrl; }

    public String getRestconfUsername() { return restconfUsername; }
    public void setRestconfUsername(String restconfUsername) { this.restconfUsername = restconfUsername; }

    public String getEncryptedRestconfPassword() { return encryptedRestconfPassword; }
    public void setEncryptedRestconfPassword(String encryptedRestconfPassword) { this.encryptedRestconfPassword = encryptedRestconfPassword; }

    public double getCpuUsage() { return cpuUsage; }
    public void setCpuUsage(double cpuUsage) { this.cpuUsage = cpuUsage; }

    public double getMemoryUsage() { return memoryUsage; }
    public void setMemoryUsage(double memoryUsage) { this.memoryUsage = memoryUsage; }

    public double getBandwidthUsage() { return bandwidthUsage; }
    public void setBandwidthUsage(double bandwidthUsage) { this.bandwidthUsage = bandwidthUsage; }

    public long getUptimeSeconds() { return uptimeSeconds; }
    public void setUptimeSeconds(long uptimeSeconds) { this.uptimeSeconds = uptimeSeconds; }

    public double getCpuThreshold() { return cpuThreshold; }
    public void setCpuThreshold(double cpuThreshold) { this.cpuThreshold = cpuThreshold; }

    public double getMemoryThreshold() { return memoryThreshold; }
    public void setMemoryThreshold(double memoryThreshold) { this.memoryThreshold = memoryThreshold; }

    public double getBandwidthThreshold() { return bandwidthThreshold; }
    public void setBandwidthThreshold(double bandwidthThreshold) { this.bandwidthThreshold = bandwidthThreshold; }

    public Instant getLastPolledAt() { return lastPolledAt; }
    public void setLastPolledAt(Instant lastPolledAt) { this.lastPolledAt = lastPolledAt; }

    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
