package com.bookmyturf.app.ui

import com.bookmyturf.app.data.*
import org.junit.Assert.*
import org.junit.Test

class BugFixTest {
    @Test fun atMostFourHoursCanBeSelected() {
        val slots = (10..15).map { TurfSlot("$it", 800, SlotState.AVAILABLE) }
        val draft = (0..3).fold(emptyList<TurfSlot>()) { chosen, i -> chosen + slots[i] }
        assertFalse(canAddSlot(draft))
        assertTrue(canAddSlot(draft.dropLast(1)))
    }

    private fun row(day: String, status: String = "CONFIRMED") =
        BookingRow(id = "B", turfId = "t", turfName = "N", day = day, startHour = 11, duration = 1, amount = 1.0, status = status)

    @Test fun pastBookingShowsAsPlayed() {
        assertEquals(BookingStatus.COMPLETED, row("2020-01-01").toBooking().status)
        assertEquals(BookingStatus.CONFIRMED, row("2999-01-01").toBooking().status)
        assertEquals(BookingStatus.CANCELLED, row("2020-01-01", "CANCELLED").toBooking().status)
    }
}
