# Driftify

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

The backend follows a layered architecture:

```text
Controller Layer
        ↓
Service Layer
        ↓
Repository Layer
        ↓
Database
```

The application separates responsibilities into dedicated layers to improve maintainability, testability, and scalability.

---

# Domain Model

Core entities include:

- User
- Role
- Car
- Car Availability
- Car Image
- Rental
- Review

The platform is designed around a peer-to-peer rental model where every user can act as both a vehicle owner and renter.

---

# Tech Stack

## Backend

- Java
- Spring Boot
- Spring Security
- Spring Data JPA
- Hibernate
- JWT Authentication
- Maven

## Database

- PostgreSQL

## Frontend

- React
- Vite

## Development Tools

- Docker Compose

---

# Project Structure

```text
backend/
├── config/
├── controller/
├── service/
├── repository/
├── model/
├── exception/
└── task/

frontend/
├── src/
├── public/
└── assets/
```

---

# Current Status

The backend implementation currently includes:

- Authentication & authorization
- Vehicle management
- Availability scheduling
- Rental workflows
- Review system
- Search functionality
- Exception handling
- Domain validation

The frontend application is currently in early development and additional production-oriented features are planned.

---

# Planned Features

Future development may include:

- Complete React frontend
- Payment processing integration (Stripe)
- Email verification workflow
- File storage improvements
- Database migrations with Flyway
- Automated testing
- Dockerized deployment
- CI/CD pipelines
- Cloud deployment
- API documentation
- Interactive availability calendar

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