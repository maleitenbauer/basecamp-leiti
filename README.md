# Basecamp

Private, self-hosted life-management hub (modular monolith). See
[private-hub-project-context.md](private-hub-project-context.md) for goals and architecture decisions.

- `api/` — Spring Boot (Kotlin), Spring Modulith, JPA, PostgreSQL
- `web/` — SvelteKit static SPA, Tailwind, PWA
- `docker-compose.yml` — `postgres`, `api`, `web`

## Quick start on Windows

Needs Windows 10/11 with `winget` (App Installer). In PowerShell, from the repo root:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\setup-windows.ps1   # once: JDK 21, Node, pnpm, PostgreSQL 17, DB, Gradle wrapper, web deps
powershell -ExecutionPolicy Bypass -File scripts\run-dev.ps1         # starts API + web, waits for /api/ping, opens the browser
```

Control the services individually (each runs in its own window):

```powershell
scripts\dev.ps1 api restart     # or: web restart | all restart
scripts\dev.ps1 web stop        # start | stop | restart | status
scripts\dev.ps1 all status
```

To check the backend is up: <http://localhost:8080/api/ping> and <http://localhost:8080/actuator/health>
(`run-dev.ps1` waits for `/api/ping` before it opens the browser).

Local dev uses a native PostgreSQL service (superuser `postgres`/`postgres`, app DB and user `basecamp`/`basecamp`,
localhost only). Docker is only needed for the production deploy.

## Prerequisites (manual / Linux / macOS)

JDK 21, Node 20+ (22 recommended), pnpm, Docker.

## Local development (Docker Postgres)

```bash
cp .env.example .env
docker compose up -d postgres        # database on localhost:5432

cd api && ./gradlew bootRun          # API on :8080
cd web && pnpm install && pnpm dev   # web on :5173, proxies /api to :8080
```

Generate the typed API client (api must be running): `cd web && pnpm api:generate`.

Module boundaries are verified by `ModularityTests` (`./gradlew test`).

## Authentication & security

- Login: username + password (bcrypt), `POST /api/auth/login`. The session lives in Postgres (Spring Session JDBC)
  and is referenced by an `HttpOnly`, `Secure`, `SameSite=Lax` cookie. 90 days sliding idle timeout, 180 days
  absolute cookie lifetime. No tokens in JavaScript.
- CSRF: state-changing requests must send the `X-XSRF-TOKEN` header (value of the `XSRF-TOKEN` cookie);
  `web/src/lib/api/http.ts` does this.
- 5 wrong passwords lock an account for 15 minutes. Session ids are rotated on login.
- Roles `ADMIN` / `USER`; `/api/admin/**` is admin only. Modules get the caller via `CurrentUserProvider`
  (`core`) and should scope their data by user id.
- No public sign-up. The first admin comes from `BASECAMP_ADMIN_USER` / `BASECAMP_ADMIN_PASSWORD` while the
  user table is empty; locally `scripts\dev.ps1` uses `admin` / `dev-admin-password`.
- Not done yet: passkeys, per-IP rate limiting, personal access tokens for scripts.

## Modules and submodules

Every module can have submodules, and every submodule has pages (tabs): `Gaming > Counter-Strike 2 > Improvement`.

- Navigation is built from `web/src/modules/registry.ts` (module -> submodules -> pages).
- Add a submodule: add an entry to the registry, create routes under `web/src/routes/<module>/<submodule>/`
  (a `+layout.svelte` using `SubmoduleShell` gives it the breadcrumb and tabs), and put its code in
  `web/src/modules/<module>/<submodule>/`.
- Backend: one Java/Kotlin sub-package per submodule (`gaming.cs2`), tables in the module's schema (`gaming`) prefixed with
  the submodule (`cs2_...`), endpoints under `/api/<module>/<submodule>/...`. Scope every row by user id via
  `CurrentUserProvider` and look records up by `id` **and** `userId`.
- The frontend module id/URL and the backend package/schema/API path don't have to match. `Lifestyle` (frontend, id
  `lifestyle`) is backed by the `logbook` Kotlin package, `logbook.*` schema and `/api/logbook/...` endpoints — renaming
  the nav didn't touch the database, since a live schema rename on data that already exists is real production risk
  for a cosmetic change. Prefer keeping them aligned for a brand-new module; only split them like this for a rename.

## Map images (CS2 matches)

The match list uses generated map art (original, in the app's colours). Real map images belong to Valve, so none are
bundled. To use your own, put PNGs in `web/static/maps/` named after the map without its prefix, e.g. `mirage.png`,
`dust2.png`, `inferno.png`; they are picked up automatically (and cached lazily, not precached, by the PWA).

## Third-party data

The Shopping List's "Import common groceries" action seeds a user's autocomplete pool from a bundled list at
`api/src/main/resources/data/common-groceries.txt`. See `api/src/main/resources/data/NOTICE.md` for its source
and license (Apache 2.0).

## CS2 2D demo analysis

Gaming → Counter-Strike 2 → Analysis: upload a `.dem`, see kill/death positions. A third top-level toolchain,
`analysis-parser/` (Go), compiled by `api/Dockerfile` into a binary the API shells out to — only exists once
deployed via Docker, not in local dev. See [docs/cs2-analysis.md](docs/cs2-analysis.md) for the full picture:
why this architecture, what v1 does and doesn't do, how to test the parser locally, and which parts of its
Go API were not independently verified against source.

## Lifestyle > Fitness

A calorie goal, a meal log with your own food library (optionally filled from Open Food Facts), and workout plans you
run at the gym with a timer, a rest timer, motivation messages and automatic finish. See [docs/fitness.md](docs/fitness.md).

## Lifestyle > Routine

Daily and weekly routines (timed or just checked off) with a configurable daily reminder of what is still open.
See [docs/routine.md](docs/routine.md).

## Music > Piano

Sight-reading practice — a note appears on the staff, you name it by tapping a key, typing the letter or playing it on a
MIDI keyboard — weighted towards the notes you miss. A daily challenge that, once passed, ticks off a routine of your
choice. Treble/bass/both, ledger lines, sharps and flats, English or German note names. See [docs/piano.md](docs/piano.md).

## Home dashboard

The home page shows an overall "done today" bar and a tile per module (routines, todos, calories, shopping, CS2
practice), which you can drag into order and hide; the layout is saved to your account. A new module gets a tile by
adding one `*.widget.ts` file. See [docs/dashboard.md](docs/dashboard.md). The dashboard and the report greet you with
warm, rotating messages.

## Weekly report

`/report` summarises a week (Monday to Sunday) across routines, todos, nutrition and CS2 practice, with per-day bars,
highlights and an overall score. A module joins by implementing one backend `WeeklyReportContributor`; the page needs
no change. See [docs/weekly-report.md](docs/weekly-report.md).
