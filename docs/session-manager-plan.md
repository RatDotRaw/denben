# Session Manager — Implementation Plan

Status: in progress — database and authentication endpoints complete  
Last updated: 2026-11-06  
Scope: Spring Boot API in `apps/api`; Astro integration in `apps/web` comes later.

## 1. Product goal

Build an API that provides:

- User registration with admin approval.
- Email/password login.
- Server-side authorization for admin areas.
- Role-based access control (`ADMIN`, `USER`).
- Session listing and revocation.
- A clean path to adding granular permissions and Google/OIDC login later.

The Astro frontend will use the API, but the first implementation is **API only**. No Astro files will be changed in the first slice.

## 2. Decisions

| Area | Decision |
|---|---|
| JVM language | Java |
| Framework | Spring Boot 4.1.2, Java 27 |
| Database now | SQLite file database |
| Database later | MariaDB |
| Migrations | Flyway |
| Persistence | Spring Data JPA / Hibernate |
| Authentication | Local email + password |
| Session mechanism | HttpOnly cookie backed by Spring Session JDBC |
| Registration | Self-registration, then admin approval |
| Account states | `PENDING`, `ACTIVE`, `DISABLED` |
| Authorization now | Roles: `ADMIN`, `USER` |
| Authorization later | Granular permissions (`users:read`, etc.) |
| Email verification | Schema field now, enforcement later |
| First admin | Environment bootstrap only |
| Session features | Login, logout, list active sessions, revoke |
| Frontend integration | Astro SSR admin routes + same-origin `/api` proxy later |
| Build cleanup | Remove unused Kotlin setup and `bigsite/` |

## 3. Non-goals for the first slice

- No Astro UI changes.
- No granular permission tables yet.
- No email sending or email-verification enforcement.
- No password reset flow.
- No OAuth/OIDC login yet.
- No rate limiting, CAPTCHA, or abuse protection yet.
- No MariaDB deployment or Testcontainers setup yet.
- No OpenAPI/Swagger generation unless it becomes useful.

## 4. Architecture

### Runtime shape

```text
Browser
  └── Astro (later)
        └── /api proxy ──> Spring Boot API
                              └── SQLite (dev)
                              └── MariaDB (later)
```

The API will be designed for same-origin access. In development, Astro's Vite server can proxy `/api` to `http://localhost:8080`. In production, a reverse proxy will route `/api` to Spring. This avoids CORS and keeps cookies and CSRF simple.

### Package direction

Prefer package-by-feature:

```text
com.ratdotraw.bigsite
  auth/          login, logout, registration, CSRF
  user/          user entity, repository, service, admin API
  security/      UserDetailsService, security configuration
  session/       session listing/revocation
  common/        error handling, pagination helpers
  config/        application/configuration classes
```

Keep controllers thin. Put transaction boundaries and business rules in services.

## 5. Database design

### Target tables

#### `users`

| Column | Type | Notes |
|---|---|---|
| `id` | UUID as text | Primary key |
| `email` | text | Normalized to lowercase/trimmed; unique |
| `password_hash` | text, nullable | Nullable to allow future OAuth-only accounts |
| `display_name` | text | Required |
| `status` | text | `PENDING`, `ACTIVE`, `DISABLED` |
| `approved_at` | timestamp, nullable | When an admin approved the account |
| `approved_by` | UUID as text, nullable | Self-reference to `users.id` |
| `email_verified_at` | timestamp, nullable | Recorded now; enforcement later |
| `last_login_at` | timestamp, nullable | Updated on successful login |
| `created_at` | timestamp | UTC |
| `updated_at` | timestamp | UTC |
| `version` | integer | Optimistic locking |

Indexes:

- Unique index on `email`.
- Index on `status` for admin filtering.

#### `roles`

| Column | Type | Notes |
|---|---|---|
| `name` | text | Primary key: `ADMIN`, `USER` |

Seed both roles in a migration. Do not seed an admin user.

#### `user_roles`

