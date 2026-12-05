package dev.binar.core.crypto.auth

import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL

enum class LockAvailability {
    Available,

    /** No screen lock (PIN/pattern/password) is set, so there is nothing to authenticate with. */
    NoDeviceCredential,

    /** Hardware/OS problem (temporarily unavailable, security update required, …). */
    Unavailable,
}

/** Single source of truth for which authenticators unlock the app. */
object DeviceAuthenticators {

    /**
     * Biometric *or* the device PIN/pattern/password. STRONG+CREDENTIAL is only a valid
     * combination from API 30; before that, WEAK+CREDENTIAL is the supported pairing.
     */
    val allowed: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BIOMETRIC_STRONG or DEVICE_CREDENTIAL
        } else {
            BIOMETRIC_WEAK or DEVICE_CREDENTIAL
        }

    fun availability(context: Context): LockAvailability =
        when (BiometricManager.from(context).canAuthenticate(allowed)) {
            BiometricManager.BIOMETRIC_SUCCESS -> LockAvailability.Available
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> LockAvailability.NoDeviceCredential
            else -> LockAvailability.Unavailable
        }
}
