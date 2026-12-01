package dev.totp.core.designsystem

import dev.totp.core.designsystem.component.groupOtp
import dev.totp.core.designsystem.component.remainingMillis
import dev.totp.core.designsystem.component.remainingSeconds
import dev.totp.core.designsystem.component.spokenOtp
import org.junit.Assert.assertEquals
import org.junit.Test

class OtpFormattingTest {

    @Test
    fun groupsSixAndEightDigitCodes() {
        assertEquals("123 456", groupOtp("123456"))
        assertEquals("1234 5678", groupOtp("12345678"))
        assertEquals("123 4567", groupOtp("1234567"))
    }

    @Test
    fun spokenForm_readsDigitsIndividually() {
        assertEquals("0 1 2, 3 4 5", spokenOtp("012345"))
    }

    @Test
    fun remainingTime_countsDownWithinStep() {
        assertEquals(30_000L, remainingMillis(0L, 30))
        assertEquals(1L, remainingMillis(29_999L, 30))
        assertEquals(30, remainingSeconds(0L, 30))
        assertEquals(1, remainingSeconds(29_001L, 30))
        assertEquals(5, remainingSeconds(25_000L, 30))
    }
}
