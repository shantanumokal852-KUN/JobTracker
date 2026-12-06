# JobTracker

A full-stack Job Application Management System designed to help job seekers organize applications, schedule and review interviews, analyze conversion metrics, and stay consistent with weekly/monthly goals and follow-up reminders.

Built with **Java 21**, **Spring Boot 3**, **Spring Security + JWT**, **MySQL 8**, **Flyway**, **React 18**, **TypeScript**, **Vite**, **Tailwind CSS**, and **Recharts**.

---

## Features

- **Authentication & User Isolation:** Registration, login, logout, BCrypt password hashing, stateless JWT access tokens, rotating hashed refresh tokens with reuse detection, and strict per-user data isolation.
- **Application Pipeline:** Full CRUD, search by company or job title, status filtering (`SAVED`, `APPLIED`, `ASSESSMENT`, `INTERVIEW`, `OFFER`, `REJECTED`, `WITHDRAWN`), date sorting, pagination, quick inline status updates, and detailed role view.
- **Interview Management:** Schedule, edit, and delete interview rounds (`PHONE_SCREEN`, `TECHNICAL`, `BEHAVIORAL`, `SYSTEM_DESIGN`, `HR`, `FINAL`, `OTHER`), filter `Upcoming` vs. `Completed & Past`, store meeting links and notes, and track outcomes (`PENDING`, `PASSED`, `FAILED`, `RESCHEDULED`, `CANCELLED`).
- **Dashboard:** Real-time summary cards, application status distribution chart, 6-month application/interview activity chart, interview outcome trends chart, recent applications, upcoming interviews, recent activity log, and quick actions.
- **Analytics:** Date-filtered metrics for interview conversion rate, offer conversion rate, rejection rate, monthly trends, top companies, and job source breakdown.
- **Goals & Follow-ups:** Weekly and monthly application targets with live progress bars, plus follow-up reminders with overdue alerts and one-click completion.
- **Responsive Light & Dark UI:** Practical productivity layout with light theme by default, optional dark mode, responsive sidebar navigation, and clear loading, empty, and validation states.

---

## Technology Stack

| Layer | Technologies |
| --- | --- |
| **Backend** | Java 21, Spring Boot 3.5.16, Spring Security, JJWT 0.12.6, Spring Data JPA, Hibernate, Bean Validation, Flyway, Maven |
| **Database** | MySQL 8.x (H2 in MySQL mode for automated integration tests) |
| **Frontend** | React 18, TypeScript, Vite, React Router, Axios, Tailwind CSS, Recharts, Lucide React |
| **Testing & CI** | JUnit 5, Mockito, Spring MockMvc, GitHub Actions |
| **Deployment** | Docker, Docker Compose, Nginx |

---

## Architecture Diagram

```mermaid
flowchart LR
    Browser["Browser (React 18 + TypeScript + Tailwind + Recharts)"]
    Nginx["Nginx / Vite Dev Proxy (/api -> backend)"]
    Security["Spring Security + JWT Filter"]
    Controllers["REST Controllers (/api/v1/*)"]
    Services["Service Layer + Mappers"]
    Repos["Spring Data JPA Repositories"]
    Flyway["Flyway Migrations (V1__init_schema.sql)"]
    MySQL[("MySQL 8 Database")]

    Browser -->|HTTP / JSON| Nginx
    Nginx --> Security
    Security --> Controllers
    Controllers --> Services
    Services --> Repos
    Repos --> MySQL
    Flyway -.->|Schema Versioning| MySQL
```

---

## Database ER Diagram

Full diagram source: [`docs/er-diagram.md`](docs/er-diagram.md)

```mermaid
erDiagram
    users ||--o{ refresh_tokens : "owns"
    users ||--o{ applications : "submits"
    users ||--o{ goals : "sets"
    users ||--o{ follow_ups : "tracks"
    users ||--o{ activity_logs : "generates"
    applications ||--o{ interviews : "schedules"
    applications ||--o{ follow_ups : "requires"
    applications ||--o{ activity_logs : "logs"
```

---

## Screenshots

Add application screenshots under `docs/screenshots/` to showcase the live UI:

| View | Description |
| --- | --- |
| Dashboard | Summary metrics, Recharts pipeline charts, recent applications, and upcoming interviews |
| Applications | Searchable, filterable, paginated application table with inline status controls |
| Application Details | Full role metadata, notes, linked interviews, and linked follow-ups |
| Analytics | Date-filtered conversion rates, monthly trends, company distribution, and source breakdown |
| Goals & Follow-ups | Weekly/monthly progress bars and overdue follow-up reminders |

---

## Project Structure

```text
jobtracker/
├── .github/workflows/ci.yml        # GitHub Actions backend + frontend CI
├── backend/                        # Spring Boot REST API
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/jobtracker/
│       │   ├── config/
│       │   ├── controller/
│       │   ├── dto/
│       │   ├── entity/
│       │   ├── exception/
│       │   ├── mapper/
│       │   ├── repository/
│       │   ├── security/
│       │   ├── service/
│       │   └── util/
│       ├── main/resources/
│       │   ├── application.yml
│       │   ├── application-dev.yml
│       │   ├── application-prod.yml
│       │   └── db/migration/V1__init_schema.sql
│       └── test/java/com/jobtracker/
├── frontend/                       # React + TypeScript + Vite SPA
│   ├── Dockerfile
│   ├── nginx.conf
│   ├── package.json
│   └── src/
│       ├── components/
│       ├── context/
│       ├── pages/
│       ├── services/
│       ├── types/
│       └── utils/
├── docs/
│   ├── deployment.md
│   ├── er-diagram.md
│   └── JobTracker.postman_collection.json
├── docker-compose.yml
├── .env.example
└── README.md
```

---

## Installation & Local Setup

