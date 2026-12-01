package dev.totp.authenticator

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.totp.authenticator.lock.AppLockController
import dev.totp.authenticator.navigation.TotpApp
import dev.totp.core.crypto.auth.DeviceAuthenticators
import dev.totp.core.crypto.auth.LockAvailability
import dev.totp.core.database.settings.SettingsRepository
import dev.totp.core.designsystem.theme.TotpTheme
import dev.totp.core.model.AppSettings
import dev.totp.core.model.ThemeMode
import javax.inject.Inject

/** FragmentActivity because BiometricPrompt hosts its UI in a fragment. */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var appLock: AppLockController

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private lateinit var biometricPrompt: BiometricPrompt
    private val lockMessage = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (BuildConfig.SECURE_WINDOW) {
            // Every screen shows codes or secrets: block screenshots, screen recording,
            // casting to non-secure displays and the Recents thumbnail app-wide.
            window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        }

        // Must be created before the activity is STARTED (registers a lifecycle observer).
        biometricPrompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), promptCallback)

        setContent {
            // Null until the first read from disk (a few ms); the lock cover hides that frame.
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
            val current = settings ?: AppSettings()
            val darkTheme = when (current.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Keep system-bar icon contrast in sync with the in-app theme, not just the OS one.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                )
                onDispose { }
            }

            TotpTheme(darkTheme = darkTheme, dynamicColor = current.dynamicColor) {
                val lockState by appLock.state.collectAsStateWithLifecycle()
                val message by lockMessage
                TotpApp(
                    lockState = lockState,
                    lockMessage = message,
                    onUnlockRequest = ::requestUnlock,
                    consumeAutoPrompt = appLock::consumeAutoPrompt,
                )
            }
        }
    }

    private fun requestUnlock() {
        when (DeviceAuthenticators.availability(this)) {
            LockAvailability.Available -> {
                lockMessage.value = null
                // With DEVICE_CREDENTIAL allowed there is no negative button: the system
                // offers PIN/pattern/password as the fallback.
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle(getString(R.string.lock_prompt_title))
                    .setSubtitle(getString(R.string.lock_prompt_subtitle))
                    .setAllowedAuthenticators(DeviceAuthenticators.allowed)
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
