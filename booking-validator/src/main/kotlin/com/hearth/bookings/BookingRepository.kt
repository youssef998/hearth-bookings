package com.hearth.bookings

/**
 * Persistence contract for bookings.
 *
 * Keeping this as an interface allows the validator to be tested with an
 * in-memory store and deployed with a real database — without changing
 * any validation logic.
 */
interface BookingRepository {
    /**
     * Returns all bookings for a specific room within a venue.
     * Scoping by both [venueId] and [roomId] prevents room-id collisions
     * across different venues.
     */
    fun findByRoom(
        venueId: String,
        roomId: String,
    ): List<Booking>

    /** Persists a booking that has already been validated. */
    fun save(booking: Booking)
}

/**
 * In-memory implementation used in tests and local development.
 */
class InMemoryBookingRepository : BookingRepository {
    private val store = mutableListOf<Booking>()

    override fun findByRoom(
        venueId: String,
        roomId: String,
    ): List<Booking> = store.filter { it.venueId == venueId && it.roomId == roomId }

    override fun save(booking: Booking) {
        store.add(booking)
    }
}
