package com.sixlink.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** Lightweight offline-safe Material-style vector icons for SixLink UI. */
object SixLinkIcons {

    val Home: ImageVector by lazy {
        icon("Home") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(10f, 20f)
                verticalLineTo(14f)
                horizontalLineTo(14f)
                verticalLineTo(20f)
                horizontalLineTo(19f)
                verticalLineTo(12f)
                horizontalLineTo(22f)
                lineTo(12f, 3f)
                lineTo(2f, 12f)
                horizontalLineTo(5f)
                verticalLineTo(20f)
                close()
            }
        }
    }

    val Gamepad: ImageVector by lazy {
        icon("Gamepad") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(7f, 6f)
                horizontalLineTo(17f)
                curveTo(19.76f, 6f, 22f, 8.24f, 22f, 11f)
                verticalLineTo(16f)
                curveTo(22f, 17.66f, 20.66f, 19f, 19f, 19f)
                curveTo(17.8f, 19f, 16.72f, 18.28f, 16.25f, 17.18f)
                lineTo(15.3f, 15f)
                horizontalLineTo(8.7f)
                lineTo(7.75f, 17.18f)
                curveTo(7.28f, 18.28f, 6.2f, 19f, 5f, 19f)
                curveTo(3.34f, 19f, 2f, 17.66f, 2f, 16f)
                verticalLineTo(11f)
                curveTo(2f, 8.24f, 4.24f, 6f, 7f, 6f)
                close()
                moveTo(6.5f, 9f)
                verticalLineTo(10.5f)
                horizontalLineTo(5f)
                verticalLineTo(12f)
                horizontalLineTo(6.5f)
                verticalLineTo(13.5f)
                horizontalLineTo(8f)
                verticalLineTo(12f)
                horizontalLineTo(9.5f)
                verticalLineTo(10.5f)
                horizontalLineTo(8f)
                verticalLineTo(9f)
                close()
                moveTo(15.5f, 10f)
                arcTo(1f, 1f, 0f, true, false, 15.5f, 12f)
                arcTo(1f, 1f, 0f, true, false, 15.5f, 10f)
                close()
                moveTo(18f, 12f)
                arcTo(1f, 1f, 0f, true, false, 18f, 14f)
                arcTo(1f, 1f, 0f, true, false, 18f, 12f)
                close()
            }
        }
    }

    val Wifi: ImageVector by lazy {
        icon("Wifi") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(2f, 9f)
                curveTo(7.5f, 4f, 16.5f, 4f, 22f, 9f)
                moveTo(5.5f, 12.5f)
                curveTo(9f, 9.2f, 15f, 9.2f, 18.5f, 12.5f)
                moveTo(9f, 16f)
                curveTo(10.7f, 14.5f, 13.3f, 14.5f, 15f, 16f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 18.2f)
                arcTo(1.3f, 1.3f, 0f, true, false, 12f, 20.8f)
                arcTo(1.3f, 1.3f, 0f, true, false, 12f, 18.2f)
                close()
            }
        }
    }

    val Diag: ImageVector by lazy {
        icon("Diag") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(4f, 5f)
                horizontalLineTo(20f)
                verticalLineTo(7f)
                horizontalLineTo(4f)
                close()
                moveTo(4f, 11f)
                horizontalLineTo(20f)
                verticalLineTo(13f)
                horizontalLineTo(4f)
                close()
                moveTo(4f, 17f)
                horizontalLineTo(14f)
                verticalLineTo(19f)
                horizontalLineTo(4f)
                close()
            }
        }
    }

    val Usb: ImageVector by lazy {
        icon("Usb") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(15f, 7f)
                verticalLineTo(11f)
                horizontalLineTo(16f)
                verticalLineTo(13f)
                horizontalLineTo(13f)
                verticalLineTo(5f)
                horizontalLineTo(15f)
                lineTo(12f, 1f)
                lineTo(9f, 5f)
                horizontalLineTo(11f)
                verticalLineTo(13f)
                horizontalLineTo(8f)
                verticalLineTo(10.93f)
                curveTo(8.7f, 10.56f, 9.2f, 9.84f, 9.2f, 9f)
                curveTo(9.2f, 7.78f, 8.22f, 6.8f, 7f, 6.8f)
                curveTo(5.78f, 6.8f, 4.8f, 7.78f, 4.8f, 9f)
                curveTo(4.8f, 9.84f, 5.3f, 10.56f, 6f, 10.93f)
                verticalLineTo(13f)
                curveTo(6f, 14.1f, 6.9f, 15f, 8f, 15f)
                horizontalLineTo(11f)
                verticalLineTo(18.05f)
                curveTo(10.29f, 18.4f, 9.8f, 19.14f, 9.8f, 20f)
                curveTo(9.8f, 21.22f, 10.78f, 22.2f, 12f, 22.2f)
                curveTo(13.22f, 22.2f, 14.2f, 21.22f, 14.2f, 20f)
                curveTo(14.2f, 19.14f, 13.71f, 18.4f, 13f, 18.05f)
                verticalLineTo(15f)
                horizontalLineTo(16f)
                curveTo(17.1f, 15f, 18f, 14.1f, 18f, 13f)
                verticalLineTo(11f)
                horizontalLineTo(19f)
                verticalLineTo(7f)
                close()
            }
        }
    }

    val Copy: ImageVector by lazy {
        icon("Copy") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(16f, 1f)
                horizontalLineTo(4f)
                curveTo(2.9f, 1f, 2f, 1.9f, 2f, 3f)
                verticalLineTo(17f)
                horizontalLineTo(4f)
                verticalLineTo(3f)
                horizontalLineTo(16f)
                close()
                moveTo(19f, 5f)
                horizontalLineTo(8f)
                curveTo(6.9f, 5f, 6f, 5.9f, 6f, 7f)
                verticalLineTo(21f)
                curveTo(6f, 22.1f, 6.9f, 23f, 8f, 23f)
                horizontalLineTo(19f)
                curveTo(20.1f, 23f, 21f, 22.1f, 21f, 21f)
                verticalLineTo(7f)
                curveTo(21f, 5.9f, 20.1f, 5f, 19f, 5f)
                close()
                moveTo(19f, 21f)
                horizontalLineTo(8f)
                verticalLineTo(7f)
                horizontalLineTo(19f)
                close()
            }
        }
    }

    private inline fun icon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()
}
