# Smart Campus Network Monitoring System (SC-NMS)

An open-source, multi-protocol Network Management System built with **Spring Boot 3.5.x (Java 17)**, **React + Vite + Tailwind CSS**, **MySQL**, **SNMP4J**, **Apache MINA SSHD (NETCONF)**, **RESTCONF (RFC 8040)**, **OpenNMS integration**, **Prometheus**, and **Grafana**.

## Project Structure

```text
smart-campus-nms/
├── backend/                  # Spring Boot 3.5.x REST API & protocol engine
├── frontend/                 # React + Vite + Tailwind + Recharts UI
├── database/                 # MySQL schema & seed scripts
├── infra/                    # Prometheus, Grafana & lab simulator configs
├── docs/                     # Architecture, UML, API, and setup docs
├── docker-compose.yml        # MySQL, Prometheus, Grafana stack
├── .env.example              # Environment configuration template
└── README.md
```

## Quick Start (Phase 1 Baseline)

1. Copy `.env.example` to `.env` and update secrets before production/Ubuntu deployment.
2. Infrastructure services (Ubuntu / Docker):
   ```bash
   docker compose up -d mysql prometheus grafana
   ```
3. Backend (`backend/`):
   ```bash
   mvn spring-boot:run
   ```
4. Frontend (`frontend/`):
   ```bash
   npm install
   npm run dev
   ```
