# Driftify Data Model

This document explains how Driftify stores identity, listings, rentals, payments, reviews and security state. Flyway migrations remain the authoritative physical schema; the diagrams are maintained views of that schema.

## Complete entity relationship overview

This overview contains every JPA entity and every mapped relationship, while intentionally omitting fields so the full model remains readable:

```text
User → Car → Rental → Payment
```

![Complete Driftify domain overview](diagrams/driftify-er-overview.svg)

The colors identify domain ownership: blue for identity and security, green for marketplace and rentals, orange for payments, and purple for reviews and reporting. Each relationship label includes its simplified cardinality: `1:1`, `1:N`, or `N:M`. The overview intentionally omits optionality; exact nullability and uniqueness remain visible in the detailed diagrams and database schema. The `User`–`Role` many-to-many line represents the `user_roles` join table, which is not itself a JPA entity.

## Identity and security

![Identity and security ER diagram](diagrams/driftify-identity-erd.svg)

`users` and `roles` have a many-to-many relationship through `user_roles`. The composite uniqueness of `(user_id, role_id)` prevents assigning the same role to one user twice.

Refresh, email-verification and password-reset tokens belong to a user. Driftify stores only SHA-256 token hashes, never the raw browser or email token. Refresh-token `family_id` connects rotated tokens from one login session, while revocation timestamps retain enough history to detect reuse.

## Marketplace and rental lifecycle

![Marketplace and rental ER diagram](diagrams/driftify-marketplace-erd.svg)

The same `users` table represents owners and renters. A user becomes an owner by listing a car and becomes a renter by requesting one. Every car belongs to one owner and may have many images, unavailable dates and rental requests.

`car_availability` stores one unavailable date per row. The unique `(car_id, unavailable_date)` constraint prevents duplicate reservations for the same car day. Its reason distinguishes owner-managed blocks from system-managed `RENTED` dates.

Each rental references one car and one renter. The owner is derived through `rentals.car_id → cars.user_id`, avoiding duplicated ownership data. `rental_status_history` is append-only; its actor is nullable because scheduled jobs can perform system transitions.

## Payments, refunds and webhook idempotency

![Payment ER diagram](diagrams/driftify-payment-erd.svg)

A rental has at most one payment because `payments.rental_id` is unique. A payment can have multiple refund records and processed webhook events.

Webhook uniqueness uses `(provider, provider_event_id)`, allowing repeated provider delivery to be recognized without repeating its business effect. Refund provider references use the equivalent `(provider, provider_refund_id)` rule. Version fields protect concurrent updates to payment and refund state.

## Reviews and reporting

![Review and reporting ER diagram](diagrams/driftify-review-erd.svg)

Each completed rental may produce at most one car review and one renter review. The reviewed car or renter is derived through the rental, while `reviewer_id` stores the author.

A rental may have at most one owner no-show report. The report references the renter who submitted it and the optional administrator who resolved it. A null resolver represents an unresolved report.

## Diagram notation

- `PK` — primary key
- `FK` — foreign key
- `UK` — unique key or member of a named composite unique constraint
- `1:1` — one-to-one
- `1:N` — one-to-many
- `N:M` — many-to-many

The editable Graphviz `.dot` files live beside the rendered SVGs under `docs/diagrams`. SVG keeps text and relationship lines sharp at any zoom level and renders directly on GitHub.

## Schema ownership

The diagrams document the model but do not generate it. Every schema change must be introduced as a new immutable Flyway migration under `backend/src/main/resources/db/migration`. Hibernate then validates that the resulting PostgreSQL schema matches the JPA mappings, after which the affected diagram source should be updated and rerendered.
