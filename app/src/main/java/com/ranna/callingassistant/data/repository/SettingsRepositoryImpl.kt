package com.ranna.callingassistant.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ranna.callingassistant.domain.model.AppLanguage
import com.ranna.callingassistant.domain.model.CallSettings
import com.ranna.callingassistant.domain.repository.SettingsRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.rannaDataStore: DataStore<Preferences> by preferencesDataStore(name = "ranna_settings")

class SettingsRepositoryImpl(
    private val context: Context,
) : SettingsRepository {

    private object Keys {
        val RINGS = intPreferencesKey("rings")
        val DELAY_SECONDS = intPreferencesKey("delay_seconds")
        val RING_CYCLE_SECONDS = intPreferencesKey("ring_cycle_seconds")
        val SKIP_UNANSWERED_OR_FAILED = booleanPreferencesKey("skip_unanswered_or_failed")
        val AUTO_CONTINUE_AFTER_ANSWER = booleanPreferencesKey("auto_continue_after_answer")
        val AUTO_SPEAKERPHONE = booleanPreferencesKey("auto_speakerphone")
        val APP_LANGUAGE = stringPreferencesKey("app_language")

        /** v1 key, kept so existing users keep their answered-call behaviour after updating. */
        val LEGACY_PAUSE_WHEN_ANSWERED = booleanPreferencesKey("pause_when_answered")
    }

    private val preferencesFlow: Flow<Preferences> = context.rannaDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }

    override val settings: Flow<CallSettings> = preferencesFlow
        .map { preferences -> preferences.toSettings() }

    override val language: Flow<AppLanguage> = preferencesFlow
        .map { preferences -> preferences.toLanguage() }

    override suspend fun update(transform: (CallSettings) -> CallSettings) {
        context.rannaDataStore.edit { preferences ->
            val updated = transform(preferences.toSettings())
            preferences[Keys.RINGS] = updated.rings
            preferences[Keys.DELAY_SECONDS] = updated.delaySeconds
            preferences[Keys.RING_CYCLE_SECONDS] = updated.ringCycleSeconds
            preferences[Keys.SKIP_UNANSWERED_OR_FAILED] = updated.skipUnansweredOrFailed
            preferences[Keys.AUTO_CONTINUE_AFTER_ANSWER] = updated.autoContinueAfterAnswer
            preferences[Keys.AUTO_SPEAKERPHONE] = updated.autoSpeakerphone
            preferences.remove(Keys.LEGACY_PAUSE_WHEN_ANSWERED)
        }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        context.rannaDataStore.edit { preferences ->
            preferences[Keys.APP_LANGUAGE] = language.code
        }
    }

    override suspend fun reset() {
        // Language is intentionally preserved when resetting calling settings.
        update { CallSettings() }
    }

    private fun Preferences.toSettings(): CallSettings = CallSettings.sanitize(
        rings = this[Keys.RINGS] ?: CallSettings.DEFAULT_RINGS,
        delaySeconds = this[Keys.DELAY_SECONDS] ?: CallSettings.DEFAULT_DELAY_SECONDS,
        ringCycleSeconds = this[Keys.RING_CYCLE_SECONDS] ?: CallSettings.DEFAULT_RING_CYCLE_SECONDS,
        skipUnansweredOrFailed = this[Keys.SKIP_UNANSWERED_OR_FAILED] ?: true,
        autoContinueAfterAnswer = this[Keys.AUTO_CONTINUE_AFTER_ANSWER]
            ?: (this[Keys.LEGACY_PAUSE_WHEN_ANSWERED]?.let { !it } ?: false),
        autoSpeakerphone = this[Keys.AUTO_SPEAKERPHONE] ?: true,
    )

    private fun Preferences.toLanguage(): AppLanguage =
        AppLanguage.fromCode(this[Keys.APP_LANGUAGE]) ?: AppLanguage.systemDefault()
}