### Prerequisites
- Java 21
- Node.js 20+ and npm
- MySQL 8.x (or Docker)

### 1. Configure Environment Variables

Copy `.env.example` to `.env` and fill in database credentials and a strong 256-bit+ Base64 `JWT_SECRET`:

```bash
cp .env.example .env
```

Key variables (see [`.env.example`](.env.example)):

| Variable | Purpose | Default / Example |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | Spring profile (`dev` or `prod`) | `dev` |
| `SERVER_PORT` | Backend HTTP port | `8080` |
| `FRONTEND_PORT` | Docker Nginx frontend port | `3000` |
| `DB_HOST` / `DB_PORT` / `DB_NAME` | MySQL connection target | `localhost` / `3306` / `jobtracker` |
| `DB_USERNAME` / `DB_PASSWORD` | MySQL application credentials | — |
| `MYSQL_ROOT_PASSWORD` | MySQL root password (Docker Compose) | — |
| `JWT_SECRET` | Base64 HMAC signing key (256-bit+) | — |
| `JWT_ACCESS_EXPIRATION_MS` | Access token TTL in ms | `900000` (15 min) |
| `JWT_REFRESH_EXPIRATION_MS` | Refresh token TTL in ms | `604800000` (7 days) |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed origins | `http://localhost:5173,http://localhost:3000` |
| `VITE_API_BASE_URL` | Frontend API base URL | `/api/v1` |

### 2. Run the Backend

```bash
cd backend
./mvnw spring-boot:run
```

On Windows PowerShell:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Flyway runs `V1__init_schema.sql` automatically on startup.

### 3. Run the Frontend

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`. Vite proxies `/api` requests to `http://localhost:8080`.

---

## API Documentation

Base URL: `/api/v1` (import [`docs/JobTracker.postman_collection.json`](docs/JobTracker.postman_collection.json) into Postman).  
All endpoints except `/health` and `/auth/{register,login,refresh,logout}` require `Authorization: Bearer <accessToken>`.

| Module | Method | Endpoint | Description |
| --- | --- | --- | --- |
| **Health** | `GET` | `/health` | Service health check |
| **Auth** | `POST` | `/auth/register` | Register a new user and issue tokens |
| **Auth** | `POST` | `/auth/login` | Authenticate user and issue tokens |
| **Auth** | `POST` | `/auth/refresh` | Rotate refresh token and issue new tokens |
| **Auth** | `POST` | `/auth/logout` | Revoke refresh token(s) |
| **Auth** | `GET` | `/auth/me` | Get authenticated user profile |
| **Applications** | `GET` | `/applications` | Paginated list (`status`, `search`, `page`, `size`, `sortDir`) |
| **Applications** | `GET` | `/applications/{id}` | Get application details |
| **Applications** | `POST` | `/applications` | Create application |
| **Applications** | `PUT` | `/applications/{id}` | Update application |
| **Applications** | `PATCH` | `/applications/{id}/status` | Update application status |
| **Applications** | `DELETE` | `/applications/{id}` | Delete application (cascades interviews & follow-ups) |
| **Interviews** | `GET` | `/interviews` | List interviews (`filter=all\|upcoming\|completed`, `applicationId`) |
| **Interviews** | `GET` | `/interviews/{id}` | Get interview details |
| **Interviews** | `POST` | `/interviews` | Schedule interview |
| **Interviews** | `PUT` | `/interviews/{id}` | Update interview |
| **Interviews** | `PATCH` | `/interviews/{id}/outcome` | Update interview outcome & notes |
| **Interviews** | `DELETE` | `/interviews/{id}` | Delete interview |
| **Dashboard** | `GET` | `/dashboard` | Summary cards, charts, recent apps, upcoming interviews, activity |
| **Analytics** | `GET` | `/analytics` | Conversion rates, trends, companies, sources (`startDate`, `endDate`) |
| **Goals** | `GET` | `/goals` | List weekly/monthly goals with completion counts |
| **Goals** | `GET` | `/goals/{id}` | Get goal details |
| **Goals** | `POST` | `/goals` | Create weekly or monthly goal |
| **Goals** | `PUT` | `/goals/{id}` | Update goal |
| **Goals** | `DELETE` | `/goals/{id}` | Delete goal |
| **Follow-ups** | `GET` | `/follow-ups` | List follow-ups (`filter=all\|overdue\|upcoming\|completed`, `applicationId`) |
| **Follow-ups** | `GET` | `/follow-ups/{id}` | Get follow-up details |
| **Follow-ups** | `POST` | `/follow-ups` | Schedule follow-up |
| **Follow-ups** | `PUT` | `/follow-ups/{id}` | Update follow-up |
| **Follow-ups** | `PATCH` | `/follow-ups/{id}/complete` | Mark follow-up completed or reopen |
| **Follow-ups** | `DELETE` | `/follow-ups/{id}` | Delete follow-up |

---

## Testing Instructions

### Backend (JUnit 5 + Mockito + Spring MockMvc on H2 test profile)

```bash
cd backend
./mvnw test
```

On Windows PowerShell:

```powershell
cd backend
.\mvnw.cmd test
```

### Frontend (TypeScript Check & Production Build)

```bash
cd frontend
npm run lint
npm run build
```

---

## Deployment Instructions (Docker Compose)

See [`docs/deployment.md`](docs/deployment.md) for full details.

1. Populate `.env` from `.env.example` with strong MySQL passwords and a Base64 256-bit+ `JWT_SECRET`.
2. Build and start the full stack:

   ```bash
   docker compose up -d --build
   ```

3. Access the application:
   - Frontend (Nginx): `http://localhost:3000`
   - Backend Health: `http://localhost:8080/api/v1/health`

4. Stop services:

   ```bash
   docker compose down
   ```
