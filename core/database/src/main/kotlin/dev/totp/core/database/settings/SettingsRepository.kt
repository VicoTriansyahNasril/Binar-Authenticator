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
import dev.totp.core.model.ThemeMode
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
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDynamicColor(enabled: Boolean)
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
                themeMode = prefs[THEME_MODE].toEnum(defaults.themeMode),
                dynamicColor = prefs[DYNAMIC_COLOR] ?: defaults.dynamicColor,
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

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_MODE] = mode.name }
    }

    override suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[DYNAMIC_COLOR] = enabled }
    }

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val LOCK_TIMEOUT = stringPreferencesKey("lock_timeout")
        val CLIPBOARD_TIMEOUT = stringPreferencesKey("clipboard_timeout")

        inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
            this?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
    }
}
