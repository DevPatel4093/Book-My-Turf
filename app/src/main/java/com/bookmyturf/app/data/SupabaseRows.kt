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