| Column | Type | Notes |
|---|---|---|
| `user_id` | UUID as text | FK to `users.id`, cascade delete |
| `role_name` | text | FK to `roles.name` |

Primary key: (`user_id`, `role_name`).

#### `SPRING_SESSION` and `SPRING_SESSION_ATTRIBUTES`

Spring Session JDBC tables. These are owned by Spring Session, not Flyway. The version bundled with Spring Boot ships an official SQLite schema, and Boot applies it automatically with:

```properties
spring.session.jdbc.initialize-schema=always
spring.session.jdbc.continue-on-error=true
```

`always` is required because the database is file-backed (not an embedded in-memory database). `continue-on-error` makes the idempotent re-run skip tables that already exist. Do not create these tables in a Flyway migration.

### SQLite configuration

- Database file: `data/app.db` (gitignored).
- Enable foreign keys per connection.
- Enable WAL mode and a busy timeout to reduce locking problems.
- Keep transactions short.
- Use UUID strings instead of auto-increment IDs because SQLite generated-key support is unreliable.
- Set `spring.jpa.hibernate.ddl-auto=none` initially. Try `validate` once the mappings are stable.
- Flyway owns the application schema; Spring Session owns its session tables.

### MariaDB migration path

- Keep migrations close to SQL-92 where practical.
- Avoid SQLite-specific DDL features.
- Use UUIDs as strings so IDs do not depend on database-generated values.
- When MariaDB is introduced, add a MariaDB-specific Flyway location and profile, then migrate data. Expect this to be a deliberate step, not a zero-cost switch.

### Account lifecycle

```text
register
  -> PENDING (no roles, cannot log in)

admin approves
  -> ACTIVE + USER role

admin disables
  -> DISABLED (all sessions revoked)

admin enables
  -> ACTIVE + USER role if no role is assigned
```

Admin role changes and account disabling must revoke that user's active sessions, because Spring Security caches authorities in the session.

## 6. Authentication and session design

### Login

- Login identifier: email.
- Password hashing: Argon2id through a delegating password encoder.
- Minimum password length: 12 characters.
- Return generic `401 INVALID_CREDENTIALS` for unknown email, wrong password, pending account, or disabled account. Log the real reason server-side.
- Update `last_login_at` on success.
- Use the user ID as the Spring Security principal name, not the email. This keeps session lookups stable if an email changes.

### Session cookie

- Cookie name: `SESSION`.
- `HttpOnly=true`.
- `SameSite=Lax`.
- `Secure=true` in production, configurable for local development.
- Path: `/`.
- Idle timeout: 120 minutes in the current configuration, configurable.

The cookie path must be `/`, not `/api`. Astro page requests will later need to send the cookie so the Astro server can forward it to the API for page-level checks.

### CSRF

- CSRF protection is enabled because authentication uses cookies.
- Use a cookie-backed token (`XSRF-TOKEN`) and require the `X-XSRF-TOKEN` header for state-changing requests.
- Provide `GET /api/v1/auth/csrf` so frontend clients can obtain a token.
- Require CSRF for login and registration as well, to avoid login CSRF.
- Distinguish API responses:
  - `401` for unauthenticated requests.
  - `403` for authenticated but forbidden requests.

### Bootstrap admin

On startup, if no admin exists, create one from:

```text
APP_BOOTSTRAP_ADMIN_EMAIL
APP_BOOTSTRAP_ADMIN_PASSWORD
```

Rules:

- Create only when no user with `ADMIN` exists.
- Mark the account `ACTIVE` and `email_verified_at` as set.
- Never log the password.
- Never commit real credentials.
- If the environment variables are absent, start normally without creating an admin.

### Session management

- List sessions by principal name using Spring Session's indexed repository.
- Return: session ID, creation time, last accessed time, expiry time, and whether it is the current session.
- Revoke one session only if it belongs to the current user (or the caller is an admin).
- Revoke all sessions when a user is disabled or their roles change.
- Perform session revocation after a successful transaction commit to avoid rolling back user changes while leaving sessions deleted.

## 7. API surface

