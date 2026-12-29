# Driftify Business Rules

This document records the business decisions that affect Driftify's domain model,
database constraints, API behavior, concurrency control, and automated tests.

It describes the currently accepted behavior. Proposed payment, verification,
Cloudinary, and optional UX behavior is documented separately until implemented.

## 1. Date interval model

Driftify represents rental and availability periods as half-open intervals:

```text
[startDate, endDate)
```

The start date is included and the end date is excluded.

A rental from June 12 to June 13 means:

- The renter picks up the car on June 12.
- The rental occupies one billable day.
- The car is returned on June 13.
- Another rental may begin on June 13.

The number of rental days is:

```text
DAYS.between(startDate, endDate)
```

A valid period must satisfy:

```text
startDate < endDate
```

Therefore, same-day intervals where `startDate == endDate` are invalid.

Two periods overlap when:

```text
existingStart < requestedEnd
AND
existingEnd > requestedStart
```

The following periods do not overlap:

```text
Rental A: [June 12, June 13)
Rental B: [June 13, June 15)
```

This rule must remain consistent across:

- Rental validation
- Availability records
- Search queries
- Approval conflict handling
- Maintenance blocking
- Cancellation date release
- Database constraints
- Automated tests

## 2. Rental states

The current rental states are:

```text
PENDING
APPROVED
PICKED_UP
RETURNED
COMPLETED
REJECTED
CANCELLED
UNAVAILABLE
EXPIRED
NO_SHOW
OWNER_NO_SHOW
```

`IN_PROGRESS` is intentionally not used. `PICKED_UP` already represents an
ongoing rental.

### 2.1 State transitions

```text
PENDING
|-- APPROVED
|-- REJECTED
|-- CANCELLED
|-- UNAVAILABLE
`-- EXPIRED

APPROVED
|-- PICKED_UP
|-- CANCELLED
|-- EXPIRED
|-- NO_SHOW
`-- OWNER_NO_SHOW

PICKED_UP
`-- RETURNED

RETURNED
`-- COMPLETED
```

The following statuses are terminal:

```text
REJECTED
CANCELLED
UNAVAILABLE
EXPIRED
COMPLETED
NO_SHOW
OWNER_NO_SHOW
```

A terminal rental cannot transition to another status.

A request that tries to apply the current status again is rejected rather than
treated as a successful no-op.

See the [rental-lifecycle guide](rental-lifecycle.md) for the complete visual state machine, transition actors, and terminal outcomes.

## 3. Rental transition authorization

The car owner controls the operational rental lifecycle.

The owner may:

- Approve a pending request
- Reject a pending request
- Mark an approved rental as picked up
- Mark a picked-up rental as returned
- Mark a returned rental as completed
- Cancel an approved rental

The renter may:

- Cancel their own pending request
- Cancel their own approved rental while the cancellation deadline permits it

A user who is neither the renter nor the car owner cannot view or update the
rental.

Authorization is validated independently from transition validity. Being the
correct actor does not make an invalid state transition valid.

## 4. Transition timing

### 4.1 Approval

A rental may not be approved after its pickup date.

Approving on the pickup date is currently allowed.

### 4.2 Pickup

A rental's pickup window opens at 14:00 on its inclusive start date.

The renter may collect the car at any later time during the paid rental window,
but the rental cannot be marked as picked up on or after 10:00 on its exclusive
return date. A late voluntary pickup does not reduce the agreed rental price.

The interval from 10:00 until the next rental's 14:00 pickup opening is reserved
for vehicle inspection, cleaning, and preparation.

### 4.3 Return

Early return is allowed.

The application records the actual return time in `returnedAt`. It does not
force the owner to wait until the scheduled end date.

Returning a car before its scheduled end date does not reduce the agreed rental
price and does not automatically create a refund. The owner reserved the car for
the complete booked period and may have declined other rental requests for those
dates.

### 4.4 Completion

A returned rental may be completed immediately.

Completion confirms that the operational rental process is finished. It does not
recalculate the rental price or initiate a refund, including when the car was
returned early.

## 5. Cancellation deadline

For an approved rental, renter cancellation is allowed only before the day
immediately preceding pickup.

For a pickup date of June 12:

```text
June 10: cancellation allowed
June 11: cancellation not allowed
June 12: cancellation not allowed
```

In code terms, the first non-cancellable date is:

```text
startDate.minusDays(1)
```

Cancellation is allowed only when today is before that date.

Pending requests may be cancelled by their renter without this approved-rental
deadline.

