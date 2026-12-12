# JobTracker Hands-On Developer & Learning Guide

A step-by-step study handbook to help you understand **JobTracker** inside and out—how every layer works, why each engineering decision was made, how to explain it in interviews, and how to practice extending it yourself.

---

## Suggested Study Plan

| Session | Focus | Goal |
| --- | --- | --- |
| **Module 1** | Database Schema & Entities | Understand all 7 tables, Flyway migrations, JPA relationships, and indexes |
| **Module 2** | Security, JWT & Token Refresh | Trace registration, login, filter chain, refresh rotation, and Axios 401 retry |
| **Module 3** | CRUD Modules & User Isolation | Master the Controller → Service → Mapper → Repository pattern and IDOR prevention |
| **Module 4** | Dashboard & Analytics | Understand real-time aggregations, conversion math, and Recharts integration |
| **Module 5** | Testing, Docker & CI | Understand H2 + Flyway tests, multi-stage Docker builds, Nginx proxy, and GitHub Actions |
| **Hands-On Labs** | Practice Exercises | Build 4 real extensions yourself on a separate Git branch |

Before doing any coding exercises, create a safe practice branch so `main` stays clean:

```powershell
git checkout -b practice/hands-on
```

---

## Module 1: Database Design & JPA Layer

### Files to Read (in order)
1. `backend/src/main/resources/db/migration/V1__init_schema.sql`
2. `docs/er-diagram.md`
3. `backend/src/main/resources/application.yml` and `application-dev.yml`
4. `backend/src/main/java/com/jobtracker/entity/BaseEntity.java`
5. `backend/src/main/java/com/jobtracker/entity/User.java`
6. `backend/src/main/java/com/jobtracker/entity/JobApplication.java`
7. `backend/src/main/java/com/jobtracker/entity/Interview.java`
8. `backend/src/main/java/com/jobtracker/entity/Goal.java`
9. `backend/src/main/java/com/jobtracker/entity/FollowUp.java`
10. `backend/src/main/java/com/jobtracker/entity/ActivityLog.java`
11. `backend/src/main/java/com/jobtracker/entity/RefreshToken.java`

### Key Concepts to Understand

- **Flyway + `ddl-auto: validate`:**
  - Flyway owns schema creation (`V1__init_schema.sql`).
  - Hibernate only *validates* that JPA `@Entity` mappings match the database (`ddl-auto: validate`), preventing accidental schema changes in production.
- **Deletion rules (`CASCADE` vs `SET NULL`):**
  - Deleting a `JobApplication` cascades to its `interviews` and `follow_ups` (`ON DELETE CASCADE` in SQL + `cascade = CascadeType.ALL, orphanRemoval = true` in `JobApplication`).
  - `activity_logs.application_id` uses `ON DELETE SET NULL` so historical activity descriptions remain intact even after an application is deleted (`ActivityLogRepository.clearApplicationReference` clears the JPA FK before deletion).
- **Constraints & Indexes:**
  - `users.email` has a unique constraint (`uk_users_email`).
  - `goals` has a composite unique constraint (`uk_goals_user_period_start`) on `(user_id, period_type, start_date)` so a user cannot accidentally create duplicate weekly/monthly goals for the same start date.
  - Composite indexes like `idx_applications_user_status` and `idx_follow_ups_user_completed_date` speed up user-scoped filtering.
- **`open-in-view: false` (`application.yml`):**
  - Disables OSIV so database connections are released as soon as `@Transactional` service methods finish.
  - Any association needed by DTO mappers must be fetched explicitly inside the transaction (e.g., `JOIN FETCH i.application` in `InterviewRepository` and `FollowUpRepository`).

### Checkpoint Questions
- Why does `JobApplication` use `FetchType.LAZY` on `@ManyToOne User`?
- What happens if you rename a column in `JobApplication.java` without adding a Flyway migration?

---

## Module 2: Authentication, JWT & Security

