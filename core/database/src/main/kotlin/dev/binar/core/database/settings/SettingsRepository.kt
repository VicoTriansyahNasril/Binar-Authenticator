package dev.binar.core.database.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.binar.core.model.AppSettings
import dev.binar.core.model.BackupStamp
import dev.binar.core.model.ClipboardTimeout
import dev.binar.core.model.LockTimeout
import dev.binar.core.model.SortOrder
import dev.binar.core.model.ThemeMode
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
    suspend fun setBlockScreenshots(enabled: Boolean)
    suspend fun setHideCodes(enabled: Boolean)
    suspend fun setSortOrder(order: SortOrder)
    suspend fun setGroupSections(enabled: Boolean)
    suspend fun setPinnedOnTop(enabled: Boolean)

    /** Finishes first-run onboarding, optionally turning the app lock on in the same write. */
    suspend fun completeOnboarding(appLockEnabled: Boolean)
    suspend fun recordBackup(stamp: BackupStamp)
}

/** Non-secret preferences only; nothing here needs encryption. */
internal class DataStoreSettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs ->
            val defaults = AppSettings()
            val backupAt = prefs[LAST_BACKUP_AT]
            AppSettings(
                appLockEnabled = prefs[APP_LOCK] ?: defaults.appLockEnabled,
                lockTimeout = prefs[LOCK_TIMEOUT].toEnum(defaults.lockTimeout),
                clipboardTimeout = prefs[CLIPBOARD_TIMEOUT].toEnum(defaults.clipboardTimeout),
                themeMode = prefs[THEME_MODE].toEnum(defaults.themeMode),
                blockScreenshots = prefs[BLOCK_SCREENSHOTS] ?: defaults.blockScreenshots,
                hideCodes = prefs[HIDE_CODES] ?: defaults.hideCodes,
                sortOrder = prefs[SORT_ORDER].toEnum(defaults.sortOrder),
                groupSections = prefs[GROUP_SECTIONS] ?: defaults.groupSections,
                pinnedOnTop = prefs[PINNED_ON_TOP] ?: defaults.pinnedOnTop,
                // Installs from before onboarding existed already have accounts or a lock set up.
                onboardingDone = prefs[ONBOARDING_DONE] ?: (prefs[APP_LOCK] != null),
                lastBackup = backupAt?.let { BackupStamp(it, prefs[LAST_BACKUP_COUNT] ?: 0) },
            )
        }
        .distinctUntilChanged()

    override suspend fun setAppLockEnabled(enabled: Boolean) = put(APP_LOCK, enabled)
    override suspend fun setLockTimeout(timeout: LockTimeout) = put(LOCK_TIMEOUT, timeout.name)
    override suspend fun setClipboardTimeout(timeout: ClipboardTimeout) = put(CLIPBOARD_TIMEOUT, timeout.name)
    override suspend fun setThemeMode(mode: ThemeMode) = put(THEME_MODE, mode.name)
    override suspend fun setBlockScreenshots(enabled: Boolean) = put(BLOCK_SCREENSHOTS, enabled)
    override suspend fun setHideCodes(enabled: Boolean) = put(HIDE_CODES, enabled)
    override suspend fun setSortOrder(order: SortOrder) = put(SORT_ORDER, order.name)
    override suspend fun setGroupSections(enabled: Boolean) = put(GROUP_SECTIONS, enabled)
    override suspend fun setPinnedOnTop(enabled: Boolean) = put(PINNED_ON_TOP, enabled)

    override suspend fun completeOnboarding(appLockEnabled: Boolean) {
        dataStore.edit {
            it[APP_LOCK] = appLockEnabled
            it[ONBOARDING_DONE] = true
        }
    }

    override suspend fun recordBackup(stamp: BackupStamp) {
        dataStore.edit {
            it[LAST_BACKUP_AT] = stamp.atMillis
            it[LAST_BACKUP_COUNT] = stamp.accountCount
        }
    }

    private suspend fun <T> put(key: Preferences.Key<T>, value: T) {
        dataStore.edit { it[key] = value }
    }

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val LOCK_TIMEOUT = stringPreferencesKey("lock_timeout")
        val CLIPBOARD_TIMEOUT = stringPreferencesKey("clipboard_timeout")
        val BLOCK_SCREENSHOTS = booleanPreferencesKey("block_screenshots")
        val HIDE_CODES = booleanPreferencesKey("hide_codes")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val GROUP_SECTIONS = booleanPreferencesKey("group_sections")
        val PINNED_ON_TOP = booleanPreferencesKey("pinned_on_top")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val LAST_BACKUP_COUNT = intPreferencesKey("last_backup_count")

        inline fun <reified E : Enum<E>> String?.toEnum(default: E): E =
            this?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: default
    }
}
