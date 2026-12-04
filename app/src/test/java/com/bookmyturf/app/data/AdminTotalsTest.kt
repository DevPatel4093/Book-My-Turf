package com.bookmyturf.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AdminTotalsTest {
    private fun row(id: String, createdAt: String, amount: Double, status: String = "CONFIRMED") =
        BookingRow(id = id, turfId = "t", turfName = "N", day = "2999-01-01", startHour = 11, duration = 1, amount = amount, status = status,
            userId = "u1", createdAt = createdAt).toBooking()

    @Test fun lastSevenDaysCountsByTheDayTheBookingWasMade() {
        val bookings = listOf(
            row("a", "2026-12-04T05:00:00+00:00", 100.0),
            // 20:00 UTC is already the next day in India.
            row("b", "2026-12-02T20:00:00+00:00", 40.0),
            row("c", "2026-12-04T05:00:00+00:00", 999.0, "CANCELLED")
        )
        assertEquals(listOf(0, 0, 0, 0, 0, 40, 100), lastSevenDays(bookings, java.time.LocalDate.parse("2026-12-04")))
        assertEquals("u1", bookings[0].userId)
    }
}
