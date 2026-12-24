# Kakum Lodge: Test Note and Rationale

**Result:** all 104 tests pass against API commit
[`e0a8476`](https://github.com/athanasius-amalitech/spring-web-c-kakum-lodge/commit/e0a8476140d50945ace43a65413aec056c3b9678).
95 test the API and 9 test the suite's own contract checks. The API's code was not changed.

## What is covered

| Area | Test class | Tests |
|---|---|---|
| Retry safety | `RetrySafetyTest` | 6 |
| Conflict check | `BookingOverlapTest` | 14 |
| Booking a cabin | `BookCabinTest` | 23 |
| Front desk GET, POST, PUT, PATCH, DELETE | `FrontDeskBookingTest` | 27 |
| Booking history | `BookingHistoryTest` | 3 |
| Cabins | `CabinTest` | 14 |
| Availability | `CabinAvailabilityTest` | 7 |
| Published spec | `PublishedContractTest` | 1 |
| Contract checker | `OpenApiContractTest` | 7 |
| Known gaps in the spec | `SpecGapsTest` | 2 |

## Can the tests actually fail?

A passing suite proves little unless it fails when the API is wrong. The suite was run against
copies of the API, each broken in one way:

| Change to the API | Suite result |
|---|---|
| Overlap check removed | $\color{green}\textsf{Caught}$ 10 tests fail |
| Idempotency key ignored | $\color{green}\textsf{Caught}$ 5 tests fail |
| Lock around booking removed | $\color{green}\textsf{Caught}$ both race tests fail, 5 runs out of 5 |
| `Location` header removed | $\color{green}\textsf{Caught}$ 1 test fails |
| `guestName` renamed to `guest` | $\color{green}\textsf{Caught}$ 39 tests fail |
| New `season` field added | $\color{green}\textsf{Allowed}$ all 95 pass, as intended |

The first version of the race tests missed the removed lock: one round of ten requests, sent
through REST Assured, was too spread out. They now use the plain JDK client and 20 rounds.

## Findings in the API

Reported, not fixed: this repository does not change the API.

| # | Finding | Severity |
|---|---|---|
| 1 | `POST /api/bookings` accepts more guests than the cabin sleeps (50 in a cabin for 2 gives a 201). So does PATCH. Only `POST /api/cabins/{cabinId}/bookings` checks | $\color{darkorange}\textsf{High}$ |
| 2 | `DELETE /api/cabins/{id}` gives a 204 while the cabin still has bookings, which are left pointing at a cabin that is gone | $\color{darkorange}\textsf{High}$ |
| 3 | A stay in the past is accepted (2001-01-01 gives a 201) | $\color{darkgoldenrod}\textsf{Medium}$ |
| 4 | `POST /api/bookings` accepts any text as a phone number | $\color{darkgoldenrod}\textsf{Medium}$ |
| 5 | `PATCH /api/bookings/{id}` with `{}` should change nothing, says the API's design document. It adds a `CHANGED` event to the history, and a booking made before pricing existed gets a price (seeded booking 1 went from `null` to 2700.00) | $\color{darkgoldenrod}\textsf{Medium}$ |
| 6 | `POST /api/bookings` is not retry-safe, as its spec says. The overlap check stops a plain repeat, but a late retry books again if the first booking was moved or cancelled | $\color{gray}\textsf{Low}$ |
| 7 | The spec marks no response field as required, and does not say in its type that `price` can be null | $\color{gray}\textsf{Low}$ |
| 8 | The spec does not list the 400 for a bad id on both DELETEs and on history | $\color{gray}\textsf{Low}$ |

No test asserts findings 1 to 6: a passing test would record a likely bug as correct behaviour,
and a failing one would block every release until the manager decides. Findings 7 and 8 are listed
in `SpecGaps`, and a test fails if that list goes out of date.

## Why it is built this way

### The contract is a copy in this repository

- **A live spec cannot catch its own change.** It is generated from the code, so renaming a field
  renames it in the spec too, and a test against the live spec would still pass.
- **The checker is stricter than the spec.** It requires every response field, because of
  finding 7.
- **Trade-off:** an intended contract change needs a new copy of the file. That is a deliberate
  step, and it shows up in review.

### Each test makes its own cabin

- **No shared data:** a new cabin has no bookings, so no test can clash with another.
- **No resets:** the suite works on an API that already has data.
- **Trade-off:** test cabins are left behind. The pipeline throws the API away after each run.

### API tests run in Failsafe, not Surefire

- **The report must exist when a test fails.** Failsafe fails the build in the last phase, after
  Allure has written the report. Surefire would stop the build first.

### The pipeline tests a pinned API commit

- **A red push means this repository changed,** not the API.
- **The nightly run uses the API's `main`,** so an API change is caught within a day.

## What is not covered

- **API changes before they are merged** $\color{red}\textsf{Not\ done}$. The manager wants
  the suite to run on every API change. That needs a workflow in the API's own repository, which
  this lab does not allow changing.
- **Key expiry after 24 hours.** It cannot be tested from outside without waiting a day.
- **A race that never shows.** The race tests make a missed fault very unlikely, not impossible.
- **500 errors.** No request was found that causes one.
