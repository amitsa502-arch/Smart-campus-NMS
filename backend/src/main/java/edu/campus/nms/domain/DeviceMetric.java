package edu.campus.nms.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "device_metrics")
public class DeviceMetric {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "device_id", nullable = false)
    private NetworkDevice device;

    @Column(name = "protocol_used", nullable = false, length = 24)
    private String protocolUsed;

    @Enumerated(EnumType.STRING)
    @Column(name = "data_source", nullable = false, length = 16)
    private DataSourceType dataSource = DataSourceType.LIVE;

    @Column(nullable = false)
    private boolean reachable = true;

    @Column(name = "cpu_usage", nullable = false)
    private double cpuUsage = 0.0;

    @Column(name = "memory_usage", nullable = false)
    private double memoryUsage = 0.0;

    @Column(name = "inbound_bps", nullable = false)
    private double inboundBps = 0.0;

    @Column(name = "outbound_bps", nullable = false)
    private double outboundBps = 0.0;

    @Column(name = "bandwidth_utilization", nullable = false)
    private double bandwidthUtilization = 0.0;

    @Column(name = "latency_ms", nullable = false)
    private double latencyMs = 0.0;

    @Column(name = "packet_loss_pct", nullable = false)
    private double packetLossPct = 0.0;

    @Column(name = "active_interfaces", nullable = false)
    private int activeInterfaces = 0;

    @Column(name = "total_interfaces", nullable = false)
    private int totalInterfaces = 0;

    @Column(name = "recorded_at", nullable = false, updatable = false)
    private Instant recordedAt;

    @PrePersist
    protected void onCreate() {
        if (this.recordedAt == null) {
            this.recordedAt = Instant.now();
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public NetworkDevice getDevice() { return device; }
    public void setDevice(NetworkDevice device) { this.device = device; }

    public String getProtocolUsed() { return protocolUsed; }
    public void setProtocolUsed(String protocolUsed) { this.protocolUsed = protocolUsed; }

    public DataSourceType getDataSource() { return dataSource; }
    public void setDataSource(DataSourceType dataSource) { this.dataSource = dataSource; }

    public boolean isReachable() { return reachable; }
    public void setReachable(boolean reachable) { this.reachable = reachable; }

    public double getCpuUsage() { return cpuUsage; }
    public void setCpuUsage(double cpuUsage) { this.cpuUsage = cpuUsage; }

    public double getMemoryUsage() { return memoryUsage; }
    public void setMemoryUsage(double memoryUsage) { this.memoryUsage = memoryUsage; }

    public double getInboundBps() { return inboundBps; }
    public void setInboundBps(double inboundBps) { this.inboundBps = inboundBps; }

    public double getOutboundBps() { return outboundBps; }
    public void setOutboundBps(double outboundBps) { this.outboundBps = outboundBps; }

    public double getBandwidthUtilization() { return bandwidthUtilization; }
    public void setBandwidthUtilization(double bandwidthUtilization) { this.bandwidthUtilization = bandwidthUtilization; }

    public double getLatencyMs() { return latencyMs; }
    public void setLatencyMs(double latencyMs) { this.latencyMs = latencyMs; }

    public double getPacketLossPct() { return packetLossPct; }
    public void setPacketLossPct(double packetLossPct) { this.packetLossPct = packetLossPct; }

    public int getActiveInterfaces() { return activeInterfaces; }
    public void setActiveInterfaces(int activeInterfaces) { this.activeInterfaces = activeInterfaces; }

    public int getTotalInterfaces() { return totalInterfaces; }
    public void setTotalInterfaces(int totalInterfaces) { this.totalInterfaces = totalInterfaces; }

    public Instant getRecordedAt() { return recordedAt; }
    public void setRecordedAt(Instant recordedAt) { this.recordedAt = recordedAt; }
}
