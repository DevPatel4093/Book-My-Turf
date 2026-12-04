package com.bookmyturf.app.data

data class PaymentEntry(val title: String, val detail: String, val amount: Double, val transactionId: String, val cancelled: Boolean, val isTournament: Boolean)

fun paymentHistory(bookings: List<Booking>, registrations: List<TournamentRegistration>, tournaments: List<Tournament>): List<PaymentEntry> =
    bookings.map { PaymentEntry(it.turfName, "${it.date} · ${it.time}", it.amount, it.transactionId, it.status == BookingStatus.CANCELLED, false) } +
        registrations.map { r ->
            val date = tournaments.firstOrNull { it.id == r.tournamentId }?.date
                ?.let { runCatching { java.time.LocalDate.parse(it).format(bookingDateFormat) }.getOrDefault(it) }
            PaymentEntry(r.tournamentName, listOfNotNull("Team ${r.teamName}", date).joinToString(" · "), r.amount.toDouble(), r.transactionId, r.status == "CANCELLED", true)
        }

fun totalPaid(items: List<PaymentEntry>) = items.filterNot { it.cancelled }.sumOf { it.amount }