Base path: `/api/v1`.

### Public

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/auth/csrf` | Obtain CSRF token |
| `POST` | `/auth/register` | Create a `PENDING` account |
| `POST` | `/auth/login` | Authenticate and create a session |

Registration request:

```json
{
  "email": "user@example.com",
  "displayName": "Example User",
  "password": "a-long-password"
}
```

Registration response: `201 Created` with a non-sensitive user summary. Duplicate email returns `409 Conflict`.

### Authenticated

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/auth/logout` | Invalidate the current session |
| `GET` | `/auth/me` | Current user summary, roles, status |
| `GET` | `/me` | Current user profile |
| `PATCH` | `/me` | Update display name (and later other safe fields) |
| `GET` | `/me/sessions` | List current user's sessions |
| `DELETE` | `/me/sessions/{sessionId}` | Revoke one of the current user's sessions |

### Admin

All routes require `ADMIN`.

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/admin/users` | Paginated user list; filter by status |
| `GET` | `/admin/users/{id}` | User detail |
| `POST` | `/admin/users/{id}/approve` | `PENDING` -> `ACTIVE`, assign `USER` |
| `POST` | `/admin/users/{id}/disable` | `ACTIVE` -> `DISABLED`, revoke sessions |
| `POST` | `/admin/users/{id}/enable` | `DISABLED` -> `ACTIVE` |
| `PUT` | `/admin/users/{id}/roles` | Replace roles, revoke sessions |
| `GET` | `/admin/users/{id}/sessions` | List another user's sessions |
| `DELETE` | `/admin/users/{id}/sessions` | Revoke all sessions for another user |

### Conventions

- DTOs at the boundary; never serialize JPA entities directly.
- Validation annotations on request DTOs.
- RFC 9457 `ProblemDetail` for errors.
- Pagination: `page`, `size`, and a whitelist of sortable fields.
- Default page size: 20; maximum: 100.
- 404 for missing resources; 409 for duplicate email or invalid state transitions.
- Do not expose password hashes, approval internals, or session identifiers outside the intended endpoint.

## 8. Roles and authorization

Initial roles:

- `ADMIN`: full admin API access, user approval, role changes, session revocation for any user.
- `USER`: own profile and own sessions only.

Implementation:

- Assign `ROLE_ADMIN` / `ROLE_USER` authorities from the database roles.
- URL rules protect `/api/v1/admin/**`.
- Service-level ownership checks protect `/me` resources.
- The bootstrap admin receives both `ADMIN` and `USER`.

When granular permissions are introduced later:

- Add `permissions` and `role_permissions`.
- Backfill existing roles.
- Switch checks from `hasRole(...)` to `hasAuthority(...)` where appropriate.
- Keep ownership checks in the service layer; permissions alone do not express "this record belongs to me."

## 9. Frontend integration plan (later)

Chosen approach: Astro SSR admin routes plus a same-origin `/api` proxy.

Flow for an admin page:

1. Browser requests `/admin/...` from Astro.
2. Astro server middleware calls `GET /api/v1/auth/me`, forwarding the user's `Cookie` header.
3. `401` -> redirect to login.
4. `403` -> render the forbidden page.
5. Success -> render the admin page.
6. The page calls the API; Spring enforces authorization again.

Important:

- Astro's page check is a UX gate, not the security boundary.
- Do not put sensitive data in static/prerendered page shells.
- Public pages can remain static/prerendered; only admin routes need on-demand rendering.
- The API session cookie must use path `/` so Astro can receive it.
- CSRF tokens must be forwarded or read from the `XSRF-TOKEN` cookie and sent as `X-XSRF-TOKEN`.

## 10. Milestones

### Milestone 1 — Foundation

- [ ] Remove Kotlin plugins/dependencies from `build.gradle.kts`. *(deferred by request)*
- [ ] Remove `bigsite/`. *(deferred by request)*
- [x] Add SQLite JDBC, Hibernate community dialects, Flyway.
- [x] Configure SQLite datasource, pragmas, and profiles.
- [x] Create `data/` handling and gitignore DB files.
- [x] Add Flyway migrations for users, roles, and user_roles.
- [x] Seed `ADMIN` and `USER` roles.
- [x] Configure JPA to leave schema management to Flyway.
- [x] Add a startup/integration test against a temporary SQLite database.
- [x] Verify the application boots against a clean SQLite database.

### Milestone 2 — User domain

- [x] Add `User`, `Role`, and `UserStatus`.
- [x] Add repository and service layer.
- [x] Add request/response DTOs and validation.
- [x] Add duplicate-email handling and normalized email storage.
- [ ] Add account status transitions and audit fields. *(partial: creation and `last_login_at` only; admin transitions are Milestone 4)*
- [x] Add repository/service tests.
- [x] Do not expose user controllers yet.

### Milestone 3 — Authentication and sessions

- [x] Configure Spring Security for cookie sessions.
- [x] Add login, logout, CSRF, and current-user endpoints.
- [x] Add Argon2id password encoder.
- [x] Add bootstrap admin from environment variables.
- [x] Configure session cookie settings and timeout.
- [x] Add JSON `401` and `403` handlers.
- [x] Add authentication tests.
- [ ] Add session listing and revocation endpoints.

### Milestone 4 — Registration, approval, and authorization

- [x] Add self-registration creating `PENDING` users.
- [x] Block login for non-`ACTIVE` users.
- [ ] Add admin user list/detail endpoints.
- [ ] Add approve, disable, enable, and role-change actions.
- [ ] Assign `USER` on approval.
- [ ] Revoke sessions on disable and role change.
- [ ] Add ownership checks for `/me` resources.
- [ ] Add end-to-end security tests for the full lifecycle.

### Milestone 5 — Documentation and polish

- [ ] Add README setup and run instructions.
- [ ] Document environment variables.
- [ ] Add curl examples for the main flows.
- [ ] Verify error responses and pagination.
- [ ] Review logs for password/token leakage.

### Later milestones

- [ ] Email verification tokens and email provider.
- [ ] Granular permissions.
- [ ] Astro login page and SSR admin middleware.
- [ ] Rate limiting and abuse protection.
- [ ] Password reset and password change.
- [ ] Google/OIDC login.
- [ ] MariaDB migration and Testcontainers.

## 11. Acceptance criteria for the first slice

- Fresh SQLite database is created and migrated by Flyway (application tables).
- Spring Session creates its own session tables on startup.
- JPA does not create or mutate the schema.
- `ADMIN` and `USER` roles exist.
- Bootstrap admin can be created from environment variables only when no admin exists.
- Self-registration creates a `PENDING` user.
- A pending user cannot log in.
- An admin can approve the user; approval sets `ACTIVE` and assigns `USER`.
- An approved user can log in and call `/auth/me`.
- A non-admin receives `403` on `/admin/**`.
- An admin can list users, filter by status, and view details.
- A user can list their sessions and revoke one.
- Disabling a user or changing their roles revokes their sessions.
- CSRF is required for state-changing requests.
- Errors use `ProblemDetail`.
- Tests cover the lifecycle, authorization, duplicate email, invalid credentials, and session revocation.

## 12. Risks and caveats

- **SQLite locking:** one writer at a time. Use short transactions and a busy timeout.
- **SQLite DDL:** table alterations are limited. Design the initial schema carefully.
- **Generated keys:** avoid auto-increment IDs; use UUID text IDs.
- **Spring Session schema:** Spring Session owns its tables and applies its shipped SQLite schema on startup. Keep the dependency version aligned with Spring Boot; do not add these tables to Flyway.
- **Hibernate dialect:** SQLite support comes from `hibernate-community-dialects`, not core Hibernate.
- **Type mapping:** verify UUID and timestamp mappings against SQLite before enabling `ddl-auto=validate`.
- **MariaDB later:** expect a separate migration path and data migration.
- **Role changes and cached authorities:** sessions must be revoked when roles or status change.
- **Email verification:** the field is recorded, but enforcement is deferred until email delivery exists.
- **Login CSRF:** require CSRF on login and registration.
- **Account enumeration:** return generic login failures.

## 13. Session log

### 2026-11-05 — Planning session

- Inspected `apps/api` and `apps/web`.
- Confirmed the API is a Spring Boot 4.1.2 / Java 27 app with JPA, Security, Session JDBC, Validation, and Actuator.
- Confirmed there is no database driver, migration tool, or datasource configuration yet.
- Decided on SQLite now, MariaDB later.
- Decided on local email/password auth with Spring Session cookies.
- Decided on self-registration plus admin approval.
- Decided on roles-only authorization now, permissions later.
- Decided on API-only first; Astro SSR admin routes and same-origin proxy later.
- Decided to remove unused Kotlin setup and `bigsite/`.
- No code changes made in the planning session.

### 2026-11-05 — Database foundation

- Added `sqlite-jdbc`, `hibernate-community-dialects`, and `spring-boot-starter-flyway`.
  - Spring Boot 4 requires the Flyway starter; `flyway-core` alone is not auto-configured.
- Configured the SQLite datasource with `foreign_keys=on`, WAL, a busy timeout, and UTC JDBC handling.
- Set `ddl-auto=none`; Flyway owns the application schema.
- Added `V1__create_users_and_roles.sql` (`users`, `roles`, `user_roles`, seeded roles).
- Uses Spring Session's built-in SQLite schema instead of a custom migration:
  - `spring.session.jdbc.initialize-schema=always`
  - `spring.session.jdbc.continue-on-error=true`
  - `spring.session.timeout=120m`
- Added `data/.gitkeep` and ignored SQLite database/WAL files.
- Added `DatabaseMigrationTests` covering migrations, seeded roles, tables, FK enforcement, status constraint, and email uniqueness.
- Verified a clean boot creates and migrates `data/app.db`, and that a second boot succeeds.
- Left the Kotlin/`bigsite` cleanup deferred for a later session.

### 2026-11-06 — Authentication endpoints

- Added `User`, `Role`, and `UserStatus` entities mapped to the existing `users` / `user_roles` schema.
  - UUID text IDs, `Instant` timestamps, optimistic-lock `version`, eager role collection.
- Added `UserRepository` and `AuthService` (register, record login, current user, bootstrap admin).
- Added `AppUserDetailsService`; the Spring Security principal name is the user ID.
- Configured Spring Security:
  - Cookie-backed CSRF (`XSRF-TOKEN` / `X-XSRF-TOKEN`).
  - Explicit `SecurityContextRepository` save on login.
  - JSON `401` / `403` responses.
  - Stateless-by-default authorization: only `/auth/csrf`, `/auth/register`, `/auth/login`, and `/error` are public.
- Added `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `POST /api/v1/auth/logout`, `GET /api/v1/auth/csrf`, and `GET /api/v1/auth/me`.
- Added Argon2id via `Argon2PasswordEncoder`; added `bcprov-jdk18on` because Spring Security does not bundle Argon2.
- Added bootstrap admin from `APP_BOOTSTRAP_ADMIN_EMAIL` / `APP_BOOTSTRAP_ADMIN_PASSWORD`.
- Added RFC 9457 `ProblemDetail` handling for validation errors, duplicate email, and invalid credentials.
- Added `AuthFlowTests` covering CSRF, registration, duplicate email, pending-login rejection, approval + login + `/auth/me` + logout, wrong password, missing CSRF, and unauthenticated access.
- Verified a real boot with the bootstrap admin and exercised the full flow with curl.

Note for future tests: Spring Security's MockMvc `csrf()` postprocessor rewrites the shared `CsrfFilter` token repository, which breaks later assertions about the cookie-backed token. Drive CSRF through `GET /api/v1/auth/csrf` instead.

### Next session

Continue with **Milestone 4 — admin approval and authorization**. The login/registration slice works; the next useful step is admin endpoints for listing pending users, approving them (assign `USER`), and disabling accounts. Session listing/revocation can follow.
