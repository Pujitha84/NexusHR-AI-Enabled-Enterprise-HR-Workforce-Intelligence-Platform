# NexusHR – AI-Enabled Enterprise HR & Workforce Intelligence Platform

A Java full-stack HR platform that covers the employee lifecycle: onboarding, attendance, leave, payroll, performance, skills and workforce insights. HR admins, managers and employees each get their own workspace.

**Stack:** Java 21 · Spring Boot 3 · Spring Security · Spring Data JPA · Flyway · PostgreSQL · Redis · React + TypeScript (Vite) · Docker · Kubernetes · GitHub Actions · Prometheus + Grafana

> Live demo: _add your deployed https link here_ · Demo video: _add link here_

## Demo logins

When the app runs with `DEMO_DATA=true` it loads sample data and shows these accounts on the login page (password `Demo@2026`, or whatever `DEMO_PASSWORD` is):

| Role | Email | What you can try |
|---|---|---|
| HR administrator | `hr@nexushr.demo` | Everything: employees, payroll run, insights, audit log |
| Manager | `manager@nexushr.demo` | Team dashboard, leave approvals, goals and reviews for the team |
| Employee | `employee@nexushr.demo` | Biometric check-in, leave balance, payslips, goals, 360 feedback |

These logins are shared, so they cannot delete anything and nobody can change their passwords. They stop working when `DEMO_DATA` is `false`. Your own HR login (`HR_EMAIL`) has no such limits.

## Features

| ID | Capability | What is built |
|---|---|---|
| F-01 | Employee lifecycle | Add/edit/offboard employees, onboarding and offboarding workflows with approval steps, document upload; **HR creates employee and manager logins**, which are blocked as soon as someone is offboarded |
| F-02 | Attendance and leave | HR attendance register; employees check in/out through a **simulated biometric scan**; leave requests with approval; **leave balance** (24 days a year, checked on every request) |
| F-03 | Payroll | Manual payroll records plus an **automated monthly run**: loss of pay from absences, PF, professional tax and income tax slabs; detailed, printable payslips (Save as PDF) |
| F-04 | Performance | Reviews and ratings, **goals with progress**, **360-degree feedback** (anonymous), scorecards with rating trend |
| F-05 | AI workforce insights | Explainable **attrition risk** with an accuracy check, **skill gap analysis** per department and person, **engagement score** (0–100) |
| F-06 | Dashboards | HR admin dashboard with charts and audit log; **manager team dashboard**; employee dashboard; CSV/Excel/PDF exports |
| F-07 | Notifications | In-app notifications pushed in **real time** (Server-Sent Events), daily reminders, announcements, simulated email and SMS (written to the log) |

The "AI" is rule-based and fully explainable (each score lists its reasons). It needs no paid API key, so judges can run it anywhere.

**Attrition accuracy:** 83.6% on 500 labelled sample employees (`AttritionAccuracyTest`, also shown on the AI Insights page). The sample is synthetic, made by `tools/attrition_sample.py`. Always guessing "stays" would score 78.4%, and the rules catch 41% of the people who leave, so treat this as a sanity check and not as proof on real employees.

## Run it

### Option 1: Docker (easiest)

```bash
docker compose up --build
```

Open http://localhost:8080. With monitoring: `docker compose --profile monitoring up --build` (Grafana on :3000, Prometheus on :9090).

### Option 2: Run the parts yourself

You need JDK 21, Node 22 and PostgreSQL with an empty database called `nexushr`.

```bash
# Backend (terminal 1)
cd demo
export DB_PASSWORD=your-postgres-password
export HR_EMAIL=admin@example.com HR_PASSWORD='Admin@12345'   # your HR login
export DEMO_DATA=true                                           # optional sample data
./mvnw spring-boot:run

# Frontend (terminal 2)
cd frontend
npm install
npm run dev        # http://localhost:5173, proxies /api to port 8080
```

On Windows PowerShell use `$env:DB_PASSWORD="..."` instead of `export`.

### Settings (environment variables)

| Variable | Purpose | Default |
|---|---|---|
| `DB_PASSWORD` | Database password (required) | – |
| `DB_USERNAME`, `DB_HOST`, `DB_PORT`, `DB_NAME` | Database connection | `postgres`, `localhost`, `5432`, `nexushr` |
| `HR_EMAIL`, `HR_PASSWORD` | First HR admin account | – |
| `JWT_SECRET` | Signing key for API tokens, 32+ characters | random on each start |
| `COOKIE_SECURE` | Set `true` when served over HTTPS | `false` |
| `DEMO_DATA`, `DEMO_PASSWORD` | Sample data and demo logins | `false`, `Demo@2026` |
| `SPRING_PROFILES_ACTIVE` | Set to `redis` to keep sessions in Redis (needed for more than one instance) | – |
| `SPRING_DATA_REDIS_HOST`, `_PORT`, `_PASSWORD` | Redis connection, with the `redis` profile | `localhost`, `6379`, – |
| `SHOW_SQL` | Set `true` to log every SQL query | `false` |
| `HR_RESET_PASSWORD` | Set `true` once to reset a forgotten HR password to `HR_PASSWORD` | `false` |
| `PORT` | Server port | `8080` |

