# Driftify

[![Backend CI](https://github.com/kuzmanoskipetar/driftify/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/kuzmanoskipetar/driftify/actions/workflows/backend-ci.yml)

A peer-to-peer car rental platform built with Java 17, Spring Boot and PostgreSQL.

**Backend milestone complete · React frontend in development**

Driftify lets users list vehicles, manage availability, book rentals, pay through Stripe and review completed rentals. This portfolio project focuses on backend engineering: concurrent booking workflows, secure authentication, external-service integration and recovery when payment operations fail.

Start with the [backend setup guide](backend/SETUP.md), explore the [architecture](docs/architecture.md), or try the [API examples and Postman collection](docs/api-examples.md).

---

## Features

### Authentication & Authorization

- Registration, email verification and password reset
- Short-lived JWT access tokens with issuer and audience validation
- Hashed refresh tokens with rotation, reuse detection and revocation
- Role-based authorization and resource ownership checks
- Account lockout, per-IP login rate limiting and explicit CORS configuration

### Vehicle Management

- Create, update and soft-delete vehicle listings
- Cloudinary image storage with metadata persisted in PostgreSQL
- Availability scheduling and maintenance-date blocking
- Conflict previews with counts and paginated affected rental requests

### Rental Workflow

- Rental requests, owner approval, pickup, return and completion
- Pessimistic locking and database constraints to protect concurrent operations
- Recorded status transitions with cancellation reasons and actors
- Scheduled no-show handling and administrator resolution of owner no-show reports
- Owner and renter access control, including protection against self-rentals

### Payments & Refunds

- Stripe PaymentIntent creation and verified webhook processing
- Idempotent provider requests and duplicate webhook handling
- Payment deadlines and automatic expiration of eligible unpaid rentals
- Refund workflows and scheduled reconciliation and recovery
- External provider calls separated from database transactions that hold locks

### Search & Discovery

- Vehicle filtering, sorting and pagination
- Date and price-range validation
- Owner and renter dashboard statistics

### Reviews & Feedback

- Separate car and renter reviews tied to eligible rentals
- Review eligibility and duplicate-review protection

### Reliability & Validation

- Flyway-managed schema with database constraints
- Validated request DTOs and consistent API error responses
- Unit, MVC, PostgreSQL repository and concurrency tests
- GitHub Actions CI with Testcontainers and downloadable JaCoCo reports
- Health checks and application metrics

---

## Architecture

The backend is a modular monolith with layered request handling and explicit boundaries around external providers:

It targets one application instance. Scheduled jobs and in-memory rate limiting follow that deployment model.

```text
HTTP / Security
        ↓
Controllers
        ↓
Application Services
        ↓
Repositories and Provider Adapters
        ↓
PostgreSQL / Stripe / Cloudinary / SMTP
```

See the [architecture guide](docs/architecture.md) for the system context, major workflows, consistency model and testing strategy. The [data-model guide](docs/data-model.md) contains the ER diagram and relationship decisions. Concrete domain decisions are documented in [business rules](docs/business-rules.md).

---

## Domain Model

Core entities include:

- User
- Role
- Car
- Car Availability
- Car Image
- Rental
- Car Review
- Renter Review
- Payment and Payment Refund
- Refresh and one-time verification tokens

The platform is designed around a peer-to-peer rental model where every user can act as both a vehicle owner and renter.

![Complete Driftify entity relationship overview](docs/diagrams/driftify-er-overview.svg)

See the [data-model guide](docs/data-model.md) for detailed domain diagrams, fields, keys, optionality and database constraints.

---

## Rental Lifecycle

![Driftify rental lifecycle](docs/diagrams/driftify-rental-lifecycle.svg)

See the [rental-lifecycle guide](docs/rental-lifecycle.md) for transition actors, terminal outcomes, timing rules and side effects.

---

## API Documentation

- [API examples and Postman workflow](docs/api-examples.md)
- [Postman collection](postman/Driftify.postman_collection.json)
- [Local Postman environment template](postman/Driftify.local.postman_environment.json)
- Interactive OpenAPI documentation: `http://localhost:8081/api/v1/swagger-ui/index.html`

Deployment and production-environment guidance is available in the [backend deployment guide](docs/deployment.md).

---

## Tech Stack

### Backend

- Java 17
- Spring Boot
- Spring Security
- Spring Data JPA
- Hibernate
- Flyway
- JWT Authentication
- Stripe Java SDK
- Cloudinary Java SDK
- Spring Mail
- Springdoc OpenAPI
- Maven

### Database

- PostgreSQL

### Frontend (in development)

- React
- Vite

### Development Tools

- Docker Compose
- Mailpit
- Testcontainers
- JUnit 5 and Mockito
- GitHub Actions and JaCoCo

---

## Project Structure

```text
backend/
└── src/main/java/com/driftify/
    ├── auth/              authentication, tokens and account security
    ├── car/
    │   ├── listing/       core listing management
    │   ├── availability/  availability and conflict previews
    │   ├── image/         image metadata and Cloudinary orchestration
    │   └── search/        car-search queries
    ├── rental/            rental lifecycle and status history
    ├── payment/           payments, webhooks and refunds
    ├── review/            car and renter reviews
    ├── report/            owner no-show reports
    ├── user/              profiles, roles and dashboards
    ├── infrastructure/    shared persistence and bootstrapping
    ├── config/            application-wide configuration
    ├── exception/         global exception handling
    └── util/              shared utilities

frontend/
├── src/
├── public/
└── assets/
```

The backend is a modular monolith organized primarily by business feature. Each
feature owns its controllers, DTOs, services, repositories, entities and
feature-specific exceptions. Feature-specific provider adapters remain with
their owning feature, while truly shared infrastructure stays in focused
top-level packages.

---

## Current Status

The planned backend portfolio milestone is complete. GitHub Actions builds the application and runs the automated tests, including PostgreSQL integration tests through Testcontainers. The CI badge above links to the latest results; coverage reports are available as workflow artifacts.

The React frontend is in early development. Stripe integration is exercised in test mode, and Mailpit captures local development emails. A hosted production deployment is not part of the completed milestone.

---

## Next Steps

- Complete React frontend
- Optional hosted deployment

---

## Running Locally

Read [backend/SETUP.md](backend/SETUP.md) first for Java 17, PostgreSQL, provider credentials, SMTP configuration and test prerequisites. Configure the required environment variables and start the supporting services before launching the API. Docker Compose is available for local PostgreSQL and Mailpit; these services can also run separately on your machine.

### Clone Repository

```bash
git clone https://github.com/kuzmanoskipetar/driftify.git
cd driftify
```

### Backend

From the repository root, on Linux or macOS:

```bash
cd backend
./mvnw spring-boot:run
```

On Windows PowerShell, from the repository root:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Once the API starts, open Swagger UI at `http://localhost:8081/api/v1/swagger-ui/index.html`. With Mailpit running, its development inbox is at `http://localhost:8025`.

### Tests

From `backend`, run `./mvnw clean verify` (or `.\mvnw.cmd clean verify` on Windows). The full suite requires a Docker-compatible runtime for Testcontainers and the environment described in the [setup guide](backend/SETUP.md). The query-plan test is opt-in through `RUN_QUERY_PLAN_TESTS=true`.

### Frontend

In a separate terminal, from the repository root:

```bash
cd frontend
npm install
npm run dev
```

---

## Learning Goals

This project is being used to strengthen practical experience with:

- Full-Stack Development
- Spring Boot Backend Engineering
- Authentication & Authorization
- REST API Development
- Database Design
- Software Architecture
- Domain Modeling
- Modern Development Workflows

---

## Author

Petar Kuzmanoski

LinkedIn:
https://www.linkedin.com/in/petar-kuzmanoski/

GitHub:
https://github.com/kuzmanoskipetar
