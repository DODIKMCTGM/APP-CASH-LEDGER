package id.nabunglock.app.data.datastore

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "nabung_lock_prefs")

class AppPreferences(private val context: Context) {

    private val syncPrefs by lazy {
        context.getSharedPreferences("nabung_lock_theme_cache", Context.MODE_PRIVATE)
    }

    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { it[KEY_ONBOARDING] ?: false }
    val pinHash: Flow<String> = context.dataStore.data.map { it[KEY_PIN_HASH] ?: "" }
    val pinSalt: Flow<String> = context.dataStore.data.map { it[KEY_PIN_SALT] ?: "" }
    val pinEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_PIN_ENABLED] ?: false }
    val appLockEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_APP_LOCK_ENABLED] ?: false }
    val selectedProvince: Flow<String> = context.dataStore.data.map { it[KEY_PROVINCE] ?: "Jawa Timur" }
    val selectedRegency: Flow<String> = context.dataStore.data.map { it[KEY_REGENCY] ?: "Sidoarjo" }
    val themeMode: Flow<String> = context.dataStore.data.map { it[KEY_THEME_MODE] ?: THEME_SYSTEM }

    suspend fun setOnboardingDone(done: Boolean) {
        context.dataStore.edit { it[KEY_ONBOARDING] = done }
    }

    suspend fun savePin(saltBase64: String, hashBase64: String) {
        context.dataStore.edit {
            it[KEY_PIN_SALT] = saltBase64
            it[KEY_PIN_HASH] = hashBase64
            it[KEY_PIN_ENABLED] = true
        }
    }

    suspend fun clearPin() {
        context.dataStore.edit {
            it[KEY_PIN_SALT] = ""
            it[KEY_PIN_HASH] = ""
            it[KEY_PIN_ENABLED] = false
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setRegion(province: String, regency: String) {
        context.dataStore.edit {
            it[KEY_PROVINCE] = province
            it[KEY_REGENCY] = regency
        }
    }

    suspend fun setThemeMode(mode: String) {
        syncPrefs.edit().putString("theme_mode", mode).apply()
        context.dataStore.edit { it[KEY_THEME_MODE] = mode }
        applyThemeMode(mode)
    }

    fun getThemeModeSync(): String = syncPrefs.getString("theme_mode", THEME_SYSTEM) ?: THEME_SYSTEM

    suspend fun isPinEnabledOnce(): Boolean = pinEnabled.first()
    suspend fun isAppLockEnabledOnce(): Boolean = appLockEnabled.first()
    suspend fun getPinSaltOnce(): String = pinSalt.first()
    suspend fun getPinHashOnce(): String = pinHash.first()
    suspend fun getRegionLabelOnce(): String = "${selectedProvince.first()} - ${selectedRegency.first()}"
    suspend fun getThemeModeOnce(): String = themeMode.first()

    companion object {
        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        private val KEY_ONBOARDING = booleanPreferencesKey("onboarding_done")
        private val KEY_PIN_HASH = stringPreferencesKey("pin_hash")
        private val KEY_PIN_SALT = stringPreferencesKey("pin_salt")
        private val KEY_PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        private val KEY_APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        private val KEY_PROVINCE = stringPreferencesKey("province")
        private val KEY_REGENCY = stringPreferencesKey("regency")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")

        fun applyThemeMode(mode: String) {
            val nightMode = when (mode) {
                THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
                THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
            AppCompatDelegate.setDefaultNightMode(nightMode)
        }
    }
}