No secrets are stored in the repository.

### Logins and passwords

HR opens **Employee logins**, picks an employee and gets a temporary password to pass on. The person has to choose their own password at first sign-in. HR can also reset a password, change the role, or switch a login off. Everyone can change their own password from the top bar.

### Database changes

Flyway runs the scripts in `demo/src/main/resources/db/migration` at start-up, and Hibernate only checks that the tables match. To change a table, add the next `V<number>__description.sql`; never edit a script that has already run. A database created before Flyway was added is upgraded in place.

## Architecture

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the diagram and design choices.

```
React (Vite)  ──HTTPS──▶  Spring Boot  ──JPA──▶  PostgreSQL
 HR / Manager /            filters: rate limit → JWT → audit
 Employee workspaces       controllers → services → repositories
        ▲                  SSE stream ───────────────┐
        └──────────── live notifications ◀───────────┘
```

## Security

- Session login for the web app (HttpOnly, SameSite cookie) and **JWT access + refresh tokens** for API clients (`/api/auth/token`, `/api/auth/refresh`; refresh tokens are rotated)
- Role-based access control: `HR`, `MANAGER`, `EMPLOYEE`, enforced in `SecurityConfig` and again inside controllers (employees only reach their own data, managers only their team)
- The session ID changes at login. Offboarding, a password change or a reset ends all sessions and tokens at once
- BCrypt password hashing, bean validation and explicit input checks, JPA parameterised queries (no string-built SQL)
- Per-IP **rate limiting** (stricter on login endpoints) and security headers including a Content-Security-Policy
- **Audit log** of every change and of payroll/document reads (who, what, when, IP, result); request bodies are never stored
- Anonymous 360 feedback: reviewer identity is never returned by any endpoint

Notes on scope: CSRF tokens are not used; the session cookie is `SameSite=Lax` and the API takes JSON only. Data is not encrypted at the application level; use an encrypted database volume or managed Postgres for encryption at rest.

## Observability

- `/actuator/health` (with liveness/readiness probes) is public; `/actuator/prometheus` needs an HR login
- Grafana dashboard in `monitoring/grafana/dashboards` (request rate, latency, errors, JVM, DB pool)
- Audit trail in the database, viewable on the Admin Dashboard

## Testing

```bash
cd demo && ./mvnw test        # needs PostgreSQL; covers payroll, scoring, logins and security
cd frontend && npm run lint && npm run build
k6 run -e EMAIL=hr@nexushr.demo -e PASSWORD=Demo@2026 loadtest/k6-smoke.js   # load test
```

CI (`.github/workflows/ci.yml`) runs backend tests against Postgres and Redis, lints and builds the frontend, builds the Docker image, and offers a manual OWASP ZAP scan.

## Deployment

Docker image from the `Dockerfile` (multi-stage). Kubernetes manifests with rolling updates, probes and an HPA are in `k8s/`; a free-tier Render blueprint is in `render.yaml`. Steps: [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

## Project structure

```
NexusHR/
├── demo/                    Spring Boot backend (package com.hr_nexus)
│   └── src/main/java/com/hr_nexus/
│       ├── auth/ security/  logins, sessions, JWT, rate limiting
│       ├── employee/ workflows/ documents/ ops/   lifecycle
│       ├── attendance/ leave/                     attendance and leave balance
│       ├── payroll/                               payroll, calculator, payslips
│       ├── performance/ skills/ insights/         reviews, goals, 360, scoring
│       ├── selfservice/                           employee and manager APIs
│       ├── notification/                          in-app, SSE, reminders
│       ├── audit/  demo/                          audit trail, sample data
├── frontend/src/            React app (HR app, portal/, dashboard/, ...)
├── k8s/  monitoring/  loadtest/  tools/  docs/  .github/workflows/
├── docker-compose.yml  Dockerfile  render.yaml
```

## Known limitations and future work

- Single Spring Boot application (modular monolith), not separate microservices
- Email and SMS are simulated (log output); plug in an SMTP/SMS provider in `NotificationPublisher`
- Tax and PF rules are simplified for illustration and must be reviewed before real payroll use
- Sessions are shared through Redis, but rate limits, used refresh tokens and live notification streams are kept per instance. With several instances, limits are looser, some notifications arrive with the 30-second refresh, and daily reminders are sent once per instance
- A forgotten password is reset by HR, because email is simulated
- Ideas: SSO, mobile app, Helm chart
