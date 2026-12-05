package dev.binar.core.model

/**
 * Explicit success/failure type used across layers instead of exceptions.
 * Errors are typed ([E] is usually a sealed interface) so the UI can map every
 * failure case exhaustively with `when`.
 */
sealed interface Outcome<out T, out E> {
    data class Success<out T>(val value: T) : Outcome<T, Nothing>
    data class Failure<out E>(val error: E) : Outcome<Nothing, E>
}

inline fun <T, E, R> Outcome<T, E>.map(transform: (T) -> R): Outcome<R, E> = when (this) {
    is Outcome.Success -> Outcome.Success(transform(value))
    is Outcome.Failure -> this
}

inline fun <T, E, F> Outcome<T, E>.mapError(transform: (E) -> F): Outcome<T, F> = when (this) {
    is Outcome.Success -> this
    is Outcome.Failure -> Outcome.Failure(transform(error))
}

inline fun <T, E, R> Outcome<T, E>.flatMap(transform: (T) -> Outcome<R, E>): Outcome<R, E> =
    when (this) {
        is Outcome.Success -> transform(value)
        is Outcome.Failure -> this
    }

fun <T, E> Outcome<T, E>.getOrNull(): T? = (this as? Outcome.Success)?.value

fun <T, E> Outcome<T, E>.errorOrNull(): E? = (this as? Outcome.Failure)?.error
