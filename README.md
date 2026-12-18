# TaskFlow — Task Scheduler & Job Runner Platform

A production-style Java Full Stack **Task Scheduler & Job Runner Platform** built with Spring Boot, Thymeleaf, Quartz, and MySQL. It provides secure role-based access, cron scheduling, real execution tracking, logs, templates, dependencies, notifications, and a modern SaaS dashboard.

## Tech Stack
- **Backend:** Java 17, Spring Boot 3, Spring MVC, Spring Security, Spring Data JPA, Hibernate, Quartz Scheduler, Maven
- **Database:** MySQL 8 (default) / H2 (demo profile)
- **Frontend:** Thymeleaf, HTML5, CSS3, JavaScript, Bootstrap 5, Chart.js, Font Awesome
- **Testing:** JUnit 5, Spring Boot Test, Mockito (available)

## Features
- Secure authentication with BCrypt password hashing and role-based authorization (ADMIN / OPERATOR / VIEWER)
- Job CRUD (create, edit, delete, pause/resume, manual run)
- Real Quartz cron scheduling (5-field cron supported; Quartz 6/7-field also accepted)
- Job execution engine with safe predefined task handlers:
  - Database backup simulation
  - Email notification simulation
  - Data synchronization simulation
  - Report generation
  - API health-check task
  - Custom Java safe handler
- Execution history, execution details, retry, cancellation
- Job logs with filtering and per-execution log download
- Job templates, dependency management (cycle detection), notifications, analytics, calendar view
- REST API endpoints for jobs/executions/logs/templates/notifications
- Responsive premium dashboard UI with live Chart.js charts

## Project Structure
```text
src/main/java/com/scheduler/
  config/        # Security, Quartz, app config, seed data
  controller/    # MVC + REST controllers
  model/         # JPA entities
  repository/    # Spring Data repositories
  service/       # Business logic, scheduling, execution
  util/          # Enums, cron/validation helpers
src/main/resources/
  templates/     # Thymeleaf pages
  static/css     # Styles
  static/js      # Frontend JS
  application.properties
```

## Prerequisites
- Java 17+ (JDK)
- Maven 3.9+ (or use your IDE Maven support)
- MySQL 8+ (for default mode)

## 1) MySQL Setup (Default Mode)
1. Start MySQL server.
2. Create a database user/password or use your local root account.
3. Create the database (optional — the app can create it if permitted):

```sql
CREATE DATABASE task_scheduler_db;
```

4. Configure credentials using environment variables (recommended) or edit `src/main/resources/application.properties`.

**Environment variables (Windows PowerShell):**
```powershell
$env:DB_URL="jdbc:mysql://localhost:3306/task_scheduler_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_password"
```

**Environment variables (macOS/Linux):**
```bash
export DB_URL="jdbc:mysql://localhost:3306/task_scheduler_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
export DB_USERNAME="root"
export DB_PASSWORD="your_password"
```

> The app uses `spring.jpa.hibernate.ddl-auto=update` to auto-create/update tables.

## 2) Run in VS Code (Recommended)
1. Open the folder `TSJB platform` in VS Code.
2. Install extensions: **Extension Pack for Java** and **Spring Boot Extension Pack**.
3. Make sure JDK 17 is selected (Ctrl+Shift+P → `Java: Configure Java Runtime`).
4. Run using one of the commands below from the project root terminal.

### Run with MySQL (default)
```powershell
mvn spring-boot:run
```

### Run with H2 (quick demo, no MySQL needed)
```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=h2"
```

Then open: **http://localhost:8080**

## 3) Build & Test
```powershell
mvn clean test
```

Build jar:
```powershell
mvn clean package
java -jar target/task-scheduler-platform-1.0.0.jar
```

## Demo Login Credentials (Seeded on first run)
| Role | Email | Password |
|---|---|---|
| Admin | admin@scheduler.com | Admin@123 |
| Operator | operator@scheduler.com | Operator@123 |
| Viewer | viewer@scheduler.com | Viewer@123 |

> These are development/demo credentials only. Change or disable seeding for real deployments (`app.seed.enabled=false`).

## REST API (Examples)
- `GET /api/jobs` — list jobs
- `POST /api/jobs` — create job (JSON)
- `POST /api/jobs/{id}/run` — run a job
- `DELETE /api/jobs/{id}` — delete job
- `GET /api/executions` — list executions
- `GET /api/logs?executionId=1` — list logs
- `GET /api/templates` — list templates
- `GET /api/notifications` — list notifications
- Dashboard data: `GET /api/dashboard/stats`, `GET /api/dashboard/charts`

## Security Notes
- Passwords are stored as BCrypt hashes (never plain text).
- Role-based route protection is enforced in Spring Security.
- Job execution uses predefined safe task handlers (no arbitrary shell command execution).
- DB/mail credentials should be supplied via environment variables.

## Notes / Troubleshooting
- If port 8080 is busy, set `server.port=8081` in `application.properties` or run with `-Dspring-boot.run.arguments=--server.port=8081`.
- If MySQL connection fails, verify MySQL is running and credentials/env vars are correct.
- Quartz schedules are synchronized on startup from the `jobs` table.
