package dev.totp.core.database.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.totp.core.model.AppSettings
import dev.totp.core.model.ClipboardTimeout
import dev.totp.core.model.LockTimeout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun setAppLockEnabled(enabled: Boolean)
    suspend fun setLockTimeout(timeout: LockTimeout)
    suspend fun setClipboardTimeout(timeout: ClipboardTimeout)
}

/** Non-secret preferences only; nothing here needs encryption. */
internal class DataStoreSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs ->
            val defaults = AppSettings()
            AppSettings(
                appLockEnabled = prefs[APP_LOCK] ?: defaults.appLockEnabled,
                lockTimeout = prefs[LOCK_TIMEOUT].toEnum(defaults.lockTimeout),
                clipboardTimeout = prefs[CLIPBOARD_TIMEOUT].toEnum(defaults.clipboardTimeout),
            )
        }
        .distinctUntilChanged()

    override suspend fun setAppLockEnabled(enabled: Boolean) {
        dataStore.edit { it[APP_LOCK] = enabled }
    }

    override suspend fun setLockTimeout(timeout: LockTimeout) {
        dataStore.edit { it[LOCK_TIMEOUT] = timeout.name }
    }

    override suspend fun setClipboardTimeout(timeout: ClipboardTimeout) {
        dataStore.edit { it[CLIPBOARD_TIMEOUT] = timeout.name }
    }

    private companion object {
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val LOCK_TIMEOUT = stringPreferencesKey("lock_timeout")
        val CLIPBOARD_TIMEOUT = stringPreferencesKey("clipboard_timeout")

        inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
            this?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
    }
}
