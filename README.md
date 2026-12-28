# Driftify

[![Backend CI](https://github.com/kuzmanoskipetar/driftify/actions/workflows/backend-ci.yml/badge.svg)](https://github.com/kuzmanoskipetar/driftify/actions/workflows/backend-ci.yml)

A full-stack peer-to-peer car rental platform inspired by modern sharing-economy applications such as Turo and Airbnb.

Driftify enables users to list their vehicles for rent, manage availability, search available cars, create rental bookings, and leave reviews after completed rentals. The project is being developed as a portfolio application focused on real-world backend engineering, secure authentication, RESTful API development, and scalable application architecture.

---

# Features

## Authentication & Authorization

- User registration and login
- JWT-based authentication
- Role-based authorization
- Secure API access

## Vehicle Management

- Create vehicle listings
- Update vehicle information
- Vehicle image management
- Availability scheduling
- Vehicle ownership validation

## Rental Workflow

- Create rental requests
- Availability conflict prevention
- Rental status management
- Owner and renter access control
- Protection against self-rentals

## Search & Discovery

- Vehicle search functionality
- Filtering support
- Sorting capabilities
- Price range validation

## Reviews & Feedback

- Create reviews
- Retrieve reviews
- Rental-based review system

## Reliability & Validation

- Global exception handling
- Custom business exceptions
- DTO-based API design
- Input validation
- Business rule enforcement

---

# Architecture

The backend is a modular monolith with layered request handling and explicit boundaries around external providers:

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

# Domain Model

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

# Rental Lifecycle

![Driftify rental lifecycle](docs/diagrams/driftify-rental-lifecycle.svg)

See the [rental-lifecycle guide](docs/rental-lifecycle.md) for transition actors, terminal outcomes, timing rules and side effects.

---

# API Documentation

- [API examples and Postman workflow](docs/api-examples.md)
- [Postman collection](postman/Driftify.postman_collection.json)
- [Local Postman environment template](postman/Driftify.local.postman_environment.json)
- Interactive OpenAPI documentation: `http://localhost:8081/api/v1/swagger-ui/index.html`

Deployment and production-environment guidance is available in the [backend deployment guide](docs/deployment.md).

---

# Tech Stack

## Backend

- Java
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

## Database

- PostgreSQL

## Frontend

- React
- Vite

## Development Tools

- Docker Compose
- Mailpit
- Testcontainers
- JUnit 5 and Mockito

---

# Project Structure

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

# Current Status

The backend implementation currently includes:

- JWT authentication with rotating, hashed refresh tokens
- Email verification, password reset and login protection
- Vehicle, image and availability management
- Cloudinary-backed image storage
- Rental lifecycle, status history and no-show reporting
- Stripe PaymentIntent, webhook, expiration and refund workflows
- Separate car and renter review systems
- Search, dashboard and conflict-preview queries
- Flyway-managed PostgreSQL schema
- OpenAPI documentation and global error handling
- Unit, MVC, repository and concurrency tests
- JaCoCo test coverage reports generated locally and in CI

The frontend application is currently in early development and additional production-oriented features are planned.

---

# Remaining Portfolio Work

Remaining work is primarily portfolio presentation and delivery:

- Complete React frontend
- Optional hosted deployment
- Final security, naming, query-plan and coverage reviews

---

# Running Locally

## Clone Repository

```bash
git clone https://github.com/kuzmanoskipetar/driftify.git
```

## Backend

```bash
cd backend
./mvnw spring-boot:run
```

Backend prerequisites and environment variables are documented in [backend/SETUP.md](backend/SETUP.md).

## Frontend

```bash
cd frontend
npm install
npm run dev
```

---

# Learning Goals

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

# Author

Petar Kuzmanoski

LinkedIn:
https://www.linkedin.com/in/petar-kuzmanoski/

GitHub:
https://github.com/kuzmanoskipetar
