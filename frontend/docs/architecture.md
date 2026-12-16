# Smart Campus Network Monitoring System — Architecture & Diagrams

## 1. System Architecture Diagram

```mermaid
flowchart TB
    UI["React + Vite + Tailwind CSS\n(Recharts, Lucide Icons)"]
    API["Spring Boot 3.5.x REST API\nSpring Security (JWT + RBAC)"]
    SCHED["Polling & Threshold Engine\n(Spring Scheduler)"]
    ALARM["Alarm Lifecycle Manager\n(Deduplication + State Machine)"]
    PROTO["Multi-Protocol Mediation Layer"]
    SNMP["SNMP4J Adapter\n(v2c / v3 + Explicit Lab Sim)"]
    NETCONF["Apache MINA SSHD\nNETCONF Adapter (RFC 6241)"]
    RESTCONF["RFC 8040 RESTCONF Client\n(YANG JSON/XML)"]
    OPENNMS["OpenNMS REST v2 Adapter"]
    DB[("MySQL 8.0\nDevices, Metrics, Alarms, Logs")]
    PROM["Prometheus\nScrapes /actuator/prometheus"]
    GRAF["Grafana\nObservability Dashboards"]
    NET["Campus Network Devices\nRouters / Switches / Firewalls / APs"]

    UI -->|HTTPS / JSON + JWT| API
    API --> DB
    API --> ALARM
    API --> PROTO
    SCHED --> PROTO
    SCHED --> ALARM
    ALARM --> DB
    PROTO --> SNMP
    PROTO --> NETCONF
    PROTO --> RESTCONF
    PROTO --> OPENNMS
    SNMP --> NET
    NETCONF --> NET
    RESTCONF --> NET
    API -->|Micrometer Metrics| PROM
    PROM --> GRAF
```

## 2. Data Flow Diagram (Level 1)

```mermaid
flowchart LR
    ADMIN["Campus IT Admin"] -->|"1. Login & Manage Devices"| UI["Web Dashboard"]
    UI -->|"2. Authenticated REST Calls"| BE["Spring Boot API"]
    BE -->|"3. Encrypted Credentials & Inventory"| MYSQL[("MySQL DB")]
    POLLER["Scheduled Poller"] -->|"4. Poll SNMP / NETCONF / RESTCONF"| DEVICES["Network Devices / Simulators"]
    DEVICES -->|"5. Telemetry & Operational Data"| POLLER
    POLLER -->|"6. Store Time-Series Metrics"| MYSQL
    POLLER -->|"7. Evaluate Thresholds"| ALARMS["Alarm Engine"]
    ALARMS -->|"8. Create / Clear Deduplicated Alarms"| MYSQL
    BE -->|"9. Expose Metrics"| PROM["Prometheus"] -->|"10. Visualize"| GRAF["Grafana"]
```
