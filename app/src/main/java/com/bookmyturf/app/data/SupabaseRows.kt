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
    fun toProfile() = UserProfile(name, phone, email, location)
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
    @SerialName("transaction_id") val transactionId: String = ""
) {
    fun toBooking() = Booking(
        id, turfId, turfName, appDate(day), "${appTime(startHour)} - ${appTime(startHour + duration)}", duration, amount,
        runCatching { BookingStatus.valueOf(status) }.getOrDefault(BookingStatus.CONFIRMED),
        customer, paymentMethod, paymentStatus, transactionId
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
