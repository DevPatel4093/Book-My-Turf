package com.bookmyturf.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
