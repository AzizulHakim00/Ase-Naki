# Ase Naki — Community Utility Intelligence

A Spring Boot website for utility observations in Bangladesh, with PostgreSQL persistence, Cloudinary evidence photographs, official-source collection and a bounded Groq investigation assistant.

## What works

- Registration and BCrypt authentication; CSRF-protected forms; disabled-account access revocation.
- Owner/admin report editing and deletion, optimistic concurrency protection, image validation, search and 12-item pagination.
- Cloudinary upload, replacement and deletion; unsuccessful asset deletion is queued for retry. Legacy database images remain readable.
- Personal dashboard, followed areas, in-app update feed and mark-as-read.
- Administrator account controls, report visibility moderation and user concern flags.
- Area/utility/provider observation groups with distinct-account counts, conflicting reports and a 60-minute freshness window. Counts do not verify account independence.
- Saved Power Grid Bangladesh, IODA and optional Cloudflare Radar signals.
- Official HTML notice collection from Titas, DESCO and WASA, with source-health history, URL/title fingerprints and review drafts. Provider websites may block requests or change structure.
- Groq tool-calling investigations: read community reports, notice excerpts and national context. Maximum three tool rounds, three calls per round, per-user cooldown and configurable daily instance budget. Both keys are tried for availability; shared organization limits still apply.
- Evidence trace and investigation history. Answers render as escaped text; AI never executes arbitrary URLs or publishes incident state.

## Run

Java **21 JDK** required. `./mvnw verify` runs the test suite. `./mvnw spring-boot:run` starts the application at http://localhost:8080 using local H2 persistence.

For a local demonstration only:

```bash
APP_DEMO_ENABLED=true APP_ADMIN_PASSWORD='choose-a-local-password' ./mvnw spring-boot:run
```

The demonstration user is `demo@asenaki.bd` / `Demo123!`. Demo data and the demo user are disabled by default. Administrator identity is `admin@asenaki.bd`, seeded only when `APP_ADMIN_PASSWORD` is configured. Existing passwords are not reset on restart. Production admin-password rotation must update the stored password separately.

## Free deployment configuration

Use the existing Render Free Docker service and a Neon PostgreSQL database. Do not store the H2 file on Render's ephemeral filesystem. No paid service is provisioned by this repository.

| Variable | Purpose |
|---|---|
| `SPRING_PROFILES_ACTIVE=prod` | PostgreSQL configuration and best-effort notice scheduling |
| `DATABASE_URL` | PostgreSQL URI with credentials and TLS query parameters |
| `APP_ADMIN_PASSWORD` | Initial administrator password |
| `GROQ_API_KEY` | Primary Groq key |
| `GROQ_API_KEY_FALLBACK` | Secondary Groq key |
| `GROQ_MODEL` | Defaults to `openai/gpt-oss-20b` |
| `GROQ_DAILY_CALL_BUDGET` | Defaults to 100 attempts per instance/day; resets on restart |
| `CLOUDINARY_CLOUD_NAME` | Cloudinary product environment |
| `CLOUDINARY_API_KEY` / `CLOUDINARY_API_SECRET` | Signed media operations |
| `CLOUDFLARE_API_TOKEN` | Optional Radar monitoring |
| `MONITORING_REFRESH_SECRET` | Secret for notice-collection automation and forced monitoring refresh |
| `NOTICE_COLLECTION_ENABLED` | Default true in production; disable for testing |

Keep all secret values in Render or local untracked environment files. Missing AI credentials preserve browsing and reporting. Missing Cloudinary credentials allow text reports but image uploads return a useful error.

## Automatic updates

The GitHub Actions workflow calls the saved-monitoring refresh endpoint around every 30 minutes. The notice collector also runs hourly while the server is awake and skips sources checked within 30 minutes. Render Free sleeps, so background scheduling is best effort.

