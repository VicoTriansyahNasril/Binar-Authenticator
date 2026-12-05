package dev.binar.authenticator

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.binar.authenticator.lock.AppLockController
import dev.binar.authenticator.navigation.BinarApp
import dev.binar.authenticator.splash.BinarSplash
import dev.binar.core.crypto.auth.DeviceAuthenticators
import dev.binar.core.crypto.auth.LockAvailability
import dev.binar.core.database.repository.AccountRepository
import dev.binar.core.database.settings.SettingsRepository
import dev.binar.core.designsystem.theme.BinarTheme
import dev.binar.core.model.AppSettings
import dev.binar.core.model.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject

/** FragmentActivity because BiometricPrompt hosts its UI in a fragment. */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var appLock: AppLockController

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var accountRepository: AccountRepository

    private lateinit var biometricPrompt: BiometricPrompt
    private val lockMessage = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Until settings are read, assume the safe default (screenshots blocked).
        applySecureWindow(true)

        // Must be created before the activity is STARTED (registers a lifecycle observer).
        biometricPrompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), promptCallback)

        setContent {
            // Null until the first read from disk (a few ms); the splash covers that time.
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
            val current = settings ?: AppSettings()
            val darkTheme = when (current.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // The animated splash plays once per launch (not after rotation).
            var splashDone by rememberSaveable { mutableStateOf(false) }
            // Keep system-bar icon contrast in sync with the in-app theme, not just the OS one;
            // the splash is ink in every theme, so its icons are always light.
            val darkBars = darkTheme || !splashDone
            DisposableEffect(darkBars) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkBars },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkBars },
                )
                onDispose { }
            }
            val screenshotsBlocked = settings?.blockScreenshots != false && BuildConfig.SECURE_WINDOW
            LaunchedEffect(screenshotsBlocked) { applySecureWindow(screenshotsBlocked) }

            var showWelcome by rememberSaveable { mutableStateOf<Boolean?>(null) }
            LaunchedEffect(Unit) { if (showWelcome == null) showWelcome = needsWelcome() }

            BinarTheme(darkTheme = darkTheme) {
                val welcome = showWelcome
                if (!splashDone || welcome == null || settings == null) {
                    BinarSplash(onFinished = { splashDone = true })
                } else {
                    val lockState by appLock.state.collectAsStateWithLifecycle()
                    val message by lockMessage
                    BinarApp(
                        showWelcome = welcome,
                        settings = current,
                        screenshotsBlocked = screenshotsBlocked,
                        lockState = lockState,
                        lockMessage = message,
                        onUnlockRequest = ::requestUnlock,
                        onLockCancel = { moveTaskToBack(true) },
                        onLockNow = appLock::lockNow,
                        onCompleteOnboarding = ::completeOnboarding,
                        onExit = ::finish,
                        consumeAutoPrompt = appLock::consumeAutoPrompt,
                    )
                }
            }
        }
    }

    /**
     * Welcome shows on a fresh install only. Installs from before onboarding existed (they
     * already hold accounts) are marked done silently, keeping their lock setting.
     */
    private suspend fun needsWelcome(): Boolean {
        val settings = settingsRepository.settings.first()
        if (settings.onboardingDone) return false
        val vault = accountRepository.snapshot()
        val fresh = vault.accounts.isEmpty() && vault.unreadableCount == 0 && !vault.loadFailed
        if (!fresh) runCatching { settingsRepository.completeOnboarding(settings.appLockEnabled) }
        return fresh
    }

    private fun completeOnboarding(lockEnabled: Boolean) {
        lifecycleScope.launch {
            try {
                settingsRepository.completeOnboarding(lockEnabled)
            } catch (_: IOException) {
                // Worst case the welcome screen shows again next launch.
            }
        }
    }

    private fun applySecureWindow(secure: Boolean) {
        if (secure) {
            // Block screenshots, screen recording, casting to non-secure displays and the Recents thumbnail.
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun requestUnlock(pinOnly: Boolean) {
        when (DeviceAuthenticators.availability(this)) {
            LockAvailability.Available -> {
                lockMessage.value = null
                // DEVICE_CREDENTIAL on its own is only accepted from API 30.
                val credentialOnly = pinOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                // With DEVICE_CREDENTIAL allowed there is no negative button: the system
                // offers PIN/pattern/password as the fallback.
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle(getString(R.string.lock_prompt_title))
                    .setSubtitle(getString(if (credentialOnly) R.string.lock_prompt_pin_subtitle else R.string.lock_prompt_subtitle))
                    .setAllowedAuthenticators(if (credentialOnly) DEVICE_CREDENTIAL else DeviceAuthenticators.allowed)
                    .build()
                biometricPrompt.authenticate(info)
            }
            LockAvailability.NoDeviceCredential -> {
                appLock.disableLock()
                Toast.makeText(this, R.string.lock_disabled_no_credential, Toast.LENGTH_LONG).show()
            }
            LockAvailability.Unavailable -> lockMessage.value = getString(R.string.lock_unavailable)
        }
    }

    private val promptCallback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            lockMessage.value = null
            appLock.unlock()
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            // Cancellation is a normal outcome, not an error worth showing. Everything else
            // (lockout after too many attempts, hardware errors) uses the OS's own wording,
            // which is localized and specific to the failure.
            val userCancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                errorCode == BiometricPrompt.ERROR_CANCELED
            lockMessage.value = if (userCancelled) null else errString.toString()
        }
    }
}
