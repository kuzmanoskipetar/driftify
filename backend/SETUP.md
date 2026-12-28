# Driftify Backend Setup

This guide explains how to run the Driftify Spring Boot API locally. The backend uses Java 17, PostgreSQL, Flyway, Stripe, Cloudinary and SMTP email delivery.

## Prerequisites

- Java 17
- PostgreSQL, either installed locally or started with the repository's `docker-compose.yml` (PostgreSQL 17)
- A Cloudinary account and API credentials
- A Stripe test-mode account and API key
- Stripe CLI when testing webhook delivery locally
- Mailpit, started through the repository's `docker-compose.yml`, for local email delivery

Docker is optional. Driftify can run against a normal local PostgreSQL installation.
If PostgreSQL is already installed locally, Compose can still be used only for
Mailpit when a Docker-compatible runtime is available.

Compose and the CI database service use PostgreSQL 17. The committed Testcontainers
tests use PostgreSQL 16. Local application startup has also been verified on
PostgreSQL 14.4; this is not a guarantee that every PostgreSQL version is tested.

## 1. Create the database

For a local PostgreSQL installation, create an empty database. If using Compose,
its PostgreSQL service creates `POSTGRES_DB` when initializing a new data volume.
Flyway owns the schema and applies every migration when the application starts.

Example values used throughout this guide:

```text
database: driftify
username: postgres
password: your-local-password
```

Do not create tables manually and do not enable Hibernate schema generation. The development profile uses `ddl-auto: validate`, so Hibernate verifies Flyway's schema instead of changing it.

## 2. Configure environment variables

The application reads secrets and environment-specific settings from environment variables. Never commit real credentials.

The following variables are required for a normal development startup:

| Variable | Purpose | Example format |
| --- | --- | --- |
| `POSTGRES_DB` | PostgreSQL database name | `driftify` |
| `POSTGRES_USER` | PostgreSQL username | `postgres` |
| `POSTGRES_PASSWORD` | PostgreSQL password | local secret |
| `JWT_SECRET` | Base64-encoded JWT signing secret with sufficient key length | Base64 text |
| `ADMIN_USERNAME` | Username for the seeded administrator | `driftify_admin` |
| `ADMIN_EMAIL` | Email for the seeded administrator | `admin@example.com` |
| `ADMIN_PASSWORD` | Password for the seeded administrator | strong secret |
| `CLOUDINARY_CLOUD_NAME` | Cloudinary cloud name | provider value |
| `CLOUDINARY_API_KEY` | Cloudinary API key | provider value |
| `CLOUDINARY_API_SECRET` | Cloudinary API secret | provider secret |
| `STRIPE_SECRET_KEY` | Stripe test secret key | `sk_test_...` |
| `STRIPE_WEBHOOK_SECRET` | Stripe endpoint signing secret | `whsec_...` |

PowerShell example for the current terminal session:

```powershell
$env:POSTGRES_DB = "driftify"
$env:POSTGRES_USER = "postgres"
$env:POSTGRES_PASSWORD = "your-local-password"
$env:JWT_SECRET = "your-base64-encoded-secret"
$env:ADMIN_USERNAME = "driftify_admin"
$env:ADMIN_EMAIL = "admin@example.com"
$env:ADMIN_PASSWORD = "your-strong-admin-password"
$env:CLOUDINARY_CLOUD_NAME = "your-cloud-name"
$env:CLOUDINARY_API_KEY = "your-api-key"
$env:CLOUDINARY_API_SECRET = "your-api-secret"
$env:STRIPE_SECRET_KEY = "sk_test_..."
$env:STRIPE_WEBHOOK_SECRET = "whsec_..."
```

These assignments affect only that PowerShell process. IntelliJ run configurations need the same values in their Environment variables field.

A root `.env` file can supply variables to Docker Compose, but Spring Boot does
not automatically load that file. Supply the API variables through its terminal
environment or IntelliJ run configuration as shown above.

## 3. Optional configuration

Every variable below already has a development default. Override only the behavior that needs to differ in your environment.

### Application and diagnostics

| Variable | Default | Purpose |
| --- | --- | --- |
| `APPLICATION_TIME_ZONE` | `Europe/Skopje` | Business and scheduler timezone |
| `JPA_SHOW_SQL` | `false` | Prints Hibernate SQL |
| `HIBERNATE_FORMAT_SQL` | `false` | Formats printed Hibernate SQL |
| `FLYWAY_BASELINE_ON_MIGRATE` | `false` | Baselines a non-empty legacy schema; keep false for normal use |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Comma-separated trusted frontend origins |