For externally scheduled notice collection, set the repository Actions secret `MONITORING_REFRESH_SECRET` to match Render. The workflow skips this step if the secret is absent. Never place this secret in workflow source. Notice collection is secret-only; normal monitoring refresh retains its existing public cooldown behavior.

## Pages

`/reports`: search and filter. `/incidents`: grouped observations and official notice references. `/dashboard`: personal reports and followed-area updates. `/assistant`: evidence-based investigations. `/admin`: moderation. `/admin/sources`: source status and review.

## Limits and honest interpretation

- National measurements do not establish household availability. Silence is unknown. Old observations are stale, never automatically resolved.
- Only HTML notices are supported in this release. Scanned PDFs/images need an OCR connector; there is no claim of nationwide or complete provider coverage.
- Extracted notices remain review drafts. A reviewed source is not a verified currently active outage. Collection time is not publication or interruption time.
- LLM output can be inaccurate. A tool-use gate and source trace improve auditability but do not prove factual correctness. Extraction validates JSON and checks a supplied quote against the source.
- No SMS, delivery guarantees, always-on worker, outage prediction, or measured model-accuracy claims.
- In-app updates currently cover community reports; notices appear in the evidence pages.
- Rate limits are per instance. Multi-replica deployment needs a shared distributed budget and collection locks. Free deployment uses one instance.
- Existing deployment schemas receive additive columns/tables plus an idempotent evidence-nullability compatibility update. Back up production before broader schema changes.

## Evaluation and demonstration

`WebsiteJourneyTest` exercises public/private page rendering, permissions, CSRF, report lifecycle ownership, disabled-account revocation, validation and followed-area state. Existing tests cover source parsers, monitoring aggregation/persistence and refresh authentication. Agent tests verify graceful failure and rejection of an answer without evidence-tool use.

No labelled Bangla extraction benchmark has been completed. Before publishing accuracy claims, annotate a held-out notice set and compare conventional parsing, direct LLM extraction and the bounded investigation workflow. Record field accuracy, citation correctness, task success, latency and token consumption.

Demo: create a report, open area observations, follow its area, show the update feed, investigate using the assistant, inspect the tool trace, and hide/restore a flagged report as administrator. Use separate test data for recordings.


## Public demonstration access

The sign-in page has Demo user and Demo admin buttons beneath Sign in. They submit the normal CSRF-protected password form; no authentication bypass is used.

- Demo user: `showcase.user@asenaki.bd` / `DemoUser123!` — shared user account for trying reporting and followed areas. Do not enter personal information.
- Demo admin: `showcase.admin@asenaki.bd` / `DemoAdmin123!` — working administrator access: manage demonstration accounts, edit/delete demo reports, hide/restore reports, review demo concerns, collect/review public notices and run AI investigations. Real users and their reports are protected from public demo administration. Signs in directly to Administration.

These are separate from the real administrator and the legacy classroom demo account. Reserved demo identities are seeded independently of `APP_DEMO_ENABLED`. Public registration cannot claim their email addresses.

### Homepage demonstration scenarios

The homepage includes 18 database-backed demonstration scenarios across five utilities, clearly separated from real service observations. Demo account submissions are marked automatically. Demonstration reports are excluded from public report search, live service summaries, real-user notifications, incident grouping and the AI agent's report evidence. Their detail pages carry a demonstration notice. Demo users and administrators can edit and moderate them normally. Startup seeds missing scenarios by a stable key without duplicating records or undoing moderation.

### Local neighbourhood pilot

Open `/local-status` for live, expiring resident evidence and opt-in connectivity probes. `/monitoring-devices` provides device enrollment, one-time tokens, revocation and private reading history. Follow-up observations and restoration reports are on report detail pages. See [docs/LOCAL_MONITORING.md](docs/LOCAL_MONITORING.md) for the laptop agent, consent, evidence rules, free-hosting limitations and an end-to-end demonstration protocol. Physical electricity, gas and water sensing requires installed hardware; a missing heartbeat never establishes a power outage.