An approved-rental cancellation coordinates its payment state. Depending on the
provider state, Driftify cancels an unpaid PaymentIntent or creates and tracks a
refund for a captured payment. Driftify does not currently charge a separate
cancellation fee.

Payment status is stored only in `payments.status`; rentals do not maintain a
second copy. Rental responses describe the rental lifecycle and do not include
the obsolete `paymentStatus` field. The renter or owner can retrieve the current
payment state through `GET /api/v1/payments/rentals/{rentalId}`. Before a payment
record exists, this endpoint returns `404` rather than an invented payment state.

## 6. Rental timestamps

The rental stores:

- `createdAt`: when the rental request was created
- `statusUpdatedAt`: when the latest status transition occurred
- `pickedUpAt`: when the rental first entered `PICKED_UP`
- `returnedAt`: when the rental first entered `RETURNED`
- `completedAt`: when the rental first entered `COMPLETED`
- `scheduledPickupAt`: 14:00 on the inclusive start date
- `scheduledReturnAt`: 10:00 on the exclusive return date

`statusUpdatedAt` contains only the latest transition time. Every user-driven
and system-driven rental transition is additionally written to the append-only
`rental_status_history` timeline with:

- Old status
- New status
- Actor type
- Authenticated actor
- Timestamp
- Cancellation reason and optional details

Rental creation is recorded as `null -> PENDING`. System-driven transitions to
`EXPIRED`, `UNAVAILABLE`, and `NO_SHOW` are recorded with actor type `SYSTEM` and no actor
user or cancellation information. Bulk status updates write their matching
history rows atomically in the same PostgreSQL statement.

Cancellation requires one of these structured reasons:

```text
CHANGE_OF_PLANS
VEHICLE_UNAVAILABLE
SAFETY_CONCERN
RENTER_NO_SHOW
OTHER
```

Optional cancellation details are trimmed and limited to 500 characters.

`NO_SHOW` is a terminal status reachable only from `APPROVED` through the system
no-show process. Every five minutes, the application processes a bounded batch
of paid, approved rentals whose scheduled return deadline has passed. Each
eligible rental and its matching `APPROVED -> NO_SHOW` system history entry are
written atomically. It is distinct from `COMPLETED`: a rental that was never
picked up was not operationally completed. Because ordinary car and renter
reviews require `COMPLETED`, a no-show rental is not eligible for either review.

## 7. Availability ownership

Availability records have two ownership categories.

### 7.1 Owner-managed availability

The owner may block dates for reasons such as maintenance.

The owner may later remove owner-managed unavailable dates if the car becomes
available earlier than expected.

### 7.2 System-managed rental availability

Dates with reason `RENTED` are managed only by the rental lifecycle.

An owner cannot:

- Manually create `RENTED` availability
- Manually remove `RENTED` availability

The system creates these records when a rental is approved and removes them
when an approved rental is validly cancelled.

This prevents an owner from manually reopening dates that still belong to an
accepted rental.

## 8. Approving rental dates

Pending rental requests do not immediately block the calendar.

When an owner approves a pending rental:

1. The car row is already locked by the status-update transaction.
2. The requested dates are checked and blocked with reason `RENTED`.
3. Other overlapping pending requests for the same car become `UNAVAILABLE`.
4. Non-overlapping pending requests remain `PENDING`.

This allows multiple people to request available dates while ensuring that only
one overlapping request can ultimately be approved.

## 9. Owner-managed date blocking

When the owner blocks a period for maintenance or another owner-managed reason:

1. The car row is locked.
2. The date period is validated.
3. Availability records are created for every included date.
4. Overlapping pending rental requests become `UNAVAILABLE`.

Pending requests made unavailable by owner blocking are not automatically
restored if the owner later unblocks those dates.

Restoring old requests could surprise renters because their request may be
reactivated long after the owner rejected its original availability assumption.
The renter may submit a new request instead.

Before blocking dates, the owner may call the conflict-preview endpoint with
the same proposed period and owner-managed reason. The preview returns the
number of currently overlapping pending rental requests that would become
`UNAVAILABLE`. It does not lock the car or reserve the dates. The subsequent
block operation always locks the car and revalidates the current database state,
so the preview is advisory rather than a guarantee.

The owner may request a paginated detail view of the currently affected pending
rentals before confirming the block. The summary and detail previews are separate
live snapshots and may temporarily report different totals when requests change
between calls. After confirmation, the block response reports the authoritative
number of pending requests actually changed to `UNAVAILABLE` by the locked
transaction.

## 10. Soft deletion

Deleting a car listing is a soft deletion.