### Files to Read (in order)
1. `backend/src/main/java/com/jobtracker/config/SecurityConfig.java`
2. `backend/src/main/java/com/jobtracker/security/JwtService.java`
3. `backend/src/main/java/com/jobtracker/security/JwtAuthenticationFilter.java`
4. `backend/src/main/java/com/jobtracker/security/CustomUserDetails.java` & `CustomUserDetailsService.java`
5. `backend/src/main/java/com/jobtracker/util/TokenHashUtil.java` & `SecurityUtils.java`
6. `backend/src/main/java/com/jobtracker/service/AuthService.java`
7. `backend/src/main/java/com/jobtracker/controller/AuthController.java`
8. `frontend/src/services/api.ts`
9. `frontend/src/context/AuthContext.tsx`
10. `frontend/src/components/ProtectedRoute.tsx`

### Request Lifecycle Walkthrough

```text
1. Register / Login
   Client ──POST /api/v1/auth/login──▶ AuthController ──▶ AuthService
   - Normalizes email (trim + lowercase)
   - Verifies BCrypt hash via AuthenticationManager
   - Generates short-lived JWT access token (15 min default)
   - Generates random opaque refresh token, stores SHA-256 hash in refresh_tokens

2. Authenticated API Request
   Client (Authorization: Bearer <jwt>)
     ──▶ JwtAuthenticationFilter
           - Parses & validates JWT signature + expiry
           - Loads CustomUserDetails from DB and checks userDetails.isEnabled()
           - Populates SecurityContextHolder
     ──▶ Controller calls SecurityUtils.getCurrentUserId()

3. Token Refresh & Reuse Detection
   Client ──POST /api/v1/auth/refresh──▶ AuthService.refresh()
   - Hashes incoming refresh token with SHA-256 and looks it up
   - If already revoked: potential token theft! Revokes ALL active tokens for that user
   - If expired: marks revoked and throws 401
   - Otherwise: marks old token revoked and issues a fresh access + refresh token pair
```

### Frontend Auth Bridge (`api.ts`)
- Look at `activeRefreshPromise` in `frontend/src/services/api.ts`:
  - When a dashboard page fires 3 requests simultaneously and all receive `401`, only **one** `/auth/refresh` request is sent; the other 2 wait on the same `activeRefreshPromise` and retry with the new access token.
  - Note `AUTH_SKIP_REFRESH_PATHS` prevents infinite retry loops on `/auth/login`, `/auth/register`, `/auth/refresh`, and `/auth/logout`.

### Checkpoint Questions
- Why do we store `SHA-256(refreshToken)` in the database instead of the raw refresh token?
- Why does `AuthService.refresh` use `@Transactional(noRollbackFor = UnauthorizedException.class)`? *(Hint: if it rolled back on exception, revoking all compromised tokens on reuse detection would be undone!)*

---

## Module 3: Backend & Frontend Feature Architecture

### Backend Pattern (No Logic in Controllers)
Every feature follows the exact same clean separation:

```text
HTTP Request
   │
   ▼
Controller (com.jobtracker.controller.*)
   │  - Extracts path/query params and @Valid DTO
   │  - Gets current user ID via SecurityUtils.getCurrentUserId()
   ▼
Service (com.jobtracker.service.*)
   │  - Enforces ownership & business rules
   │  - Uses @Transactional / @Transactional(readOnly = true)
   │  - Records audit events via ActivityLogService
   ▼
Mapper (com.jobtracker.mapper.*) + Repository (com.jobtracker.repository.*)
   │  - Converts entities <-> DTOs
   │  - Runs user-scoped SQL/JPQL queries
```

### Files to Compare Side by Side
- **Applications:** `JobApplicationController` → `JobApplicationService` → `ApplicationMapper` → `JobApplicationRepository` → `PagedResponse<ApplicationResponse>`
- **Interviews:** `InterviewController` → `InterviewService` → `InterviewMapper` → `InterviewRepository`
- **Goals & Follow-ups:** `GoalController` / `FollowUpController` → `GoalService` / `FollowUpService`
- **Global Errors:** `GlobalExceptionHandler.java` maps `ResourceNotFoundException` (`404`), `ConflictException` (`409`), `BadRequestException` (`400`), `MethodArgumentNotValidException` (`400` with `fieldErrors`), and `UnauthorizedException` (`401`) into a uniform `ApiErrorResponse`.

