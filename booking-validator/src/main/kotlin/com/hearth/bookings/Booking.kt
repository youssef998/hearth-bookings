package com.hearth.bookings

import java.time.Instant

/**
 * Represents a single room booking at a Hearth venue.
 *
 * @property id Unique identifier for this booking.
 * @property venueId The venue this booking belongs to.
 * @property roomId The specific room within the venue being booked.
 * @property startTime When the booking begins (inclusive).
 * @property endTime When the booking ends (exclusive — a booking ending at 13:00
 *   does not conflict with one starting at 13:00).
 * @property customerEmail Contact email for the customer who made the booking.
 */
data class Booking(
    val id: String,
    val venueId: String,
    val roomId: String,
    val startTime: Instant,
    val endTime: Instant,
    val customerEmail: String,
)
