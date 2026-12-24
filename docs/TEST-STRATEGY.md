# Kakum Lodge: API Test Strategy

The front desk needs to know, before each release, that a booking cannot be duplicated, that an
overlap cannot slip through, and that every endpoint still keeps its contract.

## The two tests that matter most

| Promise | Test that proves it | How |
|---|---|---|
| **A retried create is safe** | `RetrySafetyTest.retryCreatesNoDuplicate` | Books, then sends the same request with the same `Idempotency-Key`. Expects the same 201, `Location` and body, and exactly one booking in the cabin |
| **An overlap is rejected** | `BookingOverlapTest.overlapIsRefused` | Books 10 to 15 May, then tries five overlapping stays. Expects a 409 `ApiError` each time and still one booking |

Two more tests repeat these under a race, because the guarantee has to hold when requests arrive
together: `simultaneousRetriesCreateOneBooking` and `onlyOneRacingGuestGetsTheDates`. Each sends
ten requests at once, 20 times over.

## Tools

| Tool | Used for |
|---|---|
| Postman | Exploring the API by hand and a quick sanity check |
| REST Assured with JUnit | The automated suite |
| OpenAPI spec and a JSON Schema validator | Checking every response against the contract |
| Docker Compose | Starting the API and the suite together, the same way everywhere |
| GitHub Actions | Running the suite on every push |
| Allure | The report the manager reads |

## Scope

In scope: every endpoint in the OpenAPI spec.

| Method | Path | Codes tested |
|---|---|---|
| POST | `/api/cabins/{cabinId}/bookings` | 201, 400, 404, 409, 422 |
| GET | `/api/bookings` | 200, 400 |
| POST | `/api/bookings` | 201, 400, 404, 409 |
| GET | `/api/bookings/{id}` | 200, 400, 404 |
| PUT | `/api/bookings/{id}` | 200, 400, 404, 409 |
| PATCH | `/api/bookings/{id}` | 200, 400, 404, 409 |
| DELETE | `/api/bookings/{id}` | 204, 400, 404 |
| GET | `/api/bookings/{id}/history` | 200, 400, 404 |
| GET | `/api/cabins/{cabinId}/availability` | 200, 400, 404 |
| GET, POST | `/api/cabins` | 200, 201, 400 |
| GET, PUT, DELETE | `/api/cabins/{id}` | 200, 204, 400, 404 |

Out of scope: load, security and the API's internal classes (its own repository has unit tests).

## Scenarios

Each test adds its own cabin first (`POST /api/cabins`, sleeps 4, rate 750.50), so tests can run
in any order and against an API that already has data. A valid body is:

```json
{
  "checkIn": "2030-03-10", "checkOut": "2030-03-13",
  "guests": 2, "guestName": "Ama Mensah", "phone": "+233 24 123 4567"
}
```

### Retry safety: `POST /api/cabins/{cabinId}/bookings`

| Given | When | Then |
|---|---|---|
| A booking made with key K | The same request is sent with K | 201, same `Location` and body, one booking, history has one `CREATED` |
| No booking | Ten copies with K arrive together | All 201 with one id, one booking |
| A booking made with K, then moved with PUT | The first request is sent again with K | 201 with the original dates, one booking |
| A booking made with K | K is sent with other dates, or for another cabin | 422, nothing booked |
| K was refused with a 409 | K is sent with free dates | 201 |

### Conflict check

| Given a stay from 10 to 15 May | Then |
|---|---|
| Same dates, inside it, around it, over its first night, over its last night | 409, nothing booked |
| Arriving on the 15th, or leaving on the 10th | 201: check-out day is free |
| Same dates in another cabin, or after a cancellation | 201 |
| Ten guests with different keys race for the same dates | One 201, nine 409 |
| Overlap through `POST /api/bookings`, PUT or PATCH | 409, and the moved booking is unchanged |
| A booking is extended over its own dates | 200 |

### Validation errors (400)

| Input | Endpoints |
|---|---|
| Missing `checkIn` or `checkOut` | Both POSTs |
| Missing `cabinId` | `POST /api/bookings` |
| `guests` 0, blank `guestName` | Both POSTs, `guests` on PUT, `guestName` on PATCH |
| `phone` that is text, 6 digits or 21 digits (7 and 20 are accepted) | Book a cabin |
| `checkIn` 2030-13-01, `checkOut` "tomorrow", `guests` "three", broken JSON | Book a cabin |
| Check-out on or before check-in | Both POSTs, PUT |
| More guests than the cabin sleeps | Book a cabin |
| Key missing, blank or 65 characters (64 is accepted) | Book a cabin |
| Id or `cabinId` "abc" | GET and DELETE for one booking or cabin, history, and the list filter |
| Range that is empty, over 90 nights, or has a missing or malformed date | Availability |
| Blank `name`, `sleeps` 0, `nightlyRate` -1 | Cabins |

### Unknown items (404)

Id -1 for a cabin or booking, on every endpoint that takes one. Real ids start at 1. A cancelled
booking also gives a 404, but its history still gives a 200.

## What every response is checked for

1. **Status code**, exactly.
2. **Headers:** `Content-Type`, and on every create a `Location` that names the new item. For
   bookings, the test also fetches that item and expects the same body.
3. **Exact values** of every field the contract promises today, including each night's rate and
   the total. For errors: `status`, `error`, `message` and `fields`.
4. **The OpenAPI schema**, automatically, for every REST Assured call to an endpoint in it: field
   names, types, date formats, and that no field is missing.

**New fields are allowed.** Seasonal pricing can add fields without failing a test, but removing,
renaming or retyping one fails.

## When it runs

| Trigger | API version tested |
|---|---|
| Every push | The commit pinned in `compose.yaml` |
| Every night | The API's `main` branch |
| By hand | Any commit, branch or tag |

A single failed test fails the build. The report is published either way.