### How User-Data Isolation Works
- Every single-record lookup uses `findByIdAndUserId(id, userId)` instead of `findById(id)`.
- Creating child records (`Interview`, `FollowUp`) calls `jobApplicationService.findOwnedApplication(userId, request.applicationId())` first, preventing a user from attaching an interview or follow-up to someone else's application ID.
- Unauthorized lookups return `404 Not Found` so attackers cannot enumerate valid record IDs owned by other users.

### Frontend Pattern
- **Types (`frontend/src/types/*`):** Exact TypeScript mirrors of backend response/request records.
- **Services (`frontend/src/services/*`):** Thin Axios wrappers returning typed `Promise<T>`.
- **Reusable UI (`frontend/src/components/*`):**
  - `ApplicationForm.tsx` shared between `AddApplicationPage` and `EditApplicationPage`.
  - `InterviewFormModal.tsx` and `FollowUpFormModal.tsx` shared between standalone pages (`/interviews`, `/follow-ups`) and `ApplicationDetailsPage`.
  - `ConfirmDialog.tsx`, `Alert.tsx`, `EmptyState.tsx`, `LoadingSpinner.tsx`, `PageHeader.tsx`.
- **Safe External Links (`getSafeHttpUrl` in `utils/applicationLabels.ts`):** Parses `jobUrl` and `meetingLink` with `new URL(...)` and only allows `http:` or `https:` protocols before rendering `<a href>`, blocking `javascript:` XSS links.

---

## Module 4: Dashboard & Analytics

### Files to Read
1. `backend/src/main/java/com/jobtracker/service/DashboardService.java`
2. `backend/src/main/java/com/jobtracker/service/AnalyticsService.java`
3. `frontend/src/pages/DashboardPage.tsx`
4. `frontend/src/pages/AnalyticsPage.tsx`

### What to Notice
- **Zero hardcoded stats:** Every card and chart in `DashboardPage` and `AnalyticsPage` is computed from live database records.
- **Continuous 6-month window (`DashboardService`):** Builds a 6-month `YearMonth` list ending at the current UTC month and fills missing months with `0` so charts never skip empty months.
- **Conversion rates (`AnalyticsService`):**
  - An application counts as reaching interviews if its status is `INTERVIEW` or `OFFER`, *or* if it has at least one linked `Interview` record (so applications rejected *after* an interview still count in interview conversion!).
  - Division by zero is guarded (`denominator <= 0` returns `0.0`).
  - Company and source buckets normalize casing (`toLowerCase(Locale.ROOT)`) while preserving display labels, and blank sources are grouped as `"Unspecified"`.

---

## Module 5: Testing, Docker & CI/CD

### Files to Read
1. `backend/src/test/resources/application-test.yml`
2. `backend/src/test/java/com/jobtracker/controller/AuthControllerIntegrationTest.java`
3. `backend/src/test/java/com/jobtracker/controller/JobApplicationControllerIntegrationTest.java`
4. `backend/src/test/java/com/jobtracker/controller/SecurityAuthorizationIntegrationTest.java`
5. `backend/src/test/java/com/jobtracker/service/AnalyticsServiceUnitTest.java`
6. `backend/Dockerfile`, `frontend/Dockerfile`, `frontend/nginx.conf`, `docker-compose.yml`
7. `.github/workflows/ci.yml`

### What to Notice
- **Unit tests (`*UnitTest`):** Use `@ExtendWith(MockitoExtension.class)` with mocked repositories to test pure business rules fast without booting Spring.
- **Integration tests (`*IntegrationTest`):** Use `@SpringBootTest` + `MockMvc` + H2 in MySQL compatibility mode (`MODE=MySQL;DATABASE_TO_LOWER=TRUE`) with Flyway enabled (`V1__init_schema.sql` runs on test startup).
- **Production Nginx (`frontend/nginx.conf`):**
  - Serves `dist/` static files with `try_files $uri $uri/ /index.html;` so refreshing deep React Router URLs like `/applications/12` doesn't return `404`.
  - Proxies `/api/` to `http://backend:8080`, eliminating cross-origin issues inside Docker Compose.

---

## Hands-On Labs (Learn by Building)

Complete these 4 labs on your `practice/hands-on` branch to build true muscle memory:

