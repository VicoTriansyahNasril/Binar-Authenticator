package dev.binar.feature.authenticator.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.binar.core.database.di.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Copies codes as *sensitive* clips (hidden from the Android 13+ clipboard preview and
 * keyboard suggestions) and clears them after a timeout. The clear runs in the
 * application scope so it still happens if the user leaves the screen or the app.
 */
@Singleton
class SecureClipboard @Inject constructor(
    @ApplicationContext context: Context,
    @ApplicationScope private val scope: CoroutineScope,
) {
    private val clipboard = context.getSystemService(ClipboardManager::class.java)
    private var clearJob: Job? = null
    private var lastClipTimestamp: Long = NO_TIMESTAMP

    sealed interface CopyResult {
        /** [systemConfirms]: the OS shows its own "copied" confirmation (Android 13+). */
        data class Copied(val systemConfirms: Boolean) : CopyResult

        /** The clipboard service refused the clip (rare; some OEM / work-profile policies). */
        data object Failed : CopyResult
    }

    fun copy(code: String, clearAfterMillis: Long): CopyResult {
        val clip = ClipData.newPlainText(CLIP_LABEL, code).apply {
            description.extras = PersistableBundle().apply {
                putBoolean(EXTRA_IS_SENSITIVE, true)
            }
        }
        try {
            clipboard.setPrimaryClip(clip)
        } catch (_: RuntimeException) {
            // SecurityException / binder failures from restrictive device policies.
            return CopyResult.Failed
        }
        lastClipTimestamp = currentClipTimestamp()

        clearJob?.cancel()
        clearJob = scope.launch(Dispatchers.Main.immediate) {
            delay(clearAfterMillis)
            runCatching { clearIfStillOurs() }
        }
        return CopyResult.Copied(systemConfirms = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
    }

    private fun clearIfStillOurs() {
        // In the background, Android 10+ hides the clip description from us (null). We
        // cannot tell whether the user copied something else meanwhile, so we err on the
        // side of not leaving a code on the clipboard.
        val description = runCatching { clipboard.primaryClipDescription }.getOrNull()
        val isOurs = description == null ||
            (description.label == CLIP_LABEL && description.timestamp == lastClipTimestamp)
        if (!isOurs) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboard.clearPrimaryClip()
        } else {
            clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }

    private fun currentClipTimestamp(): Long =
        runCatching { clipboard.primaryClipDescription?.timestamp }.getOrNull() ?: NO_TIMESTAMP

    private companion object {
        const val CLIP_LABEL = "otp-code"
        const val NO_TIMESTAMP = -1L

        /** ClipDescription.EXTRA_IS_SENSITIVE (API 33); the key is honoured by older keyboards too. */
        val EXTRA_IS_SENSITIVE: String =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ClipDescription.EXTRA_IS_SENSITIVE
            } else {
                "android.content.extra.IS_SENSITIVE"
            }
    }
}