### Authentication

| Variable | Default | Purpose |
| --- | --- | --- |
| `JWT_ACCESS_TOKEN_EXPIRATION` | `15m` | Access-token lifetime |
| `JWT_ISSUER` | `driftify-api` | Expected JWT issuer |
| `JWT_AUDIENCE` | `driftify-client` | Expected JWT audience |
| `REFRESH_TOKEN_EXPIRATION` | `30d` | Maximum refresh-token lifetime |
| `REFRESH_TOKEN_COOKIE_NAME` | `driftify_refresh_token` | Refresh-token cookie name |
| `REFRESH_TOKEN_COOKIE_SECURE` | `false` | Require HTTPS before sending the cookie; use true outside local HTTP development |
| `REFRESH_TOKEN_COOKIE_SAME_SITE` | `Strict` | Browser cross-site cookie policy |
| `LOGIN_MAX_FAILED_ATTEMPTS` | `5` | Failed logins before temporary account lock |
| `LOGIN_LOCK_DURATION` | `15m` | Temporary account-lock duration |
| `LOGIN_RATE_LIMIT_MAX_REQUESTS` | `20` | Login requests allowed per IP window |
| `LOGIN_RATE_LIMIT_WINDOW` | `1m` | Login rate-limit window |
| `LOGIN_RATE_LIMIT_MAX_TRACKED_ADDRESSES` | `10000` | Maximum IP addresses held by the local rate limiter |

### Email and one-time tokens

| Variable | Default | Purpose |
| --- | --- | --- |
| `MAIL_HOST` | `localhost` | SMTP host |
| `MAIL_PORT` | `1025` | SMTP port |
| `MAIL_USERNAME` | empty | SMTP username |
| `MAIL_PASSWORD` | empty | SMTP password |
| `MAIL_SMTP_AUTH` | `false` | Enables SMTP authentication |
| `MAIL_STARTTLS_ENABLED` | `false` | Enables SMTP STARTTLS |
| `EMAIL_VERIFICATION_TOKEN_EXPIRATION` | `24h` | Email-verification link lifetime |
| `EMAIL_VERIFICATION_URL` | `http://localhost:5173/verify-email` | Frontend verification page |
| `EMAIL_VERIFICATION_SENDER` | `no-reply@driftify.local` | Verification-email sender |
| `PASSWORD_RESET_TOKEN_EXPIRATION` | `30m` | Password-reset link lifetime |
| `PASSWORD_RESET_URL` | `http://localhost:5173/reset-password` | Frontend password-reset page |
| `PASSWORD_RESET_SENDER` | `no-reply@driftify.local` | Password-reset email sender |

The development defaults connect to Mailpit through SMTP at `localhost:1025`.
Mailpit captures messages locally instead of delivering them to real inboxes.
Its browser interface is available at `http://localhost:8025`.

### Scheduled maintenance and payments

| Variable | Default | Purpose |
| --- | --- | --- |
| `RENTAL_NO_SHOW_CHECK_INTERVAL` | `5m` | No-show reconciliation interval |
| `RENTAL_NO_SHOW_BATCH_SIZE` | `100` | Rentals processed per no-show batch |
| `PAYMENT_PLATFORM_FEE_RATE` | `0.10` | Driftify platform-fee rate |
| `PAYMENT_WINDOW` | `24h` | Time allowed to pay after approval |
| `PAYMENT_CURRENCY` | `EUR` | Stripe payment currency |
| `PAYMENT_EXPIRATION_CHECK_INTERVAL` | `5m` | Overdue-payment scan interval |
| `PAYMENT_EXPIRATION_BATCH_SIZE` | `100` | Payments processed per expiration batch |
| `PAYMENT_REFUND_RECOVERY_CHECK_INTERVAL` | `5m` | Missing-refund recovery interval |
| `PAYMENT_REFUND_RECONCILIATION_CHECK_INTERVAL` | `5m` | Pending-refund reconciliation interval |
| `PAYMENT_CANCELLATION_RECOVERY_CHECK_INTERVAL` | `5m` | Stripe cancellation recovery interval |

