package dev.binar.feature.scanner

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

/**
 * Fills the single `%1$s` placeholder of a raw string resource with [value], keeping the
 * surrounding copy translatable while [value] carries its own styling.
 */
internal fun formatAnnotated(template: String, value: AnnotatedString): AnnotatedString {
    val index = template.indexOf(PLACEHOLDER)
    if (index < 0) return AnnotatedString(template)
    return buildAnnotatedString {
        append(template.substring(0, index))
        append(value)
        append(template.substring(index + PLACEHOLDER.length))
    }
}

internal fun formatAnnotated(template: String, value: String, style: SpanStyle): AnnotatedString =
    formatAnnotated(template, buildAnnotatedString { withStyle(style) { append(value) } })

/** "a", "a dan b", "a, b, dan c" — each item in [style]. */
internal fun styledList(items: List<String>, and: String, style: SpanStyle): AnnotatedString = buildAnnotatedString {
    items.forEachIndexed { i, item ->
        when {
            i == 0 -> Unit
            items.size == 2 -> append(" $and ")
            i == items.lastIndex -> append(", $and ")
            else -> append(", ")
        }
        withStyle(style) { append(item) }
    }
}

private const val PLACEHOLDER = "%1\$s"