The car row remains in the database and receives a `deletedAt` timestamp.

After deletion:

- The listing is excluded from public car retrieval.
- The listing is excluded from search.
- The listing is excluded from the owner's active listings.
- New rental requests are rejected.
- Existing pending requests become `UNAVAILABLE`.
- Approved and ongoing rentals remain intact.
- Historical rentals and reviews remain stored.

A deleted listing cannot be restored.

If the vehicle should be listed again, a new car listing must be created.

The retained row exists for historical and referential integrity, not as a
hidden restorable listing.

## 11. Reviews

Reviews may be created only after the rental reaches `COMPLETED`.

### 11.1 Car review

The renter may create one car review for each completed rental.

If the same renter rents the same car again under a new rental, the new
completed rental may receive its own review.

The car owner cannot review their own car through the rental review flow.

### 11.2 Renter review

The car owner may create one renter review for each completed rental.

The review evaluates the renter involved in that rental.

### 11.3 Review content

Both review directions currently support:

- Required overall rating from 1 to 5
- Optional written comment

Blind publication and rating categories are intentionally postponed.

### 11.4 Deleted listings

Reviews belonging to a deleted listing remain stored and continue contributing
to the owner's historical reputation.

The deleted car's review collection is not intended to remain publicly
browsable as an active listing resource.

## 12. Reputation visibility

Owner/listing reputation may be public because customers use it when evaluating
a car listing.

Renter reputation is not intended to be anonymous public data.

The API must eventually separate:

- Public owner reputation
- Restricted renter reputation

Restricted renter reputation should be visible only to:

- The renter themselves
- An administrator
- A car owner with a legitimate rental relationship to that renter

The current combined public-profile response requires API cleanup before this
policy is fully enforced.

## 13. Locking decisions

Driftify uses database pessimistic locks only around operations where a decision
and its following writes must behave as one serialized action.

### 13.1 Car lock

The active car row is locked when operations compete over car-level invariants,
including:

- Rental creation versus car deletion
- Rental approval and date reservation
- Owner-managed availability changes
- Image primary-state changes
- Image-count-sensitive uploads

The lock remains held until the surrounding transaction commits or rolls back.

### 13.2 Rental lock

The rental row is locked during status updates.

This prevents two requests from both validating the same old status and applying
conflicting transitions.

Example:

```text
Request A reads APPROVED and attempts PICKED_UP.
Request B reads APPROVED and attempts CANCELLED.
```

Without serialization, both could validate against `APPROVED`. With the lock,
one transition completes first and the second re-evaluates the resulting state.

### 13.3 Lock scope

A lock is not added to every read.

Ordinary display queries remain read-only because unnecessary write locks:

- Reduce concurrency
- Increase waiting
- Increase deadlock risk
- Do not improve a simple snapshot response

Locks are used when stale reads would allow competing writes to violate a
business invariant.

### 13.4 Lock ordering

When an operation requires multiple locked resources, code should acquire locks
in a consistent order.

The preferred order is:

```text
Car -> Rental -> dependent rows
```

New workflows must avoid acquiring the same resource types in an inconsistent
reverse order.

## 14. Historical data retention

Completed rentals and their reviews are historical records.

They must not be physically deleted merely because:

- A car listing is deleted
- A user changes profile information
- The active marketplace listing no longer exists

Future database migrations must define foreign-key behavior that preserves:

- Rental history
- Review history
- Reputation inputs
- Payment history
- Status audit history

User account deletion, anonymization and legal retention rules require a
separate policy.

## 15. Dashboard financial totals

Dashboard financial totals are derived from persisted payment results, not
from rental lifecycle statuses. A rental status describes the operational
journey, while a payment status describes whether money was successfully
collected or returned.

For both owner revenue and renter spending, the counted amount is:

```text
gross payment amount - successfully refunded amount
```

Only payments that were successfully collected are included. This includes
payments currently in `SUCCEEDED`, `REFUND_PENDING`, `PARTIALLY_REFUNDED` or
`REFUNDED`. `REFUND_PENDING` remains included because a requested or pending
refund has not returned money yet. The `refundedAmount` changes only after a
refund succeeds.

Consequently:

- A paid `COMPLETED` rental contributes its retained amount.
- A paid renter `NO_SHOW` contributes its retained amount.
- A partially refunded payment contributes only the amount still retained.
- A fully refunded payment contributes zero.
- An unpaid, processing or cancelled payment contributes zero.

`totalRevenue` currently means retained booking revenue before payout and
platform-fee settlement. It must not be presented as an already-transferred
owner payout until a marketplace payout model is implemented.