Cleanup and recovery jobs expose additional batch-size, retry-delay and retention-period overrides in `src/main/resources/application-dev.yml`. Their defaults are suitable for local development.

## 4. Start the API

From the repository root, start the local supporting services with a Docker-compatible runtime:

```powershell
docker compose up -d
```

If PostgreSQL already runs directly on the computer, start only Mailpit:

```powershell
docker compose up -d mailpit
```

The Compose command requires Docker Desktop or another Docker-compatible runtime.
It cannot be executed until such a runtime is available. Running Mailpit does not
consume an external email-provider quota and does not deliver messages to real
email addresses.

From the `backend` directory:

```powershell
.\mvnw.cmd spring-boot:run
```

On startup:

1. Spring loads the `dev` profile.
2. Flyway validates and applies pending migrations.
3. Hibernate validates the entity mappings against that schema.
4. The configured administrator is created if it does not already exist.
5. The API starts on `http://localhost:8081/api/v1`.

Useful development endpoints:

- Swagger UI: `http://localhost:8081/api/v1/swagger-ui/index.html`
- OpenAPI JSON: `http://localhost:8081/api/v1/v3/api-docs`
- Health: `http://localhost:8081/api/v1/actuator/health`
- Mailpit inbox: `http://localhost:8025`

To verify local email delivery, register a user or request a password reset, open
the Mailpit inbox, and use the token contained in the captured email. The current
frontend does not yet implement the verification and password-reset pages, so the
token can be submitted through Postman or Swagger UI.

If the API starts but health reports `DOWN` with the `mail` component down, check
that Mailpit is running and reachable at the configured SMTP host and port.
Successful API startup alone does not confirm that email delivery is available.

Hibernate detects the database dialect through JDBC. Open Session in View is
disabled, so services must load the data needed for response DTOs within their
transactions; response serialization should not issue additional database queries.

## 5. Forward Stripe webhooks locally

The API cannot receive Stripe webhooks through `localhost` without a forwarding process. Authenticate Stripe CLI with the same sandbox used by `STRIPE_SECRET_KEY`, then run:

```powershell
stripe listen --forward-to localhost:8081/api/v1/payments/webhooks/stripe
```

Stripe CLI prints a `whsec_...` signing secret. Use that value as `STRIPE_WEBHOOK_SECRET` for the running application. The API verifies every webhook signature before processing the event.

## 6. Run tests

The committed integration tests use Testcontainers and PostgreSQL:

```powershell
.\mvnw.cmd test
```

Testcontainers must be able to start a PostgreSQL container through Docker or a
compatible remote runtime. Unit and web-slice tests do not require a running database.

The full suite also includes `DriftifyApplicationTests.contextLoads`, which starts
the application using the default `dev` profile. It needs the startup environment
variables listed above and a reachable PostgreSQL database. Use a separate,
disposable database such as `driftify_ci` for this test run: Flyway migrations and
administrator seeding run when its application context starts. Do not point the
full suite at a database containing data you want to preserve. GitHub Actions
provides this separate database and placeholder provider credentials automatically.

The placeholder provider credentials used by CI are sufficient for context
creation; they do not verify real Stripe, Cloudinary or SMTP connectivity.

The `test` profile intentionally uses:

- Flyway migrations rather than Hibernate schema creation
- PostgreSQL rather than H2
- transaction rollback where the selected test slice provides it
- test-only provider credentials that never contact external services unless a test explicitly chooses to do so

To execute the tests and generate the JaCoCo coverage report, run:

```powershell
.\mvnw.cmd clean verify
```

Open `target/site/jacoco/index.html` in a browser to inspect package, class, line and branch coverage. GitHub Actions also uploads this HTML report as the `backend-test-coverage` workflow artifact.

Coverage is currently measured rather than enforced by an arbitrary percentage. The report should guide useful missing tests; it should not encourage tests written only to increase a number.

## Configuration safety rules

- Never commit `.env`, API secrets, passwords or webhook secrets.
- Keep `FLYWAY_BASELINE_ON_MIGRATE=false` for fresh and already-migrated Driftify databases.
- Use Stripe test keys while developing.
- Set `REFRESH_TOKEN_COOKIE_SECURE=true` when the frontend and API use HTTPS.
- Restrict `CORS_ALLOWED_ORIGINS` to trusted frontend origins.
- Let Flyway change the database schema; Hibernate should only validate it.
