package com.bookmyturf.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FirstGameOfferTest {
    private val offer = listOf(VenueOffer("first", "FIRSTGAME", "d", true))
    private fun booking(status: BookingStatus) = Booking("1", "t", "A", "5 December 2026", "10:00 AM - 11:00 AM", 1, 1.0, status)

    @Test fun onlyTheFirstBookingGetsTwentyPercent() {
        assertEquals(200.0, firstGameDiscount(1000.0, emptyList(), offer), 0.001)
        assertEquals(200.0, firstGameDiscount(1000.0, listOf(booking(BookingStatus.CANCELLED)), offer), 0.001)
        assertEquals(0.0, firstGameDiscount(1000.0, listOf(booking(BookingStatus.COMPLETED)), offer), 0.001)
        assertEquals(0.0, firstGameDiscount(1000.0, emptyList(), offer.map { it.copy(active = false) }), 0.001)
    }
}
