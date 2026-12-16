package com.ranna.callingassistant

import com.ranna.callingassistant.domain.model.CallSettings
import com.ranna.callingassistant.domain.model.CallingMode
import com.ranna.callingassistant.util.PhoneNumbers
import com.ranna.callingassistant.util.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumbersTest {

    @Test
    fun cleanForDial_keepsLeadingPlusAndDigits() {
        assertEquals("+201000000001", PhoneNumbers.cleanForDial("+20 100 000 0001"))
        assertEquals("01000000001", PhoneNumbers.cleanForDial("0100-000-0001"))
        assertEquals("123", PhoneNumbers.cleanForDial("(123)"))
    }

    @Test
    fun cleanForDial_allowsKeypadSymbolsAndRejectsShortNumbers() {
        assertEquals("*123#", PhoneNumbers.cleanForDial("*123#"))
        assertNull(PhoneNumbers.cleanForDial("12"))
        assertNull(PhoneNumbers.cleanForDial("   "))
        assertNull(PhoneNumbers.cleanForDial("+"))
    }

    @Test
    fun cleanContactNumber_rejectsSymbolsAndOverlongNumbers() {
        assertEquals("+201000000001", PhoneNumbers.cleanContactNumber("+20 (100) 000-0001"))
        assertNull(PhoneNumbers.cleanContactNumber("*123#"))
        assertNull(PhoneNumbers.cleanContactNumber("123456789012345678901"))
        assertNull(PhoneNumbers.cleanContactNumber("no digits"))
    }

    @Test
    fun dedupeKey_ignoresFormattingAndPlus() {
        assertEquals("201000000001", PhoneNumbers.dedupeKey("+20 100 000 0001"))
        assertEquals("201000000001", PhoneNumbers.dedupeKey("+20-100-000-0001"))
    }

    @Test
    fun initials_usesFirstTwoWords() {
        assertEquals("MA", PhoneNumbers.initials("Mohamed Ali"))
        assertEquals("R", PhoneNumbers.initials("Ranna"))
        assertEquals("#", PhoneNumbers.initials("   "))
    }

    @Test
    fun settings_sanitizeClampsToSafeRanges() {
        val low = CallSettings.sanitize(rings = 0, delaySeconds = 0, ringCycleSeconds = 0)
        assertEquals(CallSettings.MIN_RINGS, low.rings)
        assertEquals(CallSettings.MIN_DELAY_SECONDS, low.delaySeconds)
        assertEquals(CallSettings.MIN_RING_CYCLE_SECONDS, low.ringCycleSeconds)

        val high = CallSettings.sanitize(rings = 99, delaySeconds = 999, ringCycleSeconds = 99)
        assertEquals(CallSettings.MAX_RINGS, high.rings)
        assertEquals(CallSettings.MAX_DELAY_SECONDS, high.delaySeconds)
        assertEquals(CallSettings.MAX_RING_CYCLE_SECONDS, high.ringCycleSeconds)
    }

    @Test
    fun settings_defaultsMatchRequirement() {
        val defaults = CallSettings()
        assertEquals(3, defaults.rings)
        assertEquals(5, defaults.delaySeconds)
        assertEquals(4, defaults.ringCycleSeconds)
        assertEquals(12, defaults.estimatedRingSeconds)
        assertTrue(defaults.skipUnansweredOrFailed)
        assertFalse(defaults.autoContinueAfterAnswer)
        assertTrue(defaults.autoSpeakerphone)
        assertEquals(listOf(3, 4), CallSettings.SHORT_RING_OPTIONS)
    }

    @Test
    fun settings_shortRingingSupportsThreeOrFourRings() {
        val four = CallSettings.sanitize(rings = 4, ringCycleSeconds = 4)
        assertEquals(4, four.rings)
        assertEquals(16, four.estimatedRingSeconds)
        // Values outside 3..4 are clamped.
        assertEquals(4, CallSettings.sanitize(rings = 5).rings)
        assertEquals(3, CallSettings.sanitize(rings = 2).rings)
    }

    @Test
    fun callingMode_otherSwitchesGroupAndFromNameIsSafe() {
        assertEquals(CallingMode.FULL, CallingMode.SHORT.other)
        assertEquals(CallingMode.SHORT, CallingMode.FULL.other)
        assertEquals(CallingMode.FULL, CallingMode.fromName("full"))
        assertEquals(CallingMode.FULL, CallingMode.fromName("FULL"))
        assertEquals(CallingMode.SHORT, CallingMode.fromName("SHORT"))
        assertEquals(CallingMode.SHORT, CallingMode.fromName(null))
        assertEquals(CallingMode.SHORT, CallingMode.fromName("garbage"))
    }

    @Test
    fun durationFormatting() {
        assertEquals("0:00", TimeFormat.formatDuration(0))
        assertEquals("1:05", TimeFormat.formatDuration(65))
        assertEquals("1:00:01", TimeFormat.formatDuration(3601))
    }
}
