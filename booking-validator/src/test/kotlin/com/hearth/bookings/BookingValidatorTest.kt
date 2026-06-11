package com.hearth.bookings

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class BookingValidatorTest {
    private fun validator(): Pair<BookingValidator, InMemoryBookingRepository> {
        val repo = InMemoryBookingRepository()
        return BookingValidator(repo) to repo
    }

    private fun seed(
        repo: InMemoryBookingRepository,
        roomId: String = "room-1",
        start: String,
        end: String,
    ) {
        repo.save(
            Booking(
                id = "seed-1",
                venueId = "venue-1",
                roomId = roomId,
                startTime = Instant.parse(start),
                endTime = Instant.parse(end),
                customerEmail = "existing@hearth.com",
            ),
        )
    }

    // -----------------------------------------------------------------------
    // Bug regression — this is the test that catches the original bug.
    // The legacy isAvailable used (start <= b.end && end >= b.start), which
    // treated back-to-back bookings as conflicts. The correct check is strict.
    // -----------------------------------------------------------------------

    @Test
    fun backToBackBookingsAreNotAConflict() {
        val (v, repo) = validator()
        seed(repo, start = "2024-06-01T12:00:00Z", end = "2024-06-01T13:00:00Z")

        val result =
            v.validate(
                venueId = "venue-1",
                roomId = "room-1",
                startTime = Instant.parse("2024-06-01T13:00:00Z"),
                endTime = Instant.parse("2024-06-01T14:00:00Z"),
                customerEmail = "next@hearth.com",
            )

        assertIs<ValidationResult.Valid>(result)
    }

    @Test
    fun backToBackInReverseOrderIsAlsoNotAConflict() {
        val (v, repo) = validator()
        seed(repo, start = "2024-06-01T13:00:00Z", end = "2024-06-01T14:00:00Z")

        val result =
            v.validate(
                venueId = "venue-1",
                roomId = "room-1",
                startTime = Instant.parse("2024-06-01T12:00:00Z"),
                endTime = Instant.parse("2024-06-01T13:00:00Z"),
                customerEmail = "prev@hearth.com",
            )

        assertIs<ValidationResult.Valid>(result)
    }

    // -----------------------------------------------------------------------
    // Happy path
    // -----------------------------------------------------------------------

    @Test
    fun firstBookingInAnEmptyRoomIsAlwaysValid() {
        val (v, _) = validator()

        val result =
            v.validate(
                venueId = "venue-1",
                roomId = "room-1",
                startTime = Instant.parse("2024-06-01T09:00:00Z"),
                endTime = Instant.parse("2024-06-01T10:00:00Z"),
                customerEmail = "first@hearth.com",
            )

        assertIs<ValidationResult.Valid>(result)
    }

    @Test
    fun nonOverlappingBookingOnSameDayIsValid() {
        val (v, repo) = validator()
        seed(repo, start = "2024-06-01T09:00:00Z", end = "2024-06-01T10:00:00Z")

        val result =
            v.validate(
                venueId = "venue-1",
                roomId = "room-1",
                startTime = Instant.parse("2024-06-01T11:00:00Z"),
                endTime = Instant.parse("2024-06-01T12:00:00Z"),
                customerEmail = "later@hearth.com",
            )

        assertIs<ValidationResult.Valid>(result)
    }

    // -----------------------------------------------------------------------
    // Conflict cases
    // -----------------------------------------------------------------------

    @Test
    fun exactSameTimeSlotIsAConflict() {
        val (v, repo) = validator()
        seed(repo, start = "2024-06-01T10:00:00Z", end = "2024-06-01T11:00:00Z")

        val result =
            v.validate(
                venueId = "venue-1",
                roomId = "room-1",
                startTime = Instant.parse("2024-06-01T10:00:00Z"),
                endTime = Instant.parse("2024-06-01T11:00:00Z"),
                customerEmail = "clash@hearth.com",
            )

        assertIs<ValidationResult.Invalid>(result)
    }

    @Test
    fun newBookingFullyContainingExistingBookingIsAConflict() {
        val (v, repo) = validator()
        seed(repo, start = "2024-06-01T10:00:00Z", end = "2024-06-01T11:00:00Z")

        val result =
            v.validate(
                venueId = "venue-1",
                roomId = "room-1",
                startTime = Instant.parse("2024-06-01T09:00:00Z"),
                endTime = Instant.parse("2024-06-01T12:00:00Z"),
                customerEmail = "wrap@hearth.com",
            )

        assertIs<ValidationResult.Invalid>(result)
    }

    @Test
    fun partialOverlapFromTheLeftIsAConflict() {
        val (v, repo) = validator()
        seed(repo, start = "2024-06-01T10:00:00Z", end = "2024-06-01T12:00:00Z")

        val result =
            v.validate(
                venueId = "venue-1",
                roomId = "room-1",
                startTime = Instant.parse("2024-06-01T09:00:00Z"),
                endTime = Instant.parse("2024-06-01T11:00:00Z"),
                customerEmail = "left@hearth.com",
            )

        assertIs<ValidationResult.Invalid>(result)
    }

    @Test
    fun partialOverlapFromTheRightIsAConflict() {
        val (v, repo) = validator()
        seed(repo, start = "2024-06-01T10:00:00Z", end = "2024-06-01T12:00:00Z")

        val result =
            v.validate(
                venueId = "venue-1",
                roomId = "room-1",
                startTime = Instant.parse("2024-06-01T11:00:00Z"),
                endTime = Instant.parse("2024-06-01T13:00:00Z"),
                customerEmail = "right@hearth.com",
            )

        assertIs<ValidationResult.Invalid>(result)
    }

    // -----------------------------------------------------------------------
    // Input validation
    // -----------------------------------------------------------------------

    @Test
    fun endTimeEqualToStartTimeIsInvalid() {
        val (v, _) = validator()

        val result =
            v.validate(
                venueId = "venue-1",
                roomId = "room-1",
                startTime = Instant.parse("2024-06-01T10:00:00Z"),
                endTime = Instant.parse("2024-06-01T10:00:00Z"),
                customerEmail = "bad@hearth.com",
            )

        assertIs<ValidationResult.Invalid>(result)
    }

    @Test
    fun endTimeBeforeStartTimeIsInvalid() {
        val (v, _) = validator()

        val result =
            v.validate(
                venueId = "venue-1",
                roomId = "room-1",
                startTime = Instant.parse("2024-06-01T10:00:00Z"),
                endTime = Instant.parse("2024-06-01T09:00:00Z"),
                customerEmail = "bad@hearth.com",
            )

        assertIs<ValidationResult.Invalid>(result)
    }

    @Test
    fun blankEmailIsInvalid() {
        val (v, _) = validator()

        val result =
            v.validate(
                venueId = "venue-1",
                roomId = "room-1",
                startTime = Instant.parse("2024-06-01T10:00:00Z"),
                endTime = Instant.parse("2024-06-01T11:00:00Z"),
                customerEmail = "  ",
            )

        assertIs<ValidationResult.Invalid>(result)
    }

    @Test
    fun emailWithoutAtSignIsInvalid() {
        val (v, _) = validator()

        val result =
            v.validate(
                venueId = "venue-1",
                roomId = "room-1",
                startTime = Instant.parse("2024-06-01T10:00:00Z"),
                endTime = Instant.parse("2024-06-01T11:00:00Z"),
                customerEmail = "notanemail",
            )

        assertIs<ValidationResult.Invalid>(result)
    }

    // -----------------------------------------------------------------------
    // validateAndSave — confirm the booking is persisted on success
    // -----------------------------------------------------------------------

    @Test
    fun validateAndSavePersistsBookingSoSubsequentIdenticalRequestConflicts() {
        val (v, repo) = validator()

        val first =
            v.validateAndSave(
                venueId = "venue-1",
                roomId = "room-1",
                startTime = Instant.parse("2024-06-01T10:00:00Z"),
                endTime = Instant.parse("2024-06-01T11:00:00Z"),
                customerEmail = "a@hearth.com",
            )
        assertIs<ValidationResult.Valid>(first)

        val second =
            v.validateAndSave(
                venueId = "venue-1",
                roomId = "room-1",
                startTime = Instant.parse("2024-06-01T10:00:00Z"),
                endTime = Instant.parse("2024-06-01T11:00:00Z"),
                customerEmail = "b@hearth.com",
            )
        assertIs<ValidationResult.Invalid>(second)

        // Only one booking should be stored
        assertEquals(1, repo.findByRoom("venue-1", "room-1").size)
    }
}
