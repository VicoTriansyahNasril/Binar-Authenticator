package dev.binar.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * The design's line icons, path-for-path (24-unit grid, round caps and joins). Drawn in
 * black and recoloured by `Icon(tint = …)`, so one vector serves every theme.
 */
object BinarIcons {
    val Search = stroke(1.8f, circle(11f, 11f, 7f), "M20 20l-3.5-3.5")
    val Lock = stroke(1.8f, rect(4f, 10f, 16f, 11f, 2f), "M8 10V7a4 4 0 0 1 8 0v3")
    val Settings = stroke(
        1.8f,
        circle(12f, 12f, 3f),
        "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z",
    )
    val Sort = stroke(1.8f, "M4 6h16", "M7 12h10", "M10 18h4")
    val Back = stroke(1.8f, "M15 18l-6-6 6-6")
    val Chevron = stroke(2f, "M9 6l6 6-6 6")
    val Check = stroke(2f, "M20 6 9 17l-5-5")
    val Close = stroke(1.8f, "M6 6l12 12", "M18 6L6 18")
    val Flashlight = stroke(1.8f, "M7 2h10l-2 6H9z", "M9 8v12a2 2 0 0 0 2 2h2a2 2 0 0 0 2-2V8", "M12 13v3")
    val AlertCircle = stroke(2f, circle(12f, 12f, 9f), "M12 8v5", "M12 16.5v.01")
    val Fingerprint = stroke(
        1.6f,
        "M12 11v3a8 8 0 0 0 1.5 4.6",
        "M8.5 12a3.5 3.5 0 0 1 7 0v2a12 12 0 0 0 1 4.8",
        "M5.5 15.5A12 12 0 0 1 5 12a7 7 0 0 1 14 0v1",
        "M9 19.5a10 10 0 0 1-1-3.5",
        "M3.5 9a9 9 0 0 1 15.5-3",
    )
    val ScreenshotBlocked = stroke(1.8f, "M3 3l18 18", "M9 5h10a2 2 0 0 1 2 2v10", "M17 19H5a2 2 0 0 1-2-2V7")
    val CameraOff = stroke(
        1.8f,
        "M3 3l18 18",
        "M9 5h6l2 3h3a1 1 0 0 1 1 1v9",
        "M18 19H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1h2",
        "M10 11a3 3 0 0 0 4 4",
    )
    val KeyBroken = stroke(1.8f, circle(8f, 15f, 4f), "M11 12l9-9", "M17 6l3 3", "M15 8l2 2")
    val Shield = stroke(1.8f, "M12 3l8 3v6c0 4.5-3.4 8.2-8 9-4.6-.8-8-4.5-8-9V6z")
    val Warning = stroke(1.8f, "M12 3l10 18H2z", "M12 10v4", "M12 17.5v.01")
    val File = stroke(1.8f, "M14 3H6a1 1 0 0 0-1 1v16a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1V8z", "M14 3v5h5")
    val Offline = stroke(
        1.8f,
        "M2 2l20 20",
        "M8.5 16.5a5 5 0 0 1 7 0",
        "M5 12.9a10 10 0 0 1 5.2-2.8",
        "M14 10.2a10 10 0 0 1 5 2.7",
        "M12 20h.01",
    )
    val Download = stroke(1.8f, "M12 3v12", "M7 10l5 5 5-5", "M4 19h16")
    val Scan = stroke(
        2f,
        "M4 8V5a1 1 0 0 1 1-1h3",
        "M16 4h3a1 1 0 0 1 1 1v3",
        "M20 16v3a1 1 0 0 1-1 1h-3",
        "M8 20H5a1 1 0 0 1-1-1v-3",
        "M8 12h8",
    )
    val Pin = stroke(1.8f, "M12 17v5", "M9 3h6l-1 6 4 4H6l4-4z")
    val Trash = stroke(1.8f, "M4 7h16", "M10 11v6", "M14 11v6", "M6 7l1 13h10l1-13", "M9 7V4h6v3")
    val Edit = stroke(1.8f, "M4 20h4l10.5-10.5a2.1 2.1 0 0 0-3-3L5 17v3z", "M13.5 6.5l3 3")
    val Eye = stroke(1.8f, "M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z", circle(12f, 12f, 3f))
    val EyeOff = stroke(
        1.8f,
        "M3 3l18 18",
        "M10.6 5.1A10.6 10.6 0 0 1 12 5c6.4 0 10 7 10 7a17.6 17.6 0 0 1-2.6 3.6",
        "M6.6 6.6C3.7 8.4 2 12 2 12s3.6 7 10 7a9.9 9.9 0 0 0 4.4-1",
        "M9.9 9.9a3 3 0 0 0 4.2 4.2",
    )
    val DragHandle = fill(
        circle(9f, 6f, 1.6f), circle(15f, 6f, 1.6f),
        circle(9f, 12f, 1.6f), circle(15f, 12f, 1.6f),
        circle(9f, 18f, 1.6f), circle(15f, 18f, 1.6f),
    )

    private fun stroke(width: Float, vararg paths: String): ImageVector = build(paths) { data ->
        addPath(
            pathData = data,
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }

    private fun fill(vararg paths: String): ImageVector = build(paths) { data ->
        addPath(pathData = data, fill = SolidColor(Color.Black))
    }

    private inline fun build(
        paths: Array<out String>,
        add: ImageVector.Builder.(List<androidx.compose.ui.graphics.vector.PathNode>) -> Unit,
    ): ImageVector {
        val builder = ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        paths.forEach { builder.add(PathParser().parsePathString(it).toNodes()) }
        return builder.build()
    }

    private fun circle(cx: Float, cy: Float, r: Float) =
        "M${cx - r},$cy a$r,$r 0 1,0 ${2 * r},0 a$r,$r 0 1,0 ${-2 * r},0z"

    private fun rect(x: Float, y: Float, w: Float, h: Float, r: Float) =
        "M${x + r},$y H${x + w - r} a$r,$r 0 0 1 $r,$r V${y + h - r} a$r,$r 0 0 1 ${-r},$r " +
            "H${x + r} a$r,$r 0 0 1 ${-r},${-r} V${y + r} a$r,$r 0 0 1 $r,${-r}z"
}
