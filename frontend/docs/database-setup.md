# MySQL Database Setup Guide (Phase 3)

## Option A: Docker Compose (Recommended for Local & Ubuntu Lab)

```bash
cp .env.example .env
docker compose up -d mysql
```

Docker automatically executes `database/schema.sql` on first initialization, creating all 6 tables (`admin_users`, `network_devices`, `device_metrics`, `network_alarms`, `device_events`, `audit_logs`).

## Option B: Native Ubuntu MySQL 8.0

```bash
sudo apt update && sudo apt install -y mysql-server
sudo mysql -e "CREATE DATABASE IF NOT EXISTS smart_campus_nms CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
sudo mysql -e "CREATE USER IF NOT EXISTS 'nms_user'@'localhost' IDENTIFIED BY 'change_me_strong_password';"
sudo mysql -e "GRANT ALL PRIVILEGES ON smart_campus_nms.* TO 'nms_user'@'localhost'; FLUSH PRIVILEGES;"
mysql -u nms_user -p smart_campus_nms < database/schema.sql
```

## Running Backend Against MySQL (`default` profile)

```bash
cd backend
./mvnw spring-boot:run
```

Hibernate runs with `spring.jpa.hibernate.ddl-auto=validate`, verifying at startup that all JPA entity mappings match the MySQL schema exactly.
