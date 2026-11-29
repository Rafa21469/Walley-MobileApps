package com.example.walley.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object WalleyIcons {
    val Food: ImageVector by lazy {
        ImageVector.Builder("Food", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color(0xFF00BCD4))) {
                moveTo(11f, 9f)
                horizontalLineTo(9f)
                verticalLineTo(2f)
                horizontalLineTo(7f)
                verticalLineTo(9f)
                horizontalLineTo(5f)
                verticalLineTo(2f)
                horizontalLineTo(3f)
                verticalLineTo(10f)
                curveTo(3f, 12.2f, 4.8f, 14f, 7f, 14f)
                verticalLineTo(22f)
                horizontalLineTo(9f)
                verticalLineTo(14f)
                curveTo(11.2f, 14f, 13f, 12.2f, 13f, 10f)
                verticalLineTo(2f)
                horizontalLineTo(11f)
                verticalLineTo(9f)
                close()
                moveTo(16f, 2f)
                verticalLineTo(12f)
                horizontalLineTo(18f)
                verticalLineTo(22f)
                horizontalLineTo(20f)
                verticalLineTo(2f)
                curveTo(17.8f, 2f, 16f, 3.8f, 16f, 6f)
                close()
            }
        }.build()
    }

    val Transport: ImageVector by lazy {
        ImageVector.Builder("Transport", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color(0xFF00BCD4))) {
                moveTo(15.5f, 5.5f)
                curveTo(16.3f, 5.5f, 17f, 4.8f, 17f, 4f)
                curveTo(17f, 3.2f, 16.3f, 2.5f, 15.5f, 2.5f)
                curveTo(14.7f, 2.5f, 14f, 3.2f, 14f, 4f)
                curveTo(14f, 4.8f, 14.7f, 5.5f, 15.5f, 5.5f)
                close()
                moveTo(5f, 12f)
                curveTo(2.8f, 12f, 1f, 13.8f, 1f, 16f)
                curveTo(1f, 18.2f, 2.8f, 20f, 5f, 20f)
                curveTo(7.2f, 20f, 9f, 18.2f, 9f, 16f)
                curveTo(9f, 13.8f, 7.2f, 12f, 5f, 12f)
                close()
                moveTo(19f, 12f)
                curveTo(16.8f, 12f, 15f, 13.8f, 15f, 16f)
                curveTo(15f, 18.2f, 16.8f, 20f, 19f, 20f)
                curveTo(21.2f, 20f, 23f, 18.2f, 23f, 16f)
                curveTo(23f, 13.8f, 21.2f, 12f, 19f, 12f)
                close()
            }
        }.build()
    }

    val Shopping: ImageVector by lazy {
        ImageVector.Builder("Shopping", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color(0xFF00BCD4))) {
                moveTo(18f, 6f)
                horizontalLineTo(16f)
                curveTo(16f, 3.8f, 14.2f, 2f, 12f, 2f)
                curveTo(9.8f, 2f, 8f, 3.8f, 8f, 6f)
                horizontalLineTo(6f)
                curveTo(4.9f, 6f, 4f, 6.9f, 4f, 8f)
                verticalLineTo(20f)
                curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
                horizontalLineTo(18f)
                curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
                verticalLineTo(8f)
                curveTo(20f, 6.9f, 19.1f, 6f, 18f, 6f)
                close()
                moveTo(12f, 4f)
                curveTo(13.1f, 4f, 14f, 4.9f, 14f, 6f)
                horizontalLineTo(10f)
                curveTo(10f, 4.9f, 10.9f, 4f, 12f, 4f)
                close()
            }
        }.build()
    }

    val QrCode: ImageVector by lazy {
        ImageVector.Builder("QrCode", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color(0xFF00BCD4))) {
                moveTo(3f, 3f)
                verticalLineTo(11f)
                horizontalLineTo(11f)
                verticalLineTo(3f)
                horizontalLineTo(3f)
                close()
                moveTo(9f, 9f)
                horizontalLineTo(5f)
                verticalLineTo(5f)
                horizontalLineTo(9f)
                verticalLineTo(9f)
                close()
                moveTo(13f, 3f)
                verticalLineTo(11f)
                horizontalLineTo(21f)
                verticalLineTo(3f)
                horizontalLineTo(13f)
                close()
                moveTo(19f, 9f)
                horizontalLineTo(15f)
                verticalLineTo(5f)
                horizontalLineTo(19f)
                verticalLineTo(9f)
                close()
                moveTo(3f, 13f)
                verticalLineTo(21f)
                horizontalLineTo(11f)
                verticalLineTo(13f)
                horizontalLineTo(3f)
                close()
                moveTo(9f, 19f)
                horizontalLineTo(5f)
                verticalLineTo(15f)
                horizontalLineTo(9f)
                verticalLineTo(19f)
                close()
            }
        }.build()
    }

    val Transactions: ImageVector by lazy {
        ImageVector.Builder("Transactions", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(19f, 3f)
                horizontalLineTo(5f)
                curveTo(3.9f, 3f, 3f, 3.9f, 3f, 5f)
                verticalLineTo(19f)
                curveTo(3f, 20.1f, 3.9f, 21f, 5f, 21f)
                horizontalLineTo(19f)
                curveTo(20.1f, 21f, 21f, 20.1f, 21f, 19f)
                verticalLineTo(5f)
                curveTo(21f, 3.9f, 20.1f, 3f, 19f, 3f)
                close()
                moveTo(7f, 7f)
                horizontalLineTo(17f)
                verticalLineTo(9f)
                horizontalLineTo(7f)
                close()
                moveTo(7f, 11f)
                horizontalLineTo(17f)
                verticalLineTo(13f)
                horizontalLineTo(7f)
                close()
            }
        }.build()
    }

    val Summary: ImageVector by lazy {
        ImageVector.Builder("Summary", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(5f, 9.2f)
                horizontalLineTo(8f)
                verticalLineTo(19f)
                horizontalLineTo(5f)
                close()
                moveTo(10.6f, 5f)
                horizontalLineTo(13.4f)
                verticalLineTo(19f)
                horizontalLineTo(10.6f)
                close()
                moveTo(16f, 13f)
                horizontalLineTo(19f)
                verticalLineTo(19f)
                horizontalLineTo(16f)
                close()
            }
        }.build()
    }

    val Budget: ImageVector by lazy {
        ImageVector.Builder("Budget", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 2f)
                curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
                curveTo(2f, 17.52f, 6.48f, 22f, 12f, 22f)
                curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
                curveTo(22f, 6.48f, 17.52f, 2f, 12f, 2f)
                close()
                moveTo(12f, 20f)
                curveTo(7.59f, 20f, 4f, 16.41f, 4f, 12f)
                curveTo(4f, 7.59f, 7.59f, 4f, 12f, 4f)
                curveTo(16.41f, 4f, 20f, 7.59f, 20f, 12f)
                curveTo(20f, 16.41f, 16.41f, 20f, 12f, 20f)
                close()
            }
        }.build()
    }

    val ChevronLeft: ImageVector by lazy {
        ImageVector.Builder("ChevronLeft", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color(0xFF0F172A))) {
                moveTo(15.41f, 7.41f)
                lineTo(14f, 6f)
                lineTo(8f, 12f)
                lineTo(14f, 18f)
                lineTo(15.41f, 16.59f)
                lineTo(10.83f, 12f)
                close()
            }
        }.build()
    }

    val ChevronRight: ImageVector by lazy {
        ImageVector.Builder("ChevronRight", 24.dp, 24.dp, 24f, 24f).apply {
            path(fill = SolidColor(Color(0xFF0F172A))) {
                moveTo(10f, 6f)
                lineTo(8.59f, 7.41f)
                lineTo(13.17f, 12f)
                lineTo(8.59f, 16.59f)
                lineTo(10f, 18f)
                lineTo(16f, 12f)
                close()
            }
        }.build()
    }
}
