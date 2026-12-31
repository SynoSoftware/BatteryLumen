package com.synosoftware.battery.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.synosoftware.battery.data.toEnumOr
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore by preferencesDataStore(name = "user_preferences")

enum class TemperatureUnit {
    CELSIUS,
    FAHRENHEIT,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class AppLanguage(val tag: String) {
    ENGLISH("en"),
    PORTUGUESE("pt"),
    GERMAN("de"),
    FRENCH("fr"),
}

/** The levels at which the alarm can ring. One press moves it by [TARGET_STEP_PERCENT]. */
val TARGET_PERCENTS = 50..100
const val TARGET_STEP_PERCENT = 5

data class UserPreferences(
    val targetChargePercent: Int = 85,
    /** Null when the user gave none; a stored value is always above zero. */
    val designCapacityMah: Int? = null,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val recordsInBackground: Boolean = true,
    /** Off until the person turns it on: a warning nobody asked for is noise. */
    val warnsAboutHeat: Boolean = false,
    /** True once the person closed the first-start note about recording. */
    val recordingNoteRead: Boolean = false,
)

class SettingsRepository(
    private val context: Context,
) {
    private val targetKey = intPreferencesKey("target_charge_percent")
    private val designCapacityKey = intPreferencesKey("design_capacity_mah")
    private val temperatureUnitKey = stringPreferencesKey("temperature_unit")
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val languageKey = stringPreferencesKey("app_language")
    private val recordsInBackgroundKey = booleanPreferencesKey("records_in_background")
    private val warnsAboutHeatKey = booleanPreferencesKey("warns_about_heat")
    private val recordingNoteReadKey = booleanPreferencesKey("recording_note_read")

    val preferences: Flow<UserPreferences> = context.userPreferencesDataStore.data.map { prefs ->
        prefs.toUserPreferences()
    }

    /** Moves the target from its stored value, so two quick presses count as two. */
    suspend fun moveTarget(byPercent: Int) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[targetKey] = (prefs.toUserPreferences().targetChargePercent + byPercent).coerceIn(TARGET_PERCENTS)
        }
    }

    suspend fun setDesignCapacityMah(capacityMah: Int?) {
        context.userPreferencesDataStore.edit { prefs ->
            if (capacityMah == null || capacityMah <= 0) {
                prefs.remove(designCapacityKey)
            } else {
                prefs[designCapacityKey] = capacityMah
            }
        }
    }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[temperatureUnitKey] = unit.name
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[languageKey] = language.name
        }
    }

    suspend fun setRecordsInBackground(records: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[recordsInBackgroundKey] = records
        }
    }

    suspend fun setWarnsAboutHeat(warns: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[warnsAboutHeatKey] = warns
        }
    }

    suspend fun setRecordingNoteRead() {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[recordingNoteReadKey] = true
        }
    }

    private fun Preferences.toUserPreferences(): UserPreferences {
        val defaults = UserPreferences()
        return UserPreferences(
            targetChargePercent = this[targetKey] ?: defaults.targetChargePercent,
            designCapacityMah = this[designCapacityKey]?.takeIf { it > 0 },
            temperatureUnit = this[temperatureUnitKey].toEnumOr(defaults.temperatureUnit),
            themeMode = this[themeModeKey].toEnumOr(defaults.themeMode),
            language = this[languageKey].toEnumOr(phoneLanguage()),
            recordsInBackground = this[recordsInBackgroundKey] ?: defaults.recordsInBackground,
            warnsAboutHeat = this[warnsAboutHeatKey] ?: defaults.warnsAboutHeat,
            recordingNoteRead = this[recordingNoteReadKey] ?: defaults.recordingNoteRead,
        )
    }

    /** The phone's language, or English when the app has no texts in it. */
    private fun phoneLanguage(): AppLanguage {
        val tag = context.resources.configuration.locales[0].language
        return AppLanguage.entries.firstOrNull { it.tag == tag } ?: AppLanguage.ENGLISH
    }
}
