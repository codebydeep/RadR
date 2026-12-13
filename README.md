# RadR

Application layout: [project structure](docs/project-structure.md). Backend services and the API gateway live in `backend/`; frontend code lives in `frontend/`. The Maven build in `backend/pom.xml` includes all Java backend modules.

Java 21 / Spring Boot backend with a Vite, React, TypeScript and shadcn/ui frontend for saving job opportunities, checking profile matches and tracking applications.

**Primary flow: create an account and paste one company careers board link.** Personal profile, company, role and job forms are not required. Core API, Careers Service and Notification Service run as independent applications, with separate Core and email-queue databases. See [the architecture and operations guide](docs/architecture.md) for service boundaries, supported feeds, failure behavior and local development.

Start the complete stack:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Initialize-LocalEnvironment.ps1
docker compose up -d --build
```

Open `http://localhost:3000`. Local notification emails appear in `http://localhost:8025`; they are not sent to a real inbox by Mailpit.

## Frontend

With the backend running on port 8080, open a second terminal:

```powershell
cd frontend
npm.cmd ci
npm.cmd run dev
```

Open `http://localhost:5173`. Create an account to use the dashboard. The Vite development proxy forwards `/api` to the backend, preserving session cookies and CSRF protection without CORS configuration. Set `API_PROXY_TARGET` if your backend uses another address.

The frontend includes signup/login/logout, session restoration, a dashboard with actual account data, search and status filters, paginated opportunities, job creation/editing/deletion, application status updates, eligibility checks, upcoming deadlines, profile editing and reminder preferences. Dialogs use Radix-backed shadcn components with keyboard and focus handling. Layouts adapt to mobile screens. No sample jobs are injected into the account.

The paste flow reflects the current backend: a labeled-text parser with manual review, rather than AI extraction. The bell opens deadlines; browser push is not enabled. Email preferences do not by themselves configure SMTP delivery.

```powershell
cd frontend
npm.cmd run build
npm.cmd test
```

`npm` can be used instead of `npm.cmd` outside restricted PowerShell environments. For the full Docker stack, `docker compose up --build` also serves the frontend at `http://localhost:3000`, using Nginx to proxy API requests to Spring Boot. `vite preview` previews static output only; use the development server or Docker stack for API-connected use.

## Run locally

Install Java 21 and Maven 3.9+, then run:

```powershell
mvn -f backend/pom.xml clean package
java -jar backend/job-service/target/job-service-0.1.0.jar
```

The Core API runs at `http://localhost:8080`. Running this JAR alone does not start Careers or Notification Service. See the architecture guide for their JAR commands and environment variables, or use the full Compose stack above. Core's standalone development database defaults to persistent H2 under `data/`. Health: `GET /actuator/health`. Tests use separate in-memory databases.

For MySQL and a local email inbox:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Initialize-LocalEnvironment.ps1
docker compose up --build
```

Read reminder emails at `http://localhost:8025`. Mailpit captures local email; it does not deliver to real inboxes. Set SMTP_HOST, SMTP_PORT, SMTP_USERNAME, SMTP_PASSWORD, SMTP_AUTH, SMTP_TLS and MAIL_FROM for a real SMTP service. Set REMINDERS_ENABLED=true to enable the minute-based scheduler.

To smoke-test the running Docker stack from PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/Test-Local.ps1
# Also verify actual reminder delivery to Mailpit (waits up to 90 seconds):
powershell -ExecutionPolicy Bypass -File scripts/Test-Local.ps1 -CheckEmail
```

This creates or signs into the local-only `tester@radr.local` account with password `RadR-local-test-123!`, sets its test profile, verifies the job lifecycle, and removes the temporary test job. The account remains available for manual testing. These credentials are for local development only. Stop the stack with `docker compose stop`; restart it with `docker compose up -d`. MySQL data persists in the named volume.

## Authentication and frontend contract

Session cookies authenticate requests. Passwords use BCrypt. Requests that change state require CSRF protection, including signup/login/logout. A future React client should use a same-origin reverse proxy and `credentials: 'include'`.

1. `GET /api/auth/csrf`, retain cookies and read `token` and `headerName` from the response.
2. Include that header and token on every POST/PUT/PATCH/DELETE.
3. `POST /api/auth/signup` or `/api/auth/login` with `{"email":"you@example.com","password":"at-least-10-characters"}`.
4. `POST /api/auth/logout` ends the session.

PowerShell example:

```powershell
$base = 'http://localhost:8080'
$csrf = Invoke-RestMethod "$base/api/auth/csrf" -SessionVariable radrSession
$headers = @{ 'X-XSRF-TOKEN' = $csrf.token }
Invoke-RestMethod "$base/api/auth/signup" -Method Post -WebSession $radrSession -Headers $headers -ContentType 'application/json' -Body '{"email":"you@example.com","password":"my-local-password-123"}'
Invoke-RestMethod "$base/api/jobs" -Method Post -WebSession $radrSession -Headers $headers -ContentType 'application/json' -Body '{"company":"Acme","role":"Backend Engineer","applyUrl":"https://example.com/careers","requiredSkills":"Java,SQL","eligibleDegrees":"B.Tech,B.E.","eligibleBatch":2027,"deadline":"2027-01-01T18:30:00Z"}'
Invoke-RestMethod "$base/api/dashboard" -WebSession $radrSession
```

## API

### Company Watchlist

Open **Company watchlist** (the default screen) and paste a public company careers URL. Lever, Greenhouse, Ashby and Workday boards, Phenom listings (including Cisco), embedded ATS links and structured JobPosting pages are detected automatically. No personal profile is required. Login walls, bot protection and unsupported page formats show a specific error while preserving existing jobs. General website extraction has a bounded crawl and may not cover an entire site; universal website support is not guaranteed. See the architecture guide for limits.

- First successful sync saves all current jobs silently, including when the initial attempt failed and a later retry succeeds.
- A persistent baseline tracks provider posting IDs independently from saved jobs. Deleting a saved job does not make the same provider ID appear new again.
- Each company is checked every 6 hours, with a minute-based scheduler scanning for due watches. Due dates persist across restarts. Check now runs an immediate sync; pause prevents checks and delivery.
- Newly discovered jobs are saved and queued for email alerts. Delivery uses the existing SMTP settings and REMINDERS_ENABLED switch, the watch's email toggle and the profile's email preference. Failed deliveries retry each scan. Initial jobs are never queued for new-job emails.
- Import failures preserve all saved jobs and the previous baseline. The last error is displayed, and the next automated check is 6 hours later; manual retry is available.
- Job descriptions, locations, role details and explicit source deadlines are imported where available. Unknown degree, batch, skills and deadline fields stay unset. A verified deadline may optionally be entered manually; the 24-hour reminder then applies. New-job emails do not require a deadline or profile.
- Removing a company keeps saved jobs but removes its baseline. Adding it again starts a fresh silent baseline. Closed/removed provider postings do not delete applications or change their status.

Endpoints: GET/POST `/api/watchlist`, POST `/api/watchlist/{id}/sync`, PATCH `/api/watchlist/{id}` with `{ "enabled": true, "emailAlerts": true }`, DELETE `/api/watchlist/{id}`. Create accepts `{ "careersUrl": "https://jobs.lever.co/company", "emailAlerts": true }`. A failed initial check still saves the watch with `initialized=false` and `lastError` for retry. Maximum 20 companies per account.

Careers Service requests go only to fixed provider API hosts, without redirects, with timeouts, pagination and response limits. Database locks serialize checks per watch. Core's pending intent is submitted idempotently to Notification Service's durable queue, which handles SMTP retries independently. Email remains at-least-once. Polling can miss jobs published and removed between checks. Manual sync runs synchronously; very large boards may need a background import worker in a future version.

Live integration smoke test (creates an isolated account, imports the Lever demo board, checks again, pauses, then cleans up its watch and jobs):

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Test-Watchlist.ps1
```

