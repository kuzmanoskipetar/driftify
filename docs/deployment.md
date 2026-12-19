# Driftify Backend Deployment

This guide describes how to deploy the Driftify Spring Boot API as one application instance backed by managed PostgreSQL. It is provider-neutral: the same process can be used with Render, Railway, Fly.io, AWS or another platform capable of running a Java 17 application.

Driftify is a portfolio application. Its current scheduled jobs and in-memory login rate limiter are intentionally designed for one application instance. Do not scale the API to multiple instances without first coordinating scheduled jobs and replacing instance-local rate-limit state.

## Deployment Architecture

```text
Browser / frontend
        |
        | HTTPS
        v
Driftify Spring Boot API
        |
        +---- PostgreSQL     persistent application data
        +---- Cloudinary     car image files
        +---- Stripe         payments, refunds and webhooks
        +---- SMTP provider  verification and password-reset email
```

The application process is disposable. Persistent data belongs in PostgreSQL and external provider services, not on the API server's filesystem.

## 1. Provision PostgreSQL

Create an empty PostgreSQL database with the hosting provider or another managed PostgreSQL service.

Collect the connection information:

- Host
- Port
- Database name
- Username
- Password
- Whether the provider requires SSL

Flyway creates and upgrades the schema when Driftify starts. Do not create application tables manually and do not configure Hibernate to generate the schema.

The JDBC URL normally has this form:

```text
jdbc:postgresql://<host>:<port>/<database>
```

If the provider requires SSL, follow its PostgreSQL JDBC instructions. A common provider-specific form is:

```text
jdbc:postgresql://<host>:<port>/<database>?sslmode=require
```

## 2. Build the Executable Application

From the `backend` directory, run:

```powershell
.\mvnw.cmd clean package
```

On Linux or macOS:

```bash
./mvnw clean package
```

Maven compiles the application, executes the test suite and creates an executable Spring Boot JAR under `backend/target/`.

If the deployment platform builds the repository itself, use:

```text
cd backend && ./mvnw clean package
```

The runtime command is:

```text
java -jar backend/target/driftify-0.0.1-SNAPSHOT.jar
```

When the platform's working directory is already `backend`, use:

```text
java -jar target/driftify-0.0.1-SNAPSHOT.jar
```

## 3. Configure Runtime Environment Variables

Configure secrets through the hosting platform's secret or environment-variable manager. Never store real production credentials in Git.

The complete variable reference is maintained in [`backend/SETUP.md`](../backend/SETUP.md). At minimum, configure:

```text
POSTGRES_DB
POSTGRES_USER
POSTGRES_PASSWORD
JWT_SECRET
ADMIN_USERNAME
ADMIN_EMAIL
ADMIN_PASSWORD
CLOUDINARY_CLOUD_NAME
CLOUDINARY_API_KEY
CLOUDINARY_API_SECRET
STRIPE_SECRET_KEY
STRIPE_WEBHOOK_SECRET
MAIL_HOST
MAIL_PORT
MAIL_USERNAME
MAIL_PASSWORD
```

Override the datasource URL supplied by the development profile with the managed database URL:

```text
SPRING_DATASOURCE_URL=jdbc:postgresql://<host>:<port>/<database>?sslmode=require
```

Configure these deployment-sensitive values as well:

```text
SERVER_PORT=<port supplied by the hosting platform>
CORS_ALLOWED_ORIGINS=https://<frontend-domain>
REFRESH_TOKEN_COOKIE_SECURE=true
EMAIL_VERIFICATION_URL=https://<frontend-domain>/verify-email
PASSWORD_RESET_URL=https://<frontend-domain>/reset-password
MAIL_SMTP_AUTH=true
MAIL_STARTTLS_ENABLED=true
```

`CORS_ALLOWED_ORIGINS` must contain the frontend origin, not an API path. For example:

```text
https://driftify.example.com
```

Do not use `*` together with credentialed browser requests.

Generate a strong Base64-encoded JWT secret instead of reusing the development value. Existing access tokens become invalid if this secret changes.

## 4. Configure External Providers

### Cloudinary

Use the same Cloudinary account represented by the three configured Cloudinary variables. Uploaded image bytes are stored by Cloudinary; Driftify stores their URL and provider storage key in PostgreSQL.

