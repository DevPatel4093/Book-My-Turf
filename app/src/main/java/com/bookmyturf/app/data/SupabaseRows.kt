package com.bookmyturf.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.LocalTime

@Serializable
data class ProfileRow(
    val id: String,
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val location: String = "",
    @SerialName("is_admin") val isAdmin: Boolean = false,
    val disabled: Boolean = false
) {
    fun toProfile() = UserProfile(name, phone, email, location, id)
}

@Serializable
data class TurfRow(
    val id: String,
    val name: String,
    val city: String,
    val area: String,
    val sports: List<String>,
    @SerialName("price_per_hour") val pricePerHour: Int,
    val rating: Double = 0.0,
    @SerialName("distance_km") val distanceKm: Double = 0.0,
    val description: String = "",
    val facilities: List<String> = emptyList(),
    @SerialName("is_indoor") val isIndoor: Boolean = false,
    val active: Boolean = true,
    @SerialName("visual_seed") val visualSeed: Int = 0,
    @SerialName("image_urls") val imageUrls: List<String> = emptyList(),
    @SerialName("opening_hour") val openingHour: Int = 6,
    @SerialName("closing_hour") val closingHour: Int = 23
) {
    fun toTurf(favorite: Boolean) = Turf(
        id, name, city, area, sports.mapNotNull { runCatching { Sport.valueOf(it) }.getOrNull() },
        pricePerHour, rating, distanceKm, description, facilities, isIndoor = isIndoor, isFavorite = favorite,
        active = active, visualSeed = visualSeed, photoUris = imageUrls, openingHour = openingHour, closingHour = closingHour
    )

    companion object {
        fun from(t: Turf) = TurfRow(
            t.id, t.name, t.city, t.area, t.sports.map { it.name }, t.pricePerHour, t.rating, t.distanceKm,
            t.description, t.facilities, t.isIndoor, t.active, t.visualSeed,
            t.photoUris.map { it.trim() }.filter { it.isNotBlank() }.take(4), t.openingHour, t.closingHour
        )
    }
}

@Serializable
data class FavoriteRow(@SerialName("user_id") val userId: String, @SerialName("turf_id") val turfId: String)

private fun appDate(day: String) = LocalDate.parse(day).format(bookingDateFormat)
private fun appTime(hour: Int) = LocalTime.of(hour % 24, 0).format(slotTimeFormat)

