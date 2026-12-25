# NexusHR architecture

```
                         ┌──────────────────────────────────────────────┐
  Browser                │                Spring Boot app               │
 ┌──────────────┐  HTTPS │  Filters (in order)                          │
 │ React + Vite │───────▶│  1. RateLimitFilter  per-IP limits           │
 │              │        │  2. JwtAuthFilter    Bearer tokens (API)     │
 │ HR app       │        │  3. Session / Basic  web login               │
 │ Portal       │◀──SSE──│  4. AccountStatus, DemoGuard, AuditFilter    │
 │ (manager,    │        │                                              │
 │  employee)   │        │  Controllers ──▶ Services ──▶ Repositories   │
 └──────────────┘        │   /api/employees      PayslipService         │
                         │   /api/me             ScorecardService       │──▶ PostgreSQL
                         │   /api/manager        WorkforceInsights      │
                         │   /api/payroll        LeaveBalanceService    │
                         │   /api/insights       NotificationPublisher  │
                         │   /api/notifications  NotificationStream     │
                         │                                              │
                         │  Actuator: /actuator/health, /prometheus     │──▶ Prometheus ─▶ Grafana
                         └──────────────────────────────────────────────┘
```

## Design choices

- **One deployable.** The React build is copied into Spring Boot's static folder by the Dockerfile, so the app, the API and the UI share one origin (no CORS, simple cookies).
- **Roles decide the workspace.** HR gets the admin app; managers and employees get the portal. The backend enforces the same rules, so hiding a button is never the only protection.
- **Manager team = same department.** Simple and predictable; a `managerId` column can replace it later.
- **Server-Sent Events for real time.** Notifications only flow one way, SSE works through normal proxies and reconnects by itself. The page also polls every 30 seconds as a fallback.
- **Explainable scores.** Attrition, engagement and skill gaps are plain functions (`AttritionScorer`, `EngagementScorer`, `SkillGapAnalyzer`, `PayrollCalculator`) with unit tests and no hidden state.
- **Account checked on every call.** `AccountStatusFilter` reads the login from the database, so offboarding, a reset or a password change takes effect at once, for sessions and tokens alike.
- **Sessions in memory or Redis.** One instance needs nothing extra. The `redis` profile shares sessions between instances (Docker Compose and Kubernetes use it).
- **Flyway owns the schema.** Hibernate only validates it.
- **Audit by filter.** One filter records every change, so new endpoints are covered automatically.

## Data model (main tables)

`employees`, `app_users` (login, role, linked employee), `attendance`, `leave_requests`, `payroll`, `salary_structures`, `performance_reviews`, `performance_goals`, `feedback_360`, `employee_skills`, `skill_requirements`, `notifications`, `onboarding_workflows`, `workflow_approvals`, `employee_documents`, `ops_records`, `audit_logs`.
