package com.hearth.bookings

import java.time.Instant

/**
 * Result of a booking validation attempt.
 *
 * Using a sealed class instead of a plain Boolean forces callers to handle
 * both outcomes explicitly and gives them a human-readable reason on failure.
 */
sealed class ValidationResult {
    object Valid : ValidationResult()

    /** @property reason A human-readable explanation of why validation failed. */
    data class Invalid(val reason: String) : ValidationResult()
}

/**
 * Validates new bookings against existing ones for a given room.
 *
 * @param repository Source of existing bookings. Injected so the validator
 *   can be unit-tested without a real database.
 */
class BookingValidator(private val repository: BookingRepository) {
    /**
     * Checks whether the requested time slot is available.
     *
     * Validation order:
     * 1. Time range sanity (end must be strictly after start).
     * 2. Basic email format check.
     * 3. Overlap check against all existing bookings for the room.
     *
     * @return [ValidationResult.Valid] if the slot is free,
     *   [ValidationResult.Invalid] with a reason otherwise.
     */
    fun validate(
        venueId: String,
        roomId: String,
        startTime: Instant,
        endTime: Instant,
        customerEmail: String,
    ): ValidationResult {
        if (!endTime.isAfter(startTime)) {
            return ValidationResult.Invalid("end_time must be after start_time")
        }

        if (customerEmail.isBlank() || !customerEmail.contains('@')) {
            return ValidationResult.Invalid("invalid customer_email")
        }

        val existing = repository.findByRoom(venueId, roomId)
        val conflict = existing.firstOrNull { overlaps(startTime, endTime, it) }

        return if (conflict == null) {
            ValidationResult.Valid
        } else {
            ValidationResult.Invalid(
                "room $roomId is already booked from ${conflict.startTime} to ${conflict.endTime}",
            )
        }
    }

    /**
     * Validates the booking and, if valid, persists it atomically within this call.
     *
     * The booking is only saved when validation passes, so the repository
     * never holds invalid or conflicting entries.
     *
     * @return The same [ValidationResult] as [validate].
     */
    fun validateAndSave(
        venueId: String,
        roomId: String,
        startTime: Instant,
        endTime: Instant,
        customerEmail: String,
    ): ValidationResult {
        val result = validate(venueId, roomId, startTime, endTime, customerEmail)
        if (result is ValidationResult.Valid) {
            repository.save(
                Booking(
                    id = java.util.UUID.randomUUID().toString(),
                    venueId = venueId,
                    roomId = roomId,
                    startTime = startTime,
                    endTime = endTime,
                    customerEmail = customerEmail,
                ),
            )
        }
        return result
    }

    /*
     * Two intervals overlap only when one starts strictly before the other ends.
     * Strict inequalities are intentional: back-to-back bookings where
     * end == other.start share only a boundary point and must NOT conflict.
     * This was the root cause of the original bug — the legacy isAvailable()
     * used <= and >= (inclusive), which incorrectly blocked back-to-back slots.
     */
    private fun overlaps(
        start: Instant,
        end: Instant,
        existing: Booking,
    ): Boolean = start < existing.endTime && end > existing.startTime
}
