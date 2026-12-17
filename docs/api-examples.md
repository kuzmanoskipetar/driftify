# Driftify API Examples

Driftify exposes its REST API under `/api/v1`. The local development base URL is:

```text
http://localhost:8081/api/v1
```

Interactive OpenAPI documentation is available while the application is running:

```text
http://localhost:8081/api/v1/swagger-ui/index.html
```

The committed Postman collection under `postman/` provides a reusable end-to-end workflow. Import both JSON files, select the **Driftify Local** environment, and fill the empty owner, renter, and administrator credentials locally. Secrets and access tokens must never be committed.

## Authentication

Authenticate an existing, email-verified user:

```bash
curl --request POST \
  --url http://localhost:8081/api/v1/auth/authenticate \
  --header "Content-Type: application/json" \
  --data '{
    "username": "owner_demo",
    "password": "your-local-password"
  }'
```

The response contains the short-lived access token:

```json
{
  "token": "eyJ..."
}
```

The same response also sets the rotating refresh token as an `HttpOnly` cookie. Browser code cannot read that cookie directly. Postman stores it in its cookie jar and sends it automatically to `/auth/refresh` and `/auth/logout`.

Protected requests send the access token as a bearer token:

```text
Authorization: Bearer <access-token>
```

## Create a car listing

```bash
curl --request POST \
  --url http://localhost:8081/api/v1/cars \
  --header "Authorization: Bearer <owner-access-token>" \
  --header "Content-Type: application/json" \
  --data '{
    "brand": "Toyota",
    "model": "Corolla",
    "category": "Sedan",
    "mileage": 42000,
    "seatingCapacity": 5,
    "firstRegistration": "2022-05-18",
    "numberOfDoors": 4,
    "fuelType": "hybrid",
    "transmission": "automatic",
    "fuelConsumption": 4.7,
    "dailyRate": 45.00,
    "description": "Comfortable and efficient city car.",
    "additionalFeatures": {
      "airConditioning": true,
      "navigation": true
    },
    "location": {
      "country": "North Macedonia",
      "city": "Skopje",
      "street": "Macedonia",
      "number": "10",
      "postalCode": "1000"
    }
  }'
```

The response body contains the new car ID and the `Location` header identifies its canonical resource URL.

## Search available cars

Search dates use the same half-open interval as the rental domain: the start date is included and the end date is excluded.

```bash
curl --get \
  --url http://localhost:8081/api/v1/cars/search \
  --data-urlencode "location=Skopje" \
  --data-urlencode "startDate=2027-06-12" \
  --data-urlencode "endDate=2027-06-15" \
  --data-urlencode "page=0" \
  --data-urlencode "size=10" \
  --data-urlencode "sortBy=daily_rate" \
  --data-urlencode "direction=ASC"
```

## Create and approve a rental

The renter creates the request:

```bash
curl --request POST \
  --url http://localhost:8081/api/v1/rentals \
  --header "Authorization: Bearer <renter-access-token>" \
  --header "Content-Type: application/json" \
  --data '{
    "carId": 42,
    "startDate": "2027-06-12",
    "endDate": "2027-06-15"
  }'
```

The owner approves the pending request:

```bash
curl --request PATCH \
  --url http://localhost:8081/api/v1/rentals/108/status \
  --header "Authorization: Bearer <owner-access-token>" \
  --header "Content-Type: application/json" \
  --data '{
    "status": "APPROVED"
  }'
```

Approval reserves the dates, creates the local payment, and makes overlapping pending requests unavailable.

## Prepare the Stripe payment

Only the rental's renter can prepare its PaymentIntent:

```bash
curl --request POST \
  --url http://localhost:8081/api/v1/payments/rentals/108/intent \
  --header "Authorization: Bearer <renter-access-token>"
```

The response contains a Stripe client secret. It is sensitive, is returned with `Cache-Control: no-store`, and should be passed only to Stripe.js or Stripe's client SDK. Creating the PaymentIntent does not by itself prove that payment succeeded; Stripe webhooks update the authoritative payment state.

## Error response

Business and validation failures use Driftify's structured error response:

```json
{
  "businessErrorCode": 100,
  "businessErrorDescription": "Invalid request",
  "error": "A human-readable explanation"
}
```

Exact codes depend on the failure. Clients should use the HTTP status and stable business error code for decisions, while treating the message as display-oriented information.

## Postman workflow

The collection is organized by domain. A typical local demonstration is:

1. Authenticate the owner and renter.
2. Create a car as the owner; the collection saves `carId`.
3. Create a rental as the renter; the collection saves `rentalId`.
4. Approve it as the owner.
5. Prepare and inspect its payment as the renter.
6. Continue the lifecycle only when timing and payment prerequisites are satisfied.

Some operations intentionally cannot be demonstrated by blindly running the entire collection. Pickup depends on its real scheduled time and successful payment; reviews require `COMPLETED`; owner no-show confirmation requires an administrator; Stripe webhook requests require a valid provider signature.