### Lab 1: Break & Fix Drill (30 mins)
1. In `JobApplicationService.java`, temporarily replace `findByIdAndUserId(applicationId, userId)` with `findById(applicationId)`.
2. Run `.\mvnw.cmd test` in `backend/` and observe which tests catch the security regression.
3. Restore it and verify all 48 tests pass again.

### Lab 2: Add a `priority` Field to Applications (`LOW`, `MEDIUM`, `HIGH`)
1. Create a new migration: `backend/src/main/resources/db/migration/V2__add_application_priority.sql`:
   ```sql
   ALTER TABLE applications
       ADD COLUMN priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM';
   ```
2. Add `ApplicationPriority` enum in `entity/enums/`, add the field to `JobApplication.java`, `ApplicationRequest.java`, `ApplicationResponse.java`, and `ApplicationMapper.java`.
3. Update `frontend/src/types/application.ts`, `ApplicationForm.tsx`, and `ApplicationsPage.tsx` to display and edit priority.
4. Add assertions in `JobApplicationControllerIntegrationTest.java` and run `.\mvnw.cmd test` + `npm run lint`.

### Lab 3: Implement CSV Export (`GET /api/v1/applications/export`)
1. Add a method in `JobApplicationService` that fetches all of the current user's applications and formats them as CSV (`companyName,jobTitle,status,applicationDate,location,source`), escaping quotes/commas properly.
2. Expose `@GetMapping(value = "/export", produces = "text/csv")` in `JobApplicationController`.
3. Add an **Export CSV** button on `ApplicationsPage.tsx` that fetches the blob via Axios (so the JWT `Authorization` header is attached!) and triggers a browser file download.
4. Write an integration test verifying user isolation (User B's export never contains User A's applications).

### Lab 4: Implement Change Password (`POST /api/v1/auth/change-password`)
1. Create `ChangePasswordRequest(String currentPassword, String newPassword)` with Bean Validation.
2. In `AuthService`, verify `passwordEncoder.matches(currentPassword, user.getPasswordHash())` (throw `UnauthorizedException` or `BadRequestException` if wrong), encode and save the new password, and revoke all existing refresh tokens for that user.
3. Add a **Change Password** form card inside `frontend/src/pages/SettingsPage.tsx`.
4. Test both valid password change and wrong current password in `AuthControllerIntegrationTest`.

---

## Interview Q&A Cheat Sheet

Use these concise talking points when walking an interviewer through **JobTracker**:

1. **"Walk me through the architecture."**
   > It's a layered Spring Boot 3 REST API (Controllers → Services → Mappers → Spring Data JPA Repositories → MySQL 8 with Flyway) paired with a React 18 + TypeScript + Tailwind SPA. Controllers stay thin, services own transactions and business rules, and DTOs isolate the API contract from JPA entities.
2. **"How do you secure authentication and sessions?"**
   > Stateless short-lived JWT access tokens (`Authorization: Bearer`) paired with opaque refresh tokens stored as SHA-256 hashes in MySQL. Refresh tokens rotate on every use, and if a previously rotated token is replayed, the server revokes all active refresh tokens for that user.
3. **"How do you ensure one user can't access another user's applications or interviews?"**
   > Every protected endpoint derives `userId` from the authenticated JWT principal (`SecurityUtils.getCurrentUserId()`), never from a request body or query param, and every repository lookup scopes by `userId` (`findByIdAndUserId`). Cross-user attempts return `404` without leaking record existence.
4. **"How does the frontend handle expired JWTs smoothly?"**
   > An Axios response interceptor catches `401` responses, acquires a single-flight refresh promise (`activeRefreshPromise`) so concurrent requests only trigger one `/auth/refresh` call, updates token storage, and replays the failed requests transparently.
5. **"How are dashboard and analytics metrics kept accurate?"**
   > All summary counts, 6-month trends, conversion rates, company distributions, and source breakdowns are computed dynamically from database records, with explicit zero-division guards and date-range validation.
6. **"How do you test the backend without requiring a live MySQL instance in CI?"**
   > Unit tests mock dependencies with JUnit 5 + Mockito, while integration tests run `@SpringBootTest` + `MockMvc` against an in-memory H2 database configured in MySQL compatibility mode (`MODE=MySQL`), executing the exact Flyway migrations (`V1__init_schema.sql`) on startup.
