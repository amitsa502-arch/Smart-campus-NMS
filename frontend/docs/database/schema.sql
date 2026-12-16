-- Smart Campus Network Monitoring System (SC-NMS)
-- MySQL 8.0 Schema (Aligned with JPA / Hibernate 6 ddl-auto=validate)

CREATE DATABASE IF NOT EXISTS smart_campus_nms
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE smart_campus_nms;

CREATE TABLE IF NOT EXISTS admin_users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE,
    email VARCHAR(120) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    role VARCHAR(32) NOT NULL DEFAULT 'ROLE_OPERATOR',
    enabled BIT(1) NOT NULL DEFAULT b'1',
    last_login_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS network_devices (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    device_code VARCHAR(40) NOT NULL UNIQUE,
    device_name VARCHAR(120) NOT NULL,
    ip_address VARCHAR(45) NOT NULL UNIQUE,
    device_type VARCHAR(32) NOT NULL,
    vendor VARCHAR(80) NOT NULL,
    model VARCHAR(80) NULL,
    location VARCHAR(150) NOT NULL,
    management_protocol VARCHAR(24) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'UNKNOWN',
    simulation_mode BIT(1) NOT NULL DEFAULT b'0',
    snmp_port INT NOT NULL DEFAULT 161,
    snmp_version VARCHAR(10) NOT NULL DEFAULT 'v2c',
    encrypted_snmp_community VARCHAR(512) NULL,
    snmp_v3_username VARCHAR(100) NULL,
    encrypted_snmp_v3_auth_pass VARCHAR(512) NULL,
    encrypted_snmp_v3_priv_pass VARCHAR(512) NULL,
    netconf_port INT NOT NULL DEFAULT 830,
    netconf_username VARCHAR(100) NULL,
    encrypted_netconf_password VARCHAR(512) NULL,
    restconf_port INT NOT NULL DEFAULT 443,
    restconf_base_url VARCHAR(255) NULL,
    restconf_username VARCHAR(100) NULL,
    encrypted_restconf_password VARCHAR(512) NULL,
    cpu_usage DOUBLE NOT NULL DEFAULT 0.0,
    memory_usage DOUBLE NOT NULL DEFAULT 0.0,
    bandwidth_usage DOUBLE NOT NULL DEFAULT 0.0,
    uptime_seconds BIGINT NOT NULL DEFAULT 0,
    cpu_threshold DOUBLE NOT NULL DEFAULT 85.0,
    memory_threshold DOUBLE NOT NULL DEFAULT 85.0,
    bandwidth_threshold DOUBLE NOT NULL DEFAULT 80.0,
    last_polled_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_devices_status (status),
    INDEX idx_devices_type (device_type),
    INDEX idx_devices_protocol (management_protocol)
);

CREATE TABLE IF NOT EXISTS device_metrics (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    device_id BIGINT NOT NULL,
    protocol_used VARCHAR(24) NOT NULL,
    data_source VARCHAR(16) NOT NULL DEFAULT 'LIVE',
    reachable BIT(1) NOT NULL DEFAULT b'1',
    cpu_usage DOUBLE NOT NULL DEFAULT 0.0,
    memory_usage DOUBLE NOT NULL DEFAULT 0.0,
    inbound_bps DOUBLE NOT NULL DEFAULT 0.0,
    outbound_bps DOUBLE NOT NULL DEFAULT 0.0,
    bandwidth_utilization DOUBLE NOT NULL DEFAULT 0.0,
    latency_ms DOUBLE NOT NULL DEFAULT 0.0,
    packet_loss_pct DOUBLE NOT NULL DEFAULT 0.0,
    active_interfaces INT NOT NULL DEFAULT 0,
    total_interfaces INT NOT NULL DEFAULT 0,
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_metrics_device FOREIGN KEY (device_id) REFERENCES network_devices(id) ON DELETE CASCADE,
    INDEX idx_metrics_device_time (device_id, recorded_at)
);

CREATE TABLE IF NOT EXISTS network_alarms (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    alarm_code VARCHAR(40) NOT NULL UNIQUE,
    device_id BIGINT NOT NULL,
    condition_key VARCHAR(120) NOT NULL,
    title VARCHAR(180) NOT NULL,
    description TEXT NOT NULL,
    severity VARCHAR(24) NOT NULL,
    lifecycle_status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
    metric_name VARCHAR(64) NULL,
    observed_value DOUBLE NULL,
    threshold_value DOUBLE NULL,
    acknowledged_by VARCHAR(64) NULL,
    acknowledged_at TIMESTAMP NULL,
    assigned_to VARCHAR(64) NULL,
    resolved_by VARCHAR(64) NULL,
    resolution_details TEXT NULL,
    resolved_at TIMESTAMP NULL,
    closed_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_alarms_device FOREIGN KEY (device_id) REFERENCES network_devices(id) ON DELETE CASCADE,
    INDEX idx_alarms_status_sev (lifecycle_status, severity),
    INDEX idx_alarms_dedup (device_id, condition_key, lifecycle_status)
);

CREATE TABLE IF NOT EXISTS device_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    device_id BIGINT NULL,
    event_type VARCHAR(64) NOT NULL,
    protocol VARCHAR(24) NULL,
    severity VARCHAR(24) NOT NULL DEFAULT 'INFO',
    message TEXT NOT NULL,
    data_source VARCHAR(16) NOT NULL DEFAULT 'SYSTEM',
    occurred_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_events_device FOREIGN KEY (device_id) REFERENCES network_devices(id) ON DELETE SET NULL,
    INDEX idx_events_time (occurred_at)
);

CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    actor_username VARCHAR(64) NOT NULL,
    action VARCHAR(80) NOT NULL,
    target_resource VARCHAR(120) NOT NULL,
    target_id VARCHAR(64) NULL,
    outcome VARCHAR(24) NOT NULL,
    details TEXT NULL,
    source_ip VARCHAR(45) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_audit_actor_time (actor_username, created_at)
);