## 16. Authentication sessions

Newly registered accounts must verify their email address before they can
authenticate. Registration issues a random, single-use verification token,
sends its raw value to the registered email address and stores only its hash in
the database. Verification tokens expire after 24 hours by default.

Confirming a valid token marks the email as verified and consumes the token in
one transaction. Consumed, expired or unknown tokens cannot verify an account.
Requesting another verification email invalidates earlier active tokens and
issues a fresh one. Resend requests return the same neutral response when the
address is unknown or already verified, so the endpoint does not reveal which
email addresses are registered.

An account whose email is not verified is disabled for authentication. It
cannot obtain a session through password login or refresh-token rotation.

Access tokens are short-lived. Refresh tokens allow an authenticated client to
obtain a new access token without asking the user to enter their credentials
again.

Refresh tokens follow these rules:

- A refresh token is stored by the client in an HTTP-only cookie.
- Only the token hash is stored in the database.
- Every successful refresh rotates the presented token and issues a new token
  in the same token family.
- A rotated token cannot be used successfully again.
- Reuse of a revoked token is treated as a possible credential compromise and
  revokes every active token in that family.
- Logging out revokes the active token family and clears the client cookie.
- Changing a password requires the current password, revokes every active
  refresh-token family belonging to the account, and clears the client cookie.
- A refresh token remains usable until its first successful use or until its
  30-day expiration, whichever happens first.

Expired and revoked token records are retained temporarily so that token reuse
can still be detected and investigated. A scheduled cleanup task deletes token
records whose expiration occurred at least 30 days earlier. Cleanup runs in
bounded batches to avoid one large deletion transaction, and the
`refresh_tokens (expires_at, id)` index supports efficient candidate selection.

Login failures are tracked per registered account. Five consecutive invalid
password attempts temporarily lock the account for 15 minutes. A successful
login resets the failed-attempt counter. After the lock duration passes, the
next authentication attempt automatically unlocks the account before checking
the submitted credentials. Unknown usernames receive the same generic invalid
credentials response and do not create persistent login-attempt records.

Login requests are also limited per client IP address before credentials are
checked. A client may submit at most 20 login requests in a one-minute window;
additional attempts receive HTTP `429 Too Many Requests` and a `Retry-After`
header. Both successful and unsuccessful login requests count toward this
limit because the rule protects the authentication endpoint and its expensive
password hashing, not only individual accounts.

The current limiter uses a bounded in-memory cache and therefore applies per
application instance. It is appropriate for the current single-instance
deployment. A future multi-instance deployment must move these counters to a
shared store such as Redis. When Driftify runs behind a reverse proxy, the
proxy address must be resolved through trusted forwarding configuration rather
than accepting an arbitrary client-supplied forwarding header.

Browser clients may call the API only from explicitly configured CORS origins.
Cross-origin requests may include credentials because refresh tokens are stored
in HTTP-only cookies, so wildcard origins are not permitted. Preflight results
may be cached by the browser for one hour. API responses also apply restrictive
content-type, framing, referrer, content-security and browser-permission headers.

New passwords must contain between 8 and 128 Unicode characters, including at
least one uppercase letter, one lowercase letter, one digit and one
non-whitespace special character. The policy applies when registering or
changing a password; login accepts the account's existing password and does not
reapply password-creation policy.

Forgotten passwords are recovered through a neutral email-based flow. A reset
request returns the same response regardless of whether a verified account
exists for the supplied address. Eligible requests create a random, single-use
token that expires after 30 minutes by default; only its SHA-256 hash is stored.
Issuing another token invalidates earlier outstanding tokens. Successfully
resetting a password consumes the token, clears temporary login-lock state and
revokes every active refresh session belonging to the account. Unknown,
expired, invalidated and already-used tokens return the same generic error.
Email-verification and password-reset token records are retained for 30 days
after their verification, use, invalidation or expiration, then removed in
bounded scheduled batches.

Phone numbers are optional contact information. They are neither unique nor
used as proof of identity, and Driftify does not verify ownership of them. When
provided, a phone number must use an explicit international country calling
code. Driftify validates it against current international numbering plans and
stores it canonically in E.164 format. Formatting characters such as spaces,
parentheses and dashes are accepted at the application boundary but are not
persisted.

## 17. Deferred decisions

The following are intentionally not part of the current business model:

- Partial availability conflict preview
- Blind review publication
- Review categories
- Car restoration

These items must not be inferred from the current status or availability model.
They require explicit design decisions before implementation.
