package dev.binar.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis

/**
 * Wall-clock time updated once per display frame, for animation only.
 *
 * Read `.longValue` **inside draw lambdas** (Canvas / drawBehind) so a frame tick only
 * invalidates drawing, never composition or layout. Composables that need a coarser
 * value (whole seconds, "is expiring") should wrap reads in `derivedStateOf` so they
 * recompose only when that coarse value flips.
 *
 * The loop suspends automatically while no frames are produced (app in background).
 */
@Composable
fun rememberEpochTicker(currentTimeMillis: () -> Long = System::currentTimeMillis): LongState {
    val state = remember { mutableLongStateOf(currentTimeMillis()) }
    LaunchedEffect(currentTimeMillis) {
        while (true) {
            withFrameMillis { state.longValue = currentTimeMillis() }
        }
    }
    return state
}
