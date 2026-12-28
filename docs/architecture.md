# Driftify Architecture

Driftify is a Spring Boot modular monolith for peer-to-peer car rentals. It runs as one application and one PostgreSQL database while keeping authentication, listings, rentals, payments, reviews and external integrations separated by responsibility.

## System context

```text
Browser / API client
        |
        | HTTPS + JSON
        v
Driftify Spring Boot API
        |
        +---- PostgreSQL       durable business data
        +---- Stripe           payment intents, refunds and webhooks
        +---- Cloudinary       car image storage and delivery
        +---- SMTP provider    verification and password-reset email
```

The frontend never connects directly to PostgreSQL. It communicates through the REST API. Direct browser communication with Stripe is limited to confirming a prepared PaymentIntent with its client secret; Stripe reports the final outcome to the backend through signed webhooks.

## Application structure

Driftify uses **package-by-feature** organization inside a single Spring Boot
application. Major business areas such as `auth`, `car`, `rental`, `payment`,
`review` and `user` own their complete vertical slice: HTTP controllers, DTOs,
application services, persistence repositories, entities and feature-specific
exceptions. Larger areas can contain smaller feature modules; for example,
`car` contains `listing`, `availability`, `image` and `search`.

Feature-specific provider adapters remain with the feature that owns them:
Stripe integration belongs to `payment`, while Cloudinary integration belongs
to `car.image`. Truly shared technical concerns live outside the business
packages. Application-wide configuration and global exception handling have
dedicated packages, while reusable persistence support and bootstrapping belong
under `infrastructure`. This keeps the project navigable without splitting the
portfolio application into separately deployed services.

```text
HTTP request
    |
    v
Security filters and request validation
    |
    v
Controller
    |
    v
Application service / orchestration
    |
    +---- domain validation services
    +---- persistence services
    +---- external-provider adapters
    |
    v
Spring Data repository
    |
    v
PostgreSQL
```

### Controllers

Controllers define the HTTP contract. They deserialize and validate request DTOs, obtain the authenticated user, call an application service and translate its result into an HTTP response. Business rules do not belong in controllers.

### Services

Services implement use cases and transaction boundaries. Small validation services centralize reusable ownership, existence and state checks. Workflows that communicate with Stripe or Cloudinary separate slow external calls from short database-locking transactions.

### Repositories

Spring Data JPA repositories own database access. They return entities when a workflow must modify managed state and focused projections or DTOs for read-only views that require only selected columns.

### Database

PostgreSQL is the source of truth for users, listings, availability, rentals, payments, reviews and security tokens. Flyway owns the schema. Hibernate uses `ddl-auto: validate` and must not silently create or alter production tables.

## Main domain areas

### Identity and security

- Short-lived JWT access tokens authorize API requests.
- Hashed, rotating refresh tokens are stored in PostgreSQL and delivered through an HttpOnly cookie.
- Refresh-token reuse revokes the active token family.
- Registration requires email verification before login.
- Password reset and email verification use hashed, expiring one-time tokens.
- Password changes and logout revoke applicable refresh tokens.
- Temporary account locking and per-IP login rate limiting reduce brute-force risk.
- Explicit CORS origins and HTTP security headers protect browser clients.

### Cars and availability

- Owners create and manage car listings.
- Listing deletion is soft deletion and cannot be reversed.
- Availability uses one row per unavailable date and distinguishes owner-managed blocks from system-managed `RENTED` dates.
- Owners can preview the number and paginated details of pending requests affected by a proposed block.
- The real block operation locks the car, revalidates current state and returns the authoritative number of requests changed.

### Rentals

- A renter requests a half-open date interval: `[startDate, endDate)`.
- Pending requests do not reserve the calendar.
- Approval locks the car, reserves the dates and marks overlapping pending requests unavailable.
- Rental status changes are validated and recorded in rental-status history.
- Scheduled jobs expire stale requests and process renter no-shows idempotently.
- Accepted rentals survive listing deletion so contractual and historical data remain intact.

The complete state machine is documented in the [rental-lifecycle guide](rental-lifecycle.md).

### Payments

```text
Approved rental
      |
      v
Local Payment created with a deadline
      |
      v
Backend prepares Stripe PaymentIntent
      |
      v
Frontend confirms with Stripe.js
      |
      v
Signed Stripe webhook reaches Driftify
      |
      v
Backend verifies signature and retrieves fresh provider state
      |
      v
Local payment state changes transactionally
```

The gateway interface keeps provider-specific Stripe types outside application services. Webhook event IDs are persisted to make processing idempotent. Payment expiration, cancellation recovery, refund recovery and refund reconciliation run as scheduled recovery workflows. Provider communication occurs outside database locks; persistence services lock and revalidate state before changing it.

### Images

Cloudinary stores image bytes. PostgreSQL stores image metadata, provider storage keys and delivery URLs. The `ImageStorageService` abstraction prevents car-image business logic from depending directly on the Cloudinary SDK. Failed database persistence triggers compensating provider cleanup where appropriate.

### Reviews and reputation

- Renters review cars after completed rentals.
- Owners review renters after completed rentals.
- One review of each applicable direction is allowed per rental.
- Deleted-listing reviews remain historical data and continue contributing to owner reputation.

## Consistency and concurrency

Driftify uses database constraints as the final integrity boundary and service-level checks for clearer failures.

- Pessimistic locks serialize workflows that compete for the same car, rental or payment state.
- Locks are acquired in consistent order where a workflow touches multiple rows.
- Optimistic versions detect unexpected concurrent entity updates.
- External network calls are kept outside pessimistic database-lock windows.
- Scheduled and webhook-driven operations are idempotent so retries do not duplicate business effects.
- Transactions group related state changes such as payment expiration, rental expiration and availability release.

## Background work

Spring scheduled tasks handle:

- payment expiration;
- payment cancellation recovery;
- refund recovery and reconciliation;
- rental request expiration;
- renter no-shows;
- obsolete availability cleanup;
- refresh-token cleanup;
- email-verification and password-reset token cleanup.

The portfolio deployment assumes one application instance, so distributed scheduler coordination is intentionally omitted. The workflows themselves remain idempotent.

## Testing strategy

- Unit tests isolate one class with Mockito and exercise success, rejection and edge branches.
- MVC slice tests verify request binding, validation, authorization integration and JSON contracts.
- Repository integration tests run against real PostgreSQL through Testcontainers.
- Concurrency integration tests use independent transactions and worker threads to verify lock behavior.
- Local PostgreSQL test configuration can validate the JPA context when a container runtime is unavailable, but it is intentionally not committed as the canonical test environment.

## Architectural boundaries

Driftify deliberately remains a modular monolith. Splitting it into microservices would add deployment, network and data-consistency complexity without improving this portfolio application's goals. Interfaces are used at meaningful boundaries—especially external providers and interchangeable policies—not mechanically for every class.

For table relationships, see the [data-model guide](data-model.md). For concrete domain decisions, see [business-rules.md](business-rules.md). For local configuration, see [backend/SETUP.md](../backend/SETUP.md).
