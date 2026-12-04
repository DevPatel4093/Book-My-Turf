package com.bookmyturf.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SupabaseRowsTest {
    @Test fun profileRowMapsToUserProfile() {
        val row = ProfileRow(id = "u1", name = "A", phone = "9", email = "a@x.com", location = "V")
        assertEquals(UserProfile("A", "9", "a@x.com", "V", "u1"), row.toProfile())
    }

    @Test fun turfRowMapsToTurf() {
        val row = TurfRow(id = "t1", name = "N", city = "C", area = "A", sports = listOf("CRICKET", "KABADDI"),
            pricePerHour = 800, rating = 4.5, imageUrls = listOf("https://x/y.jpg"), openingHour = 7, closingHour = 22)
        val turf = row.toTurf(favorite = true)
        assertEquals(listOf(Sport.CRICKET), turf.sports)
        assertEquals(true, turf.isFavorite)
        assertEquals(listOf("https://x/y.jpg"), turf.photoUris)
        assertEquals(7, turf.openingHour)
        assertEquals(row, TurfRow.from(turf).copy(sports = row.sports))
    }

    @Test fun bookingRowUsesAppDateAndTimeLabels() {
        val booking = BookingRow(id = "BMT-1", turfId = "t1", turfName = "N", day = "2026-12-05", startHour = 11, duration = 2, amount = 2383.6, status = "CANCELLED").toBooking()
        assertEquals("5 December 2026", booking.date)
        assertEquals("11:00 AM - 01:00 PM", booking.time)
        assertEquals(BookingStatus.CANCELLED, booking.status)
        assertEquals("2026-12-05", bookingDate(booking.date).toString())
    }

    @Test fun reservedHourOverridesAdminSlot() {
        val merged = mergeSlots(
            listOf(SlotRow("t1", "2026-12-05", 9, 500, "BLOCKED"), SlotRow("t1", "2026-12-05", 10, 700, "AVAILABLE")),
            listOf(ReservationRow("t1", "2026-12-05", 10, 700))
        )
        assertEquals(
            listOf(TurfSlot("09:00 AM", 500, SlotState.BLOCKED), TurfSlot("10:00 AM", 700, SlotState.BOOKED)),
            merged["t1|5 December 2026"]
        )
    }

    @Test fun tournamentRowRoundTrips() {
        val tournament = sampleTournaments().first()
        assertEquals(tournament, TournamentRow.from(tournament).toTournament())
    }
}
