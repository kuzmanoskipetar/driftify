# Driftify Rental Lifecycle

The rental state machine protects the agreement between renter and owner from request creation through completion or another terminal outcome.

![Driftify rental lifecycle](diagrams/driftify-rental-lifecycle.svg)

## Reading the diagram

- Blue transitions are performed by the car owner.
- Purple transitions are performed by the renter.
- Orange transitions are automated system decisions.
- Red represents an administrator confirming an owner no-show report.
- The grey cancellation transition may be initiated by the owner or an eligible renter.
- Every state marked `terminal` ends the lifecycle and cannot transition again.

## Normal successful path

```text
PENDING → APPROVED → PICKED_UP → RETURNED → COMPLETED
```

The renter creates a request in `PENDING`. The owner approves it, which reserves the dates and creates the corresponding payment. A paid rental can be marked `PICKED_UP` during its pickup window, then `RETURNED`, and finally `COMPLETED`.

## Pending-request outcomes

A pending request can end without becoming an active rental:

- `REJECTED` when the owner declines it.
- `CANCELLED` when the renter withdraws it.
- `UNAVAILABLE` when another approval, an owner-managed availability block, or listing deletion invalidates it.
- `EXPIRED` when its pickup date passes before approval.

## Approved-rental outcomes

An approved rental can also leave the successful path:

- `CANCELLED` through an authorized owner or renter cancellation.
- `EXPIRED` when its payment deadline passes while it is still awaiting payment.
- `NO_SHOW` when a paid rental reaches its scheduled return deadline without being picked up.
- `OWNER_NO_SHOW` when an administrator confirms the renter's owner no-show report.

Cancellation, payment expiration, and a confirmed owner no-show also coordinate the associated payment or refund state and release the reserved car dates where required.

## Enforcement

User-driven transitions are validated by `RentalServiceImpl`. Background tasks and specialized persistence services perform system transitions. Every successful transition updates `statusUpdatedAt` and appends a matching `rental_status_history` record in the same transaction or atomic PostgreSQL statement.

The diagram is documentation, not executable configuration. The production services, repository operations, database constraints, and tests remain the source of truth. Detailed timing, authorization, cancellation, payment, and availability rules are documented in [business-rules.md](business-rules.md).
