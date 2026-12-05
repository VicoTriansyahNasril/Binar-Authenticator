package dev.binar.core.designsystem.component

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable

/**
 * A user-facing problem, defined once per failure case:
 * [title] says what happened, [body] says what the user can do next.
 */
@Immutable
data class ErrorText(@StringRes val title: Int, @StringRes val body: Int)
