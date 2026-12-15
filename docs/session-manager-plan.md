# Session Manager — Plan

Status: in progress — database-backed login/logout works; registration, admin approval, CSRF, and session management are next.
Last updated: 2026-12-15
Scope: Spring Boot API in `apps/api`; Astro integration in `apps/web` comes later.

## 1. Product goal

- Email/password login with server-side sessions.
- Self-registration with admin approval.
- Role-based access control (`ADMIN`, `USER`). Basic roles only — no granular permissions, no OAuth/OIDC.
- Session listing and revocation.

The Astro frontend will use the API, but the first implementation is **API only**.

## 2. Current state (2026-12-15)

Implemented:

- MariaDB via Docker Compose (`apps/api/compose.yaml`), db/user/password `bigsite` on port 3306.
- Application schema in `src/main/resources/schema.sql`, applied by `spring.sql.init.mode=always`.
- Spring Session JDBC (`spring.session.jdbc.initialize-schema=always`) — server-side sessions with a `SESSION` cookie; logout invalidates the session.
- `users` table + `UserEntity` + `UserRepository` (`findByUsername`, `findByEmail`).
- BCrypt password hashing.
- `POST /api/v1/auth/login` via `AuthenticationManager` + `CustomUserDetailsService` (loads by **username**).
- `POST /api/v1/auth/logout` (session invalidate).
- `GET /api/v1/auth/` smoke endpoint.
- `DefaultUserInitializer`: on first boot, creates an `admin` user with a random password and logs it once.
- Security rules: `/api/v1/auth/**` public, `GET /api/v1/public/**` public, `/api/v1/admin/**` → `ADMIN`, everything else authenticated.
- Tests: `contextLoads` only.

Not yet done:

