package com.bookmyturf.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileEditTest {
    @Test fun acceptsNameAndTenDigitNumber() = assertNull(profileEditError("Asha Patel", "9876543210"))

    @Test fun rejectsShortNameAndWrongNumber() {
        assertEquals("Enter your name.", profileEditError(" A ", "9876543210"))
        assertEquals("Enter a 10-digit mobile number.", profileEditError("Asha", "98765"))
        assertEquals("Enter a 10-digit mobile number.", profileEditError("Asha", "98765abcde"))
    }
}
