package com.bookmyturf.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SupabaseRowsTest {
    @Test fun profileRowMapsToUserProfile() {
        val row = ProfileRow(id = "u1", name = "A", phone = "9", email = "a@x.com", location = "V")
        assertEquals(UserProfile("A", "9", "a@x.com", "V"), row.toProfile())
    }
}