### Core APIs

| Method | Path | Purpose |
| --- | --- | --- |
| GET / PUT | `/api/profile` | Read/update degree, batch, comma-separated skills, preferredLocation, emailReminders |
| GET | `/api/jobs?page=0&size=20` | Paginated personal jobs; size 1–100 |
| POST | `/api/jobs` | Save a job; company, role, HTTPS applyUrl required |
| GET / PUT / DELETE | `/api/jobs/{id}` | Read, replace details, delete own job |
| PATCH | `/api/jobs/{id}/status` | `{"status":"APPLIED"}` |
| GET | `/api/jobs/{id}/eligibility` | Match result, missing skills, reasons and uncertainties |
| POST | `/api/jobs/extract` | `{"text":"company: Acme\nrole: Engineer\nhttps://example.com/careers"}` → reviewable labeled-text draft |
| GET | `/api/dashboard` | Counts by status and next 7 days of saved-job deadlines |

Statuses: `SAVED`, `APPLIED`, `INTERVIEW`, `OFFER`, `REJECTED`. Status may be corrected freely. PUT preserves status; use PATCH to change it. Dates are ISO-8601 instants with timezone. Null deadline means unknown; no date is invented. Comma-separated degrees are alternatives, skills are all required, and batch is an exact graduation year. Matching ignores letter case. Location is a preference, not a disqualifier. Results are guidance, not authoritative eligibility decisions.

## Reminder behavior

The Core scheduler scans up to 100 saved jobs due within 24 hours each minute. Opted-in users' reminders are submitted to Notification Service's durable queue. Successful queue acceptance is recorded; failed submissions retry on the next scan. Notification Service retries SMTP delivery independently. Editing the deadline resets its reminder. Expired and applied jobs are excluded. Delivery is at-least-once. Run one Core scheduler instance in this version. Shutdown periods can cause deadlines to be missed; no retrospective reminder is sent.

## Current implementation and remaining work

The local deployment runs three independent backend services (Core API, Careers and Notification), a dedicated Nginx API gateway in `backend/api-gateway`, and the Nginx frontend. The gateway exposes port 8080 and forwards public API requests to Core. The following are **not implemented**:

- AI-based extraction from arbitrary messages or career pages. `/extract` is explicitly a deterministic labeled-line parser; all output needs user review. No external URLs are fetched.
- Browser push/Firebase subscriptions and delivery. Email is the implemented notification channel.
- Kafka event publishing/consumers, Redis sessions/caching, separate identity/tracking services and distributed deadline coordination. Current service calls use HTTP and notification intent/queue records provide durable retry.
- EKS, Terraform, Jenkins, ArgoCD, automated security scans and Prometheus/Grafana provisioning.
- Email verification, password reset, login throttling and account deletion.

Before public deployment: add rate limits and account recovery, use HTTPS with COOKIE_SECURE=true, use managed secrets, replace Hibernate `ddl-auto: update` with versioned schema migrations, and implement durable shared sessions and coordinated reminder processing before scaling replicas. The default development configuration is intended for local use. Docker Compose has not been used to validate MySQL in the automated test suite; tests use H2.

Suggested next backend increments: provider-backed AI extraction with structured validation, durable outbox/Kafka worker with idempotent reminders, Firebase Web Push, then production deployment automation.
## GitLab CI/CD

See [deployment setup](deploy/README.md) for the GitLab security gates, ECR
publishing, and automatic EKS deployment with Helm and Bash.