The application server therefore does not require a persistent upload directory.

### SMTP

Use a real SMTP provider rather than the local Mailpit defaults. Verification and password-reset URLs must point to the deployed frontend.

### Stripe

Use Stripe test-mode credentials for a public portfolio demonstration unless the application is intentionally prepared to process real money.

After the API receives a stable HTTPS URL, create a Stripe webhook endpoint targeting:

```text
https://<api-domain>/api/v1/payments/webhooks/stripe
```

Copy that endpoint's `whsec_...` signing secret into `STRIPE_WEBHOOK_SECRET`. The Stripe CLI secret used for local forwarding is not the deployed endpoint's signing secret.

## 5. Startup and Database Migration

Every application startup follows this sequence:

```text
Application process starts
        |
        v
Flyway checks schema history
        |
        +---- pending migration exists --> apply it
        |
        v
Hibernate validates entity mappings
        |
        v
Spring finishes startup
        |
        v
Health endpoint reports UP
```

Keep these rules:

- `FLYWAY_BASELINE_ON_MIGRATE=false`
- Never edit a migration that has already been applied
- Add schema changes in a new migration
- Back up important data before deploying a destructive migration
- Deploy only one API instance while startup migrations and scheduled jobs are instance-local

If Flyway or Hibernate validation fails, the deployment must remain unhealthy rather than serving requests against an incompatible schema.

## 6. Health Check

Configure the hosting platform to check:

```text
GET /api/v1/actuator/health
```

A healthy response is:

```json
{
  "status": "UP"
}
```

Use the provider's default reasonable startup grace period because the first startup may need to apply Flyway migrations.

## 7. Runtime Metrics

Spring Boot Actuator exposes runtime metrics at:

```text
GET /api/v1/actuator/metrics
```

Unlike the public health check, metrics require an authenticated administrator. The endpoint lists available meter names. Retrieve one meter by appending its name, for example:

```text
GET /api/v1/actuator/metrics/tasks.scheduled.execution
```

Spring automatically records `tasks.scheduled.execution` for `@Scheduled` methods. It reports execution count, duration, outcome, method and class, allowing scheduled-job activity and failures to be inspected without adding measurement code to every task.

## 8. HTTPS and Reverse Proxy

Public traffic must use HTTPS. Most application platforms terminate HTTPS at their reverse proxy and forward HTTP traffic internally to the Spring Boot process.

`REFRESH_TOKEN_COOKIE_SECURE=true` ensures that browsers send the refresh-token cookie only through HTTPS. Keep the API and frontend domains consistent with the selected `SameSite` cookie policy.

## 9. Deployment Verification

After deployment, verify the application in this order:

1. `GET /api/v1/actuator/health` returns `UP`.
2. Flyway startup logs show no failed or pending migration.
3. Swagger UI loads at `/api/v1/swagger-ui/index.html` if public API documentation is desired.
4. Register a temporary user.
5. Confirm that the verification email contains the deployed frontend URL.
6. Authenticate and confirm that the refresh cookie is marked `Secure` and `HttpOnly`.
7. Upload an image and confirm that Cloudinary serves it.
8. Create a Stripe test PaymentIntent.
9. Complete a Stripe test payment and confirm that the signed webhook updates Driftify.
10. Request a password reset and confirm SMTP delivery and the deployed reset URL.

Use the repository's [API examples](api-examples.md) and [Postman collection](../postman/Driftify.postman_collection.json) for the HTTP workflow checks.

## 10. Rollback Expectations

Application rollback and database rollback are different operations.

- The previous application JAR can be redeployed when its entity model remains compatible with the current schema.
- Flyway does not automatically undo an applied migration.
- A failed data migration may require a new corrective migration or restoration from a database backup.

For this reason, schema migrations should normally be backward-compatible during application rollouts. Destructive column removal should happen only after no deployed application version depends on that column.

## Single-Instance Scope

One deployed API instance is the intentional portfolio scope. Before introducing multiple instances, Driftify would need additional decisions for:

- Distributed coordination of scheduled jobs
- Shared rate-limiting state
- Deployment ordering around Flyway migrations
- Centralized logs and metrics

Those concerns are valuable at production scale but would add complexity without improving the current portfolio demonstration.