- Registration endpoint (DTO and `findByEmail` exist; the controller method is commented out).
- CSRF (currently disabled).
- `GET /api/v1/auth/me`.
- Session listing/revocation.
- Admin user endpoints.
- Login by email (today it's username).

## 3. Decisions

| Area | Decision |
|---|---|
| JVM language | Java 27; Kotlin plugin kept — may be used later |
| Framework | Spring Boot 4.1.2, Gradle (Kotlin DSL), group `com.ratdotraw`, artifact `BigSite` |
| Persistence | Spring Data JDBC |
| Schema | `schema.sql` + `spring.sql.init.mode=always`; Flyway is a future option |
| Database | MariaDB via Docker Compose; env overrides `MARIADB_ROOT_PASSWORD`, `MARIADB_DATABASE`, `MARIADB_USER`, `MARIADB_PASSWORD` |
| Auth | Username + password, BCrypt |
| Sessions | Spring Session JDBC, HttpOnly `SESSION` cookie |
| Bootstrap admin | `DefaultUserInitializer`; password from env var if set, otherwise random + logged once |
| Authorization | Single `role` column: `ADMIN` / `USER` (no roles/user_roles tables) |
| CSRF | Planned: cookie-backed `XSRF-TOKEN` / `X-XSRF-TOKEN` (currently disabled) |

## 4. Architecture

Current layout (package-by-feature direction, `auth` first):

```text
com.ratdotraw.BigSite
  BigSiteApplication
  auth/
    AuthController
    config/   SecurityConfig, DefaultUserInitializer
    dto/      AuthDtos (request records)
    entity/   UserEntity
    repositories/ UserRepository
    services/ CustomUserDetailsService, AuthService (empty stub)
```

Planned additions: `session/` (list/revoke), `user/` admin endpoints, `common/` error handling.

Runtime shape:

```text
Browser → Spring Boot API (:8080) → MariaDB (:3306)
Astro (:4321) integrates later, likely same-origin /api proxy.
```

## 5. Database

### `users` (schema.sql)

| Column | Type | Notes |
|---|---|---|
| `id` | BIGINT | PK; `UUID.randomUUID().getMostSignificantBits()` |
| `email` | VARCHAR(255) | Unique, normalized to lowercase/trimmed |
| `username` | VARCHAR(255) | Unique, nullable |
| `password_hash` | VARCHAR(255) | BCrypt |
| `role` | VARCHAR(32) | `USER` by default; `ADMIN` for bootstrap |
| `created_at` | TIMESTAMP | Default `CURRENT_DATE()` |
| `enabled` | BOOLEAN | Default true |

### Spring Session

Spring Session owns its `SPRING_SESSION` / `SPRING_SESSION_ATTRIBUTES` tables and applies its schema on startup. Timeout is unset (Spring default: 30 minutes idle); consider setting `spring.session.timeout` explicitly.

### Account lifecycle (planned)

```text
register → PENDING-ish (disabled or pending flag, cannot log in)
admin approves → enabled + USER
admin disables → all sessions revoked
admin enables → re-enabled
```

Role/status changes must revoke active sessions, because Spring Security caches authorities in the session.

## 6. Auth and session design

### Current

- `httpBasic` for auth; CSRF disabled; `/api/v1/auth/**` is permitAll.
- Login: `LoginRequest(email, password)` → `AuthenticationManager` → session.
- Logout: `HttpSession.invalidate()`.
- Bootstrap admin: created only when `admin` username doesn't exist; random password logged once (no env vars yet).

### Planned

- Cookie-based session flow with CSRF (`XSRF-TOKEN` cookie, `X-XSRF-TOKEN` header); CSRF on login and registration to avoid login CSRF.
- `GET /api/v1/auth/csrf` and `GET /api/v1/auth/me`.
- Login identifier: email (via `findByEmail`), generic `401 INVALID_CREDENTIALS` for unknown user / wrong password / disabled account.
- Session management: list by principal name, revoke one (own or admin), revoke all on disable/role change, revoke after transaction commit.
- JSON `401`/`403` handlers.
- Bootstrap admin reads `APP_BOOTSTRAP_ADMIN_EMAIL` / `APP_BOOTSTRAP_ADMIN_PASSWORD` when set; falls back to random password logged once.

## 7. API surface

Base path: `/api/v1`.

### Current

| Method | Path | Status |
|---|---|---|
| `GET` | `/auth/` | Working (hello world) |
| `POST` | `/auth/login` | Working (username + password) |
| `POST` | `/auth/logout` | Working (invalidates session) |

### Planned

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/auth/csrf` | Obtain CSRF token |
| `POST` | `/auth/register` | Create a pending account (`201`, `409` on duplicate email) |
| `GET` | `/auth/me` | Current user summary, role, enabled |
| `GET` | `/me/sessions` | List current user's sessions |
| `DELETE` | `/me/sessions/{sessionId}` | Revoke one of the current user's sessions |
| `GET` | `/admin/users` | Paginated user list |
| `POST` | `/admin/users/{id}/approve` | Pending → active, assign `USER` |
| `POST` | `/admin/users/{id}/disable` / `enable` | Toggle + revoke sessions |
| `PUT` | `/admin/users/{id}/role` | Replace role, revoke sessions |
| `GET` / `DELETE` | `/admin/users/{id}/sessions` | List / revoke all for another user |

Conventions: DTOs at the boundary, never serialize entities; validation on request DTOs; `ProblemDetail` errors; no password hashes or session internals leaked.

## 8. Milestones

### Milestone 1 — Foundation ✅

- MariaDB via Docker Compose, datasource configured, schema.sql applied.
- Spring Session JDBC schema on startup.
- Gradle wrapper 9.9.2.

### Milestone 2 — User domain ✅ (mostly)

- `UserEntity`, `UserRepository`, BCrypt encoder.
- Bootstrap admin initializer.
- `RegisterRequest`/`LoginRequest` DTOs (register not wired yet).
- Gap: no service layer yet (`AuthService` is an empty stub); tests are `contextLoads` only.

### Milestone 3 — Authentication and sessions 🔶

- [x] Login via `AuthenticationManager`.
- [x] Logout (session invalidate).
- [x] Security filter chain with role rules.
- [ ] CSRF (`XSRF-TOKEN` cookie-backed).
- [ ] `GET /auth/me`.
- [ ] JSON 401/403 handlers.
- [ ] Session listing and revocation.

### Milestone 4 — Registration, approval, and authorization

- [ ] `POST /auth/register` (pending/disabled account, duplicate email → 409).
- [ ] Block login for non-enabled users.
- [ ] Admin user list/detail.
- [ ] Approve/disable/enable + role change, revoke sessions.
- [ ] Ownership checks for `/me` resources.
- [ ] End-to-end lifecycle tests.

### Milestone 5 — Documentation and polish

- [x] Root README with dev instructions.
- [ ] Document environment variables.
- [ ] Curl examples for the main flows.
- [ ] Review logs for password/token leakage.

### Later

- Astro login + SSR admin middleware, rate limiting, password reset, Testcontainers.

### Far future (probably never, kept as options)

- Granular permissions.
- Email verification.

## 9. Cleanup backlog

- Kotlin plugin and Kotlin deps are unused but intentional — keep them; add Kotlin sources when actually needed.
- Login loads by username but `LoginRequest` carries email — pick one (email is the plan's choice).
- `AuthController.login` prints the password to stdout via `System.out.println` — debug leftover, remove.
- `AuthService` is an empty stub — fill it or delete it.
- `/api/v1/auth/**` permitAll is broad — narrow to `/auth/login`, `/auth/register`, `/auth/csrf` once cookie auth lands.
- Bootstrap admin logs a plaintext password when no env var is set — acceptable for dev; set the env var in production.
- `spring.session.timeout` unset (30 min default) — set explicitly.
- Unused `org.apache.catalina.User` import in `DefaultUserInitializer`.
- `spring.session.jdbc.table-name=SESSIONS` comment in `application.properties` — decide or drop.

## 10. History

- **2026-11-28** — Initial commit (`d9e21a3`).
- **2026-11-29** — Gradle wrapper 9.9.2 (`ec0e282`).
- **2026-11-30** — Migrate to MariaDB; compose.yaml image fix (`b4457d5`, `a84139c`).
- **2026-12-15** — Database-backed auth: users table, login/logout, BCrypt, bootstrap admin (`2c0e02c`); root README (`35af074`).

## Next session

**Milestone 3 remainder + Milestone 4.** Order that unblocks the most:

1. Wire `POST /auth/register` (disabled/pending account, duplicate email → 409).
2. Add CSRF (cookie-backed) and re-enable it for state-changing requests.
3. Add `GET /auth/me`.
4. Session list/revoke endpoints.
5. Admin approve/disable/enable with session revocation.