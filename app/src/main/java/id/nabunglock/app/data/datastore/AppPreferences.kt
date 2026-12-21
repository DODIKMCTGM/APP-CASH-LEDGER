package id.nabunglock.app.data.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "nabung_lock_prefs")

class AppPreferences(private val context: Context) {

    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { it[KEY_ONBOARDING] ?: false }
    val pinHash: Flow<String> = context.dataStore.data.map { it[KEY_PIN_HASH] ?: "" }
    val pinSalt: Flow<String> = context.dataStore.data.map { it[KEY_PIN_SALT] ?: "" }
    val pinEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_PIN_ENABLED] ?: false }
    val appLockEnabled: Flow<Boolean> = context.dataStore.data.map { it[KEY_APP_LOCK_ENABLED] ?: false }
    val selectedProvince: Flow<String> = context.dataStore.data.map { it[KEY_PROVINCE] ?: "Jawa Timur" }
    val selectedRegency: Flow<String> = context.dataStore.data.map { it[KEY_REGENCY] ?: "Sidoarjo" }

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

    suspend fun isPinEnabledOnce(): Boolean = pinEnabled.first()
    suspend fun isAppLockEnabledOnce(): Boolean = appLockEnabled.first()
    suspend fun getPinSaltOnce(): String = pinSalt.first()
    suspend fun getPinHashOnce(): String = pinHash.first()
    suspend fun getRegionLabelOnce(): String = "${selectedProvince.first()} - ${selectedRegency.first()}"

    companion object {
        private val KEY_ONBOARDING = booleanPreferencesKey("onboarding_done")
        private val KEY_PIN_HASH = stringPreferencesKey("pin_hash")
        private val KEY_PIN_SALT = stringPreferencesKey("pin_salt")
        private val KEY_PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        private val KEY_APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        private val KEY_PROVINCE = stringPreferencesKey("province")
        private val KEY_REGENCY = stringPreferencesKey("regency")
    }
}
