package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.DEFAULT_BG_THEME_ID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

private val Context.pinDataStore: DataStore<Preferences> by preferencesDataStore(name = "our_memories_prefs")

data class LocalPrefsState(
    val pinHash: String = "",
    val pinSalt: String = "",
    val recoveryQuestion: String = "",
    val recoveryAnswerHash: String = "",
    val bgThemeId: String = DEFAULT_BG_THEME_ID,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val reminderSecondEnabled: Boolean = true,
    val reminderSkipIfDone: Boolean = true,
    val cachedLastUploadDate: String = "",
    val cachedStreakCount: Int = 0,
    val cachedPartnerName: String = "",
    val biometricEnabled: Boolean = false,
) {
    val isPinConfigured: Boolean get() = pinHash.isNotBlank() && pinSalt.isNotBlank()
    val hasRecoveryQuestion: Boolean get() = recoveryQuestion.isNotBlank() && recoveryAnswerHash.isNotBlank()
    val formattedReminderTime: String get() = String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute)
}

class PinPreferences(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val RECOVERY_QUESTION = stringPreferencesKey("recovery_question")
        val RECOVERY_ANSWER_HASH = stringPreferencesKey("recovery_answer_hash")
        val BG_THEME_ID = stringPreferencesKey("bg_theme_id")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val REMINDER_SECOND_ENABLED = booleanPreferencesKey("reminder_second_enabled")
        val REMINDER_SKIP_IF_DONE = booleanPreferencesKey("reminder_skip_if_done")
        val CACHED_LAST_UPLOAD_DATE = stringPreferencesKey("cached_last_upload_date")
        val CACHED_STREAK_COUNT = intPreferencesKey("cached_streak_count")
        val CACHED_PARTNER_NAME = stringPreferencesKey("cached_partner_name")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
    }

    val stateFlow: Flow<LocalPrefsState> = appContext.pinDataStore.data.map { prefs ->
        LocalPrefsState(
            pinHash = prefs[Keys.PIN_HASH].orEmpty(),
            pinSalt = prefs[Keys.PIN_SALT].orEmpty(),
            recoveryQuestion = prefs[Keys.RECOVERY_QUESTION].orEmpty(),
            recoveryAnswerHash = prefs[Keys.RECOVERY_ANSWER_HASH].orEmpty(),
            bgThemeId = prefs[Keys.BG_THEME_ID] ?: DEFAULT_BG_THEME_ID,
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            reminderHour = (prefs[Keys.REMINDER_HOUR] ?: 20).coerceIn(0, 23),
            reminderMinute = (prefs[Keys.REMINDER_MINUTE] ?: 0).coerceIn(0, 59),
            reminderSecondEnabled = prefs[Keys.REMINDER_SECOND_ENABLED] ?: true,
            reminderSkipIfDone = prefs[Keys.REMINDER_SKIP_IF_DONE] ?: true,
            cachedLastUploadDate = prefs[Keys.CACHED_LAST_UPLOAD_DATE].orEmpty(),
            cachedStreakCount = (prefs[Keys.CACHED_STREAK_COUNT] ?: 0).coerceAtLeast(0),
            cachedPartnerName = prefs[Keys.CACHED_PARTNER_NAME].orEmpty(),
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
        )
    }

    suspend fun getSnapshot(): LocalPrefsState = stateFlow.first()

    suspend fun savePin(pin: String) {
        val salt = generateSalt()
        val hash = sha256Hex("$salt:$pin")
        appContext.pinDataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_HASH] = hash
        }
    }

    fun verifyPin(pin: String, state: LocalPrefsState): Boolean {
        if (!state.isPinConfigured) return false
        return sha256Hex("${state.pinSalt}:$pin") == state.pinHash
    }

    suspend fun saveRecovery(question: String, rawAnswer: String) {
        val normalized = normalizeAnswer(rawAnswer)
        val answerHash = sha256Hex("recovery:$normalized")
        appContext.pinDataStore.edit { prefs ->
            prefs[Keys.RECOVERY_QUESTION] = question.trim()
            prefs[Keys.RECOVERY_ANSWER_HASH] = answerHash
        }
    }

    fun verifyRecoveryAnswer(rawAnswer: String, state: LocalPrefsState): Boolean {
        if (!state.hasRecoveryQuestion) return false
        val normalized = normalizeAnswer(rawAnswer)
        return sha256Hex("recovery:$normalized") == state.recoveryAnswerHash
    }

    suspend fun saveBgTheme(themeId: String) {
        appContext.pinDataStore.edit { prefs ->
            prefs[Keys.BG_THEME_ID] = themeId
        }
    }

    suspend fun saveReminderSettings(
        enabled: Boolean,
        hour: Int,
        minute: Int,
        secondEnabled: Boolean = true,
        skipIfDone: Boolean = true,
    ) {
        appContext.pinDataStore.edit { prefs ->
            prefs[Keys.REMINDER_ENABLED] = enabled
            prefs[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
            prefs[Keys.REMINDER_SECOND_ENABLED] = secondEnabled
            prefs[Keys.REMINDER_SKIP_IF_DONE] = skipIfDone
        }
    }

    suspend fun syncStreakContext(
        lastUploadDate: String,
        streakCount: Int,
        partnerName: String,
    ) {
        appContext.pinDataStore.edit { prefs ->
            if (lastUploadDate.isNotBlank()) prefs[Keys.CACHED_LAST_UPLOAD_DATE] = lastUploadDate
            prefs[Keys.CACHED_STREAK_COUNT] = streakCount.coerceAtLeast(0)
            prefs[Keys.CACHED_PARTNER_NAME] = partnerName.take(40)
        }
    }

    suspend fun saveBiometricEnabled(enabled: Boolean) {
        appContext.pinDataStore.edit { prefs ->
            prefs[Keys.BIOMETRIC_ENABLED] = enabled
        }
    }

    suspend fun resetPinAndRecovery() {
        appContext.pinDataStore.edit { prefs ->
            prefs.remove(Keys.PIN_HASH)
            prefs.remove(Keys.PIN_SALT)
            prefs.remove(Keys.RECOVERY_QUESTION)
            prefs.remove(Keys.RECOVERY_ANSWER_HASH)
            prefs.remove(Keys.BIOMETRIC_ENABLED)
        }
    }

    private fun normalizeAnswer(raw: String): String =
        raw.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

    private fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
