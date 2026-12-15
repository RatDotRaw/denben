# Denben

## What is this?

**Denben** is both the repo name and the business name: it's the website for my dad's electrician & handyman business, and while I'm at it, a nice little portfolio piece on GitHub.

It's a monorepo, still in early development, with two apps:

| App        | Stack                                                              | Port |
| :--------- | :----------------------------------------------------------------- | :--- |
| `apps/web` | Astro 7 + Tailwind CSS 4 — the business site                       | 4321 |
| `apps/api` | Spring Boot 4.1 + Java 27 + MariaDB (Spring Session, Data JDBC)    | 8080 |

The API's first goal is auth and admin — registration with admin approval, roles (`ADMIN`/`USER`), and session management (list/revoke). After that, functionality gets added slowly (a contact form next, then whatever's useful). Deployment isn't decided yet — most likely self-hosted.

## Tech stack & what it demonstrates

### `apps/web` — frontend

- **Astro 7** — static-site generation with content collections (Markdown/MDX)
- **Tailwind CSS 4** via the Vite plugin
- **@astrojs/sitemap** and **@astrojs/rss** integrations
- Custom local font provider (self-hosted woff fonts, no third-party font service)

### `apps/api` — backend

- **Java 27 / Spring Boot 4.1**, Gradle (Kotlin DSL) with toolchain
- **Spring Security** — custom `SecurityFilterChain`, URL-based authorization with roles (`ADMIN`, `USER`), `AuthenticationManager` with a custom `UserDetailsService`, BCrypt password hashing
- **Spring Session JDBC** — server-side sessions persisted in MariaDB (revocable, not just signed cookies)
- **Spring Data JDBC** + declarative schema init (`schema.sql`)
- **REST API design** — versioned `/api/v1` paths, request DTOs, session-based login/logout
- **MariaDB** in Docker Compose with a named volume and healthcheck

### Status

Early but working: the user domain and login/logout are implemented; registration with admin approval, session listing/revocation, and CSRF are in progress. The full plan, decisions, and milestones live in [`docs/session-manager-plan.md`](docs/session-manager-plan.md).

## Prerequisites

- **Node.js** ≥ 22.23.4 (for the web app)
- **JDK 27** (for the API — Gradle toolchain; the wrapper downloads Gradle itself)
- **Docker** with a Compose v2 plugin (for the MariaDB database)

## Running in development

### 1. Start the database

The API expects MariaDB on `localhost:3306` with database `bigsite` and user/password `bigsite`/`bigsite`. Start it with Docker Compose:

```sh
docker compose -f apps/api/compose.yaml up -d
```

Defaults are baked into `compose.yaml` and can be overridden via environment variables:

| Variable               | Default         |
| :--------------------- | :-------------- |
| `MARIADB_ROOT_PASSWORD` | `bigsite-root`  |
| `MARIADB_DATABASE`      | `bigsite`       |
| `MARIADB_USER`          | `bigsite`       |
| `MARIADB_PASSWORD`      | `bigsite`       |

The API applies its own schema (`apps/api/src/main/resources/schema.sql`) and the Spring Session tables automatically on startup (`spring.sql.init.mode=always`), so there is no manual migration step.

### 2. Start the API

```sh
cd apps/api
./gradlew bootRun
```

The API listens on `http://localhost:8080`.

### 3. Start the web app

```sh
cd apps/web
npm install   # first time only
npm run dev
```

The dev server is at <http://localhost:4321>. The Astro dev command also supports background mode, managed with `astro dev stop`, `astro dev status`, and `astro dev logs`.

## Other dev commands

| Command                    | Where       | Action                                        |
| :------------------------- | :---------- | :-------------------------------------------- |
| `./gradlew test`           | `apps/api`  | Run tests (needs MariaDB running)             |
| `./gradlew build`          | `apps/api`  | Build the jar → `build/libs/BigSite-0.0.1-SNAPSHOT.jar` |
| `npm run build`            | `apps/web`  | Production build → `./dist/`                  |
| `npm run preview`          | `apps/web`  | Serve the built site locally                  |
