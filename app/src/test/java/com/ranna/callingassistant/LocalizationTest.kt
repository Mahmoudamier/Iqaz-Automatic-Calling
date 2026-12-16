package com.ranna.callingassistant

import com.ranna.callingassistant.domain.model.AppLanguage
import com.ranna.callingassistant.domain.model.CallOutcome
import com.ranna.callingassistant.domain.model.CallingMode
import com.ranna.callingassistant.domain.model.ContactAttemptStatus
import com.ranna.callingassistant.domain.model.FinishKind
import com.ranna.callingassistant.domain.model.PauseReason
import com.ranna.callingassistant.domain.model.SessionError
import com.ranna.callingassistant.domain.model.SessionStatus
import com.ranna.callingassistant.i18n.AppStrings
import com.ranna.callingassistant.i18n.appStrings
import com.ranna.callingassistant.i18n.fmt
import com.ranna.callingassistant.i18n.localizeHistoryText
import com.ranna.callingassistant.i18n.localized
import com.ranna.callingassistant.i18n.localizedStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalizationTest {

    private val english = appStrings(AppLanguage.ENGLISH)
    private val arabic = appStrings(AppLanguage.ARABIC)

    private fun collect(value: Any?, path: String, out: MutableList<Pair<String, String>>) {
        when {
            value is String -> out += path to value
            value is AppLanguage || value == null -> Unit
            value.javaClass.name.startsWith("com.ranna.callingassistant.i18n") -> {
                value.javaClass.declaredFields.forEach { field ->
                    field.isAccessible = true
                    collect(field.get(value), "$path.${field.name}", out)
                }
            }
        }
    }

    private fun flatten(strings: AppStrings): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        collect(strings, "root", out)
        return out
    }

    @Test
    fun everyStringIsPresentAndNonBlankInBothLanguages() {
        val en = flatten(english)
        val ar = flatten(arabic)
        assertTrue("expected a substantial string table", en.size > 150)
        assertEquals(en.size, ar.size)
        assertEquals(en.map { it.first }, ar.map { it.first })
        en.forEach { (key, text) -> assertTrue("English $key is blank", text.isNotBlank()) }
        ar.forEach { (key, text) -> assertTrue("Arabic $key is blank", text.isNotBlank()) }
    }

    @Test
    fun arabicTableIsActuallyArabicForUserFacingText() {
        val arabicLetter = Regex("[\\u0600-\\u06FF]")
        val arabicSamples = listOf(
            arabic.common.appName,
            arabic.tabs.contacts,
            arabic.contacts.startCalling,
            arabic.contacts.groupShortTitle,
            arabic.contacts.groupFullTitle,
            arabic.session.pauseButton,
            arabic.session.stopButton,
            arabic.session.speakerChipOn,
            arabic.settings.languageTitle,
            arabic.settings.speakerTitle,
            arabic.settings.continueTitle,
            arabic.setup.step1Title,
            arabic.inCall.speakerOn,
            arabic.inCall.earpiece,
            arabic.importSheet.title,
            arabic.dialer.title,
            arabic.history.outcomeAnswered,
            arabic.messages.contactRemoved,
        )
        arabicSamples.forEach { text ->
            assertTrue("Expected Arabic script in: $text", arabicLetter.containsMatchIn(text))
        }
        val englishSamples = listOf(
            english.common.appName,
            english.tabs.contacts,
            english.contacts.startCalling,
            english.session.speakerChipOn,
            english.settings.languageTitle,
            english.inCall.speakerOn,
            english.history.outcomeAnswered,
        )
        englishSamples.forEach { text ->
            assertFalse("English text must not contain Arabic script: $text", arabicLetter.containsMatchIn(text))
        }
        assertNotEquals(english.contacts.groupShortTitle, arabic.contacts.groupShortTitle)
        assertNotEquals(english.settings.speakerSubtitle, arabic.settings.speakerSubtitle)
    }

    @Test
    fun technicalTokensStayInLatinScript() {
        assertTrue(arabic.setup.step1Desc.contains("CALL_PHONE"))
        assertTrue(arabic.setup.step1Desc.contains("READ_PHONE_STATE"))
        assertTrue(arabic.setup.step1Desc.contains("ANSWER_PHONE_CALLS"))
        assertTrue(arabic.settings.howBullet5.contains("VoLTE"))
    }

    @Test
    fun fmtReplacesPositionalPlaceholders() {
        assertEquals("Rings 4 · 12s", fmt("{0} {1} · {2}", "Rings", 4, "12s"))
        assertEquals("no placeholders", fmt("no placeholders"))
        assertEquals("a  b", fmt("a {0} b", null))
    }

    @Test
    fun historyCodesAreTranslatedInBothLanguages() {
        assertEquals(
            "No answer after 3 estimated rings",
            localizeHistoryText("no_answer_short:3:1", english),
        )
        assertEquals(
            "No answer after 4 rings",
            localizeHistoryText("no_answer_short:4:0", english),
        )
        assertEquals("Line busy", localizeHistoryText("busy", english))
        assertEquals("Could not end the call after 4 rings. Check the default phone app role.", localizeHistoryText("failed_hangup:4", english))
        assertEquals("Could not end the call. Check the default phone app role.", localizeHistoryText("failed_hangup_full", english))
        assertEquals("No answer — ended by the 15-minute safety limit", localizeHistoryText("full_safety_timeout", english))

        val arabicShort = localizeHistoryText("no_answer_short:3:1", arabic)!!
        assertTrue(arabicShort.contains("3"))
        assertNotEquals(localizeHistoryText("no_answer_short:3:1", english), arabicShort)
        assertNotEquals(localizeHistoryText("busy", english), localizeHistoryText("busy", arabic))
        assertNull(localizeHistoryText(null, arabic))
        assertNull(localizeHistoryText("  ", arabic))
    }

    @Test
    fun legacyV1EnglishHistoryStringsAreTranslated() {
        assertEquals(
            "No answer after 3 estimated rings",
            localizeHistoryText("No answer after 3 estimated rings", english),
        )
        val legacyInArabic = localizeHistoryText("No answer after 3 estimated rings", arabic)!!
        assertNotEquals("No answer after 3 estimated rings", legacyInArabic)
        assertTrue(legacyInArabic.contains("3"))

        assertEquals("Call answered", localizeHistoryText("Call answered", english))
        assertEquals(arabic.history.rCallAnsweredLegacy, localizeHistoryText("Call answered", arabic))
        assertEquals(arabic.history.rBusy, localizeHistoryText("Line busy", arabic))
        assertEquals(arabic.history.rEndedByStopNote, localizeHistoryText("Ended by pressing Stop", arabic))
        // Unknown free text is preserved instead of being dropped.
        assertEquals("Custom note", localizeHistoryText("Custom note", arabic))
    }

    @Test
    fun sessionStatusesAreLocalized() {
        val fullRinging = SessionStatus.Ringing(
            mode = CallingMode.FULL,
            estimated = false,
            ringsDone = 0,
            ringsTarget = 0,
            elapsedSeconds = 27,
        )
        assertEquals("Ringing… 27s", fullRinging.localized(english))
        assertTrue(fullRinging.localized(arabic).contains("27"))

        val shortEstimated = SessionStatus.Ringing(
            mode = CallingMode.SHORT,
            estimated = true,
            ringsDone = 1,
            ringsTarget = 3,
            elapsedSeconds = 4,
        )
        assertEquals("Ringing… (estimated)", shortEstimated.localized(english))

        val paused = SessionStatus.Paused(PauseReason.ANSWERED, "Mama")
        assertEquals("Call with Mama ended. Tap Resume to continue.", paused.localized(english))
        assertTrue(paused.localized(arabic).contains("Mama"))

        val finished = SessionStatus.Finished(
            kind = FinishKind.COMPLETED,
            completed = 3,
            total = 4,
            answered = 1,
            noAnswer = 2,
            failed = 0,
            cancelled = 0,
        )
        val finishedEn = finished.localized(english)
        assertTrue(finishedEn.startsWith("Finished 3 of 4 contacts"))
        assertTrue(finishedEn.contains("1 answered"))
        assertTrue(finishedEn.contains("2 no answer"))
        assertFalse(finishedEn.contains("failed"))
        assertNotEquals(finishedEn, finished.localized(arabic))

        val failure = SessionStatus.Failure(SessionError.HangupFailed(4), detail = null)
        assertEquals(
            "Could not end the call after 4 rings. Check the default phone app role.",
            failure.localized(english),
        )
        val fullFailure = SessionStatus.Failure(SessionError.HangupFailedFull, detail = null)
        assertEquals("Could not end the call. Check the default phone app role.", fullFailure.localized(english))
        assertNotEquals(fullFailure.localized(english), fullFailure.localized(arabic))

        val detailFailure = SessionStatus.Failure(SessionError.Unexpected(null), detail = "boom")
        assertEquals("Session stopped unexpectedly. (boom)", detailFailure.localized(english))
    }

    @Test
    fun domainLabelsAreLocalized() {
        assertEquals("Answered", CallOutcome.ANSWERED.localized(english))
        assertEquals(arabic.history.outcomeAnswered, CallOutcome.ANSWERED.localized(arabic))
        assertEquals("Short ringing", CallingMode.SHORT.localized(english))
        assertEquals("Full ringing", CallingMode.FULL.localized(english))
        assertEquals(arabic.history.modeFull, CallingMode.FULL.localized(arabic))
        assertEquals("Calling…", ContactAttemptStatus.IN_PROGRESS.localized(english))
        assertEquals(arabic.contacts.statusAnswered, ContactAttemptStatus.ANSWERED.localized(arabic))
    }

    @Test
    fun languageMetadataIsCorrect() {
        assertEquals("en", AppLanguage.ENGLISH.code)
        assertEquals("ar", AppLanguage.ARABIC.code)
        assertFalse(AppLanguage.ENGLISH.isRtl)
        assertTrue(AppLanguage.ARABIC.isRtl)
        assertEquals(AppLanguage.ARABIC, AppLanguage.fromCode("ar"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromCode("en"))
        assertNull(AppLanguage.fromCode("fr"))
        assertEquals(AppLanguage.ARABIC, AppLanguage.ENGLISH.let { AppLanguage.ARABIC })
    }
}
