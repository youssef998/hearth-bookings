# Hearth Bookings — Booking Conflict Validator

Kotlin implementation fixing the back-to-back booking conflict bug in `BookingValidator`.

## Running the tests

```bash
cd booking-validator
./gradlew test
```

Report: `build/reports/tests/test/index.html`

---

## The bug

The original validator had two methods encoding the same overlap rule with different operators:

| Method | Condition | At boundary (end == other.start) |
|---|---|---|
| `isAvailable` | `start <= b.end && end >= b.start` | ❌ Conflict |
| `overlaps` | `a.start < b.end && a.end > b.start` | ✅ Allowed |

Back-to-back bookings (one ending at 13:00, the next starting at 13:00) were blocked or allowed depending on which method the call site happened to use — producing inconsistent behaviour across the platform.

**Fix:** a single private `overlaps` using strict inequalities (`<`, `>`). Bookings that share only a boundary point do not overlap. One function, one rule, no drift.

---

## Legacy design issues

**1. Duplicated logic with divergent operators**

Two public methods encoded the same business rule with different operators. Any new call site choosing the wrong one silently produced incorrect results with no compiler or runtime warning. The fix collapses both into one private helper — the rule cannot be called inconsistently because there is only one way to call it.

**2. Global singleton repository**

The original `BookingValidator` called `BookingRepository.findByRoom(roomId)` on a global `object`. This has two problems: the validator cannot be unit-tested without a real database, and `roomId` alone is ambiguous — rooms are scoped to venues, so two different venues can have a room with the same ID. The fix injects a `BookingRepository` interface through the constructor and scopes all queries by both `venueId` and `roomId`.

---

## Design decisions

**`ValidationResult` sealed class instead of `Boolean`**

Returning `Valid` or `Invalid(reason)` forces callers to handle both outcomes explicitly and surfaces a human-readable reason on failure. A plain `false` tells the caller nothing about what went wrong.

**`validateAndSave` as a single entry point**

Validation and persistence are intentionally coupled in one method so the repository never holds an invalid or conflicting entry. In a production setting this would be wrapped in a database transaction to handle concurrent requests safely.
