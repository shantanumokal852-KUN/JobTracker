# Deployment & Local Development Guide

## 1. Environment Configuration

Copy `.env.example` to `.env` in the repository root and replace all placeholder passwords and `JWT_SECRET` before running:

```bash
cp .env.example .env
```

Generate a strong Base64 256-bit+ `JWT_SECRET`:

```bash
openssl rand -base64 48
```

Never commit `.env` or real credentials to Git.

---

## 2. Local Development (Without Docker for App)

### Prerequisites
- Java 21
- Node.js 20+ and npm
- MySQL 8.x running locally

### Database
Ensure MySQL is running and create the database/user matching `.env`:

```sql
CREATE DATABASE IF NOT EXISTS jobtracker CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'jobtracker_user'@'localhost' IDENTIFIED BY 'change_me_strong_password';
GRANT ALL PRIVILEGES ON jobtracker.* TO 'jobtracker_user'@'localhost';
FLUSH PRIVILEGES;
```

Flyway (`backend/src/main/resources/db/migration/V1__init_schema.sql`) runs automatically when the backend starts.

### Backend (`http://localhost:8080`)

```bash
cd backend
./mvnw spring-boot:run
```

On Windows PowerShell:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

### Frontend (`http://localhost:5173`)

```bash
cd frontend
npm install
npm run dev
```

Vite proxies `/api` requests to `http://localhost:8080` automatically (`frontend/vite.config.ts`).

---

## 3. Docker Compose Deployment (Full Stack)

### Build and Start Services

From the repository root (with `.env` populated):

```bash
docker compose up -d --build
```

Services started:
- **mysql** (`mysql:8.0`): Persistent volume `mysql_data`, UTF-8 (`utf8mb4`), exposed on `${DB_PORT:-3306}`.
- **backend** (`backend/Dockerfile`): Multi-stage Maven + Eclipse Temurin 21 JRE Alpine build running with `SPRING_PROFILES_ACTIVE=prod`, exposed on `${SERVER_PORT:-8080}`.
- **frontend** (`frontend/Dockerfile` + `frontend/nginx.conf`): Multi-stage Node 20 build served by Nginx 1.27 Alpine on `${FRONTEND_PORT:-3000}`, proxying `/api/` to `backend:8080` and handling SPA fallback routing.

### Verify Health

- Frontend: `http://localhost:3000`
- Backend health check: `http://localhost:8080/api/v1/health`

```bash
docker compose ps
docker compose logs -f backend
```

### Stop Services

```bash
docker compose down
```

To also remove the database volume (destroys stored data):

```bash
docker compose down -v
```

---

## 4. Production Build Verification (Manual)

Backend JAR:

```bash
cd backend
./mvnw clean package
java -jar target/jobtracker-backend-0.1.0-SNAPSHOT.jar --spring.profiles.active=prod
```

Frontend static bundle:

```bash
cd frontend
npm ci
npm run lint
npm run build
```

Generated static files are output to `frontend/dist/`.
