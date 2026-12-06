package com.seekerpulse.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight bespoke vector icon set (zero external material-icons-extended APK bloat).
 */
object SeekerIcons {

    val Pulse: ImageVector by lazy {
        strokeIcon("Pulse") {
            moveTo(2f, 12f)
            lineTo(6.5f, 12f)
            lineTo(9.5f, 5f)
            lineTo(14.5f, 19f)
            lineTo(17.5f, 12f)
            lineTo(22f, 12f)
        }
    }

    val Scan: ImageVector by lazy {
        strokeIcon("Scan") {
            // Top-left corner
            moveTo(4f, 8f); lineTo(4f, 5f); lineTo(5f, 4f); lineTo(8f, 4f)
            // Top-right corner
            moveTo(16f, 4f); lineTo(19f, 4f); lineTo(20f, 5f); lineTo(20f, 8f)
            // Bottom-left corner
            moveTo(4f, 16f); lineTo(4f, 19f); lineTo(5f, 20f); lineTo(8f, 20f)
            // Bottom-right corner
            moveTo(16f, 20f); lineTo(19f, 20f); lineTo(20f, 19f); lineTo(20f, 16f)
            // Scan laser
            moveTo(6f, 12f); lineTo(18f, 12f)
        }
    }

    val Alerts: ImageVector by lazy {
        strokeIcon("Alerts") {
            moveTo(18f, 16f)
            lineTo(18f, 10f)
            arcTo(6f, 6f, 0f, false, false, 6f, 10f)
            lineTo(6f, 16f)
            lineTo(4f, 18f)
            lineTo(20f, 18f)
            close()
            moveTo(10f, 20f)
            arcTo(2f, 2f, 0f, false, false, 14f, 20f)
        }
    }

    val TapPay: ImageVector by lazy {
        strokeIcon("TapPay") {
            // Card outline
            moveTo(3f, 7f); lineTo(21f, 7f); lineTo(21f, 18f); lineTo(3f, 18f); close()
            // Magnetic stripe / NFC waves
            moveTo(3f, 11f); lineTo(21f, 11f)
            moveTo(7f, 15f); lineTo(11f, 15f)
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("Settings") {
            moveTo(12f, 8f)
            arcTo(4f, 4f, 0f, true, true, 11.99f, 8f)
            moveTo(12f, 2f); lineTo(12f, 5f)
            moveTo(12f, 19f); lineTo(12f, 22f)
            moveTo(2f, 12f); lineTo(5f, 12f)
            moveTo(19f, 12f); lineTo(22f, 12f)
            moveTo(4.9f, 4.9f); lineTo(7.1f, 7.1f)
            moveTo(16.9f, 16.9f); lineTo(19.1f, 19.1f)
            moveTo(19.1f, 4.9f); lineTo(16.9f, 7.1f)
            moveTo(7.1f, 16.9f); lineTo(4.9f, 19.1f)
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("Refresh") {
            moveTo(20f, 12f)
            arcTo(8f, 8f, 0f, true, true, 17.5f, 6.2f)
            moveTo(20f, 4f); lineTo(20f, 9f); lineTo(15f, 9f)
        }
    }

    val PinWidget: ImageVector by lazy {
        strokeIcon("PinWidget") {
            moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
            moveTo(14f, 4f); lineTo(20f, 4f); lineTo(20f, 10f); lineTo(14f, 10f); close()
            moveTo(4f, 14f); lineTo(10f, 14f); lineTo(10f, 20f); lineTo(4f, 20f); close()
            moveTo(17f, 14f); lineTo(17f, 20f)
            moveTo(14f, 17f); lineTo(20f, 17f)
        }
    }

    val Shield: ImageVector by lazy {
        strokeIcon("Shield") {
            moveTo(12f, 3f)
            lineTo(19f, 6f)
            lineTo(19f, 12f)
            curveTo(19f, 16.5f, 15.8f, 19.8f, 12f, 21f)
            curveTo(8.2f, 19.8f, 5f, 16.5f, 5f, 12f)
            lineTo(5f, 6f)
            close()
            moveTo(9.5f, 12f); lineTo(11.3f, 13.8f); lineTo(15f, 10f)
        }
    }

    val Delete: ImageVector by lazy {
        strokeIcon("Delete") {
            moveTo(5f, 7f); lineTo(19f, 7f)
            moveTo(9f, 7f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 7f)
            moveTo(7f, 7f); lineTo(8f, 20f); lineTo(16f, 20f); lineTo(17f, 7f)
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("Copy") {
            moveTo(9f, 9f); lineTo(19f, 9f); lineTo(19f, 19f); lineTo(9f, 19f); close()
            moveTo(5f, 15f); lineTo(5f, 5f); lineTo(15f, 5f)
        }
    }

    private fun strokeIcon(
        name: String,
        pathBlock: androidx.compose.ui.graphics.vector.PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
            pathBuilder = pathBlock,
        )
    }.build()
}
