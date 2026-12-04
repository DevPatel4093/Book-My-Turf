package com.bookmyturf.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SupabaseRowsTest {
    @Test fun profileRowMapsToUserProfile() {
        val row = ProfileRow(id = "u1", name = "A", phone = "9", email = "a@x.com", location = "V")
        assertEquals(UserProfile("A", "9", "a@x.com", "V"), row.toProfile())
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
}