@Serializable
data class BookingRow(
    val id: String,
    @SerialName("turf_id") val turfId: String,
    @SerialName("turf_name") val turfName: String,
    val day: String,
    @SerialName("start_hour") val startHour: Int,
    val duration: Int,
    val amount: Double,
    val status: String = "CONFIRMED",
    val customer: String = "Player",
    @SerialName("payment_method") val paymentMethod: String = "DEMO_UPI",
    @SerialName("payment_status") val paymentStatus: String = "DEMO_PAID",
    @SerialName("transaction_id") val transactionId: String = "",
    @SerialName("user_id") val userId: String = "",
    @SerialName("created_at") val createdAt: String = ""
) {
    private fun bookedOn() = runCatching { java.time.OffsetDateTime.parse(createdAt).atZoneSameInstant(java.time.ZoneId.of("Asia/Kolkata")).toLocalDate().toString() }.getOrDefault("")

    private fun shownStatus(): BookingStatus {
        val stored = runCatching { BookingStatus.valueOf(status) }.getOrDefault(BookingStatus.CONFIRMED)
        val ended = java.time.LocalDate.parse(day).atStartOfDay().plusHours((startHour + duration).toLong())
            .isBefore(java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Kolkata")))
        return if (stored == BookingStatus.CONFIRMED && ended) BookingStatus.COMPLETED else stored
    }

    fun toBooking() = Booking(
        id, turfId, turfName, appDate(day), "${appTime(startHour)} - ${appTime(startHour + duration)}", duration, amount,
        shownStatus(),
        customer, paymentMethod, paymentStatus, transactionId, userId, bookedOn()
    )
}

@Serializable
data class SlotRow(@SerialName("turf_id") val turfId: String, val day: String, val hour: Int, val price: Int, val state: String)

@Serializable
data class ReservationRow(@SerialName("turf_id") val turfId: String, val day: String, val hour: Int, val price: Int)

/** Slot changes keyed "turfId|5 December 2026", as the screens expect. A booking wins over an admin setting. */
fun mergeSlots(overrides: List<SlotRow>, reservations: List<ReservationRow>): Map<String, List<TurfSlot>> {
    val all = overrides.map { Triple(it.turfId to it.day, it.hour, it.price to SlotState.valueOf(it.state)) } +
        reservations.map { Triple(it.turfId to it.day, it.hour, it.price to SlotState.BOOKED) }
    return all.groupBy { "${it.first.first}|${appDate(it.first.second)}" }.mapValues { (_, slots) ->
        slots.associateBy { it.second }.values.sortedBy { it.second }.map { TurfSlot(appTime(it.second), it.third.first, it.third.second) }
    }
}

@Serializable
data class SettingsRow(@SerialName("accept_bookings") val acceptBookings: Boolean = true)

@Serializable
data class NotificationRow(
    val id: String,
    val title: String,
    val message: String,
    val unread: Boolean,
    val type: String,
    @SerialName("created_at") val createdAt: String = ""
) {
    fun toNotification() = AppNotification(id, title, message, createdAt.take(10), unread, type)
}

@Serializable
data class TournamentRow(
    val id: String,
    val name: String,
    val sport: String,
    val city: String,
    val venue: String,
    @SerialName("event_date") val date: String,
    @SerialName("registration_deadline") val registrationDeadline: String,
    @SerialName("team_size") val teamSize: Int,
    @SerialName("max_teams") val maxTeams: Int,
    @SerialName("entry_fee") val entryFee: Int,
    @SerialName("prize_pool") val prizePool: Int,
    val description: String = "",
    val rules: String = "",
    val active: Boolean = true,
    @SerialName("image_urls") val imageUrls: List<String> = emptyList()
) {
    fun toTournament() = Tournament(id, name, runCatching { Sport.valueOf(sport) }.getOrDefault(Sport.FOOTBALL), city, venue, date,
        registrationDeadline, teamSize, maxTeams, entryFee, prizePool, description, rules, active, imageUrls)

    companion object {
        fun from(t: Tournament) = TournamentRow(t.id, t.name.trim(), t.sport.name, t.city.trim(), t.venue.trim(), t.date, t.registrationDeadline,
            t.teamSize, t.maxTeams, t.entryFee, t.prizePool, t.description.trim(), t.rules.trim(), t.active, t.imageUrls)
    }
}

@Serializable
data class RegistrationRow(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("tournament_id") val tournamentId: String,
    @SerialName("tournament_name") val tournamentName: String,
    val sport: String,
    @SerialName("team_name") val teamName: String,
    @SerialName("captain_name") val captainName: String,
    @SerialName("captain_phone") val captainPhone: String,
    val amount: Int,
    @SerialName("transaction_id") val transactionId: String,
    @SerialName("payment_status") val paymentStatus: String = "DEMO_PAID",
    val status: String = "CONFIRMED"
) {
    fun toRegistration() = TournamentRegistration(id, tournamentId, tournamentName, runCatching { Sport.valueOf(sport) }.getOrDefault(Sport.FOOTBALL),
        teamName, captainName, captainPhone, amount, transactionId, paymentStatus, status, userId)
}

@Serializable
data class OfferRow(val id: String, val code: String, val detail: String, val active: Boolean = true)

@Serializable
data class ReviewRow(val id: String, @SerialName("turf_id") val turfId: String, val author: String, val stars: Int, val text: String, val published: Boolean = true)

/** Money from bookings made on each of the last seven days, oldest first. Cancelled ones do not count. */
fun lastSevenDays(bookings: List<Booking>, today: java.time.LocalDate): List<Int> = (6L downTo 0L).map { back ->
    val day = today.minusDays(back).toString()
    bookings.filter { it.status != BookingStatus.CANCELLED && it.bookedOn == day }.sumOf { it.amount }.toInt()
}
