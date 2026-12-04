package com.bookmyturf.app.data

import org.junit.Assert.*
import org.junit.Test

class PaymentHistoryTest {
    private fun booking(id: String, amount: Double, status: BookingStatus) =
        Booking(id, "t", "Arena", "5 December 2026", "10:00 AM - 11:00 AM", 1, amount, status, "A", "DEMO_UPI", "DEMO_PAID", "TX-$id")

    @Test fun listsBothKindsAndLeavesCancelledOutOfTheTotal() {
        val entry = TournamentRegistration("r", "cup", "City Cup", Sport.FOOTBALL, "Team", "Cap", "9", 500, "TX-r", "DEMO_PAID", "CONFIRMED", "u")
        val items = paymentHistory(
            listOf(booking("1", 100.0, BookingStatus.CONFIRMED), booking("2", 50.0, BookingStatus.COMPLETED), booking("3", 70.0, BookingStatus.CANCELLED)),
            listOf(entry), emptyList()
        )
        assertEquals(listOf("TX-1", "TX-2", "TX-3", "TX-r"), items.map { it.transactionId })
        assertEquals(listOf(false, false, true, false), items.map { it.cancelled })
        assertEquals(650.0, totalPaid(items), 0.001)
    }
}
