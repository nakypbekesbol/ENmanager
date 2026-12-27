package com.enmanager.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
fun GlassFolderIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Задняя стенка папки (синее стекло)
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF1D4E89), Color(0xFF0E294D))
            ),
            topLeft = Offset(w * 0.08f, h * 0.16f),
            size = Size(w * 0.84f, h * 0.72f),
            cornerRadius = CornerRadius(w * 0.13f, w * 0.13f)
        )

        // Внутренние листы документов
        drawRoundRect(
            color = Color(0xFFE5F0FF),
            topLeft = Offset(w * 0.16f, h * 0.20f),
            size = Size(w * 0.44f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        drawRoundRect(
            color = Color(0xFFF5FAFF),
            topLeft = Offset(w * 0.36f, h * 0.23f),
            size = Size(w * 0.42f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        drawRoundRect(
            color = Color(0xFF9AC5F4),
            topLeft = Offset(w * 0.42f, h * 0.31f),
            size = Size(w * 0.28f, h * 0.045f),
            cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
        )
        drawRoundRect(
            color = Color(0xFFB7D7F9),
            topLeft = Offset(w * 0.42f, h * 0.39f),
            size = Size(w * 0.20f, h * 0.045f),
            cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
        )

        // Передний полупрозрачный голубой стеклянный клапан
        val front = Path().apply {
            moveTo(w * 0.08f, h * 0.38f)
            lineTo(w * 0.41f, h * 0.38f)
            quadraticTo(w * 0.46f, h * 0.38f, w * 0.49f, h * 0.44f)
            lineTo(w * 0.52f, h * 0.48f)
            lineTo(w * 0.92f, h * 0.48f)
            lineTo(w * 0.92f, h * 0.77f)
            quadraticTo(w * 0.92f, h * 0.88f, w * 0.80f, h * 0.88f)
            lineTo(w * 0.20f, h * 0.88f)
            quadraticTo(w * 0.08f, h * 0.88f, w * 0.08f, h * 0.77f)
            close()
        }
        drawPath(
            path = front,
            brush = Brush.verticalGradient(
                listOf(Color(0xD94FA3FF), Color(0xE81353A3))
            )
        )
        // Верхний световой блик стекла
        drawLine(
            color = Color(0x66B8E1FF),
            start = Offset(w * 0.12f, h * 0.40f),
            end = Offset(w * 0.40f, h * 0.40f),
            strokeWidth = w * 0.022f,
            cap = StrokeCap.Round
        )
        drawPath(
            path = front,
            color = Color(0x5288C8FF),
            style = Stroke(width = w * 0.022f)
        )
    }
}

enum class CloudBrand {
    GOOGLE_DRIVE,
    YANDEX_DISK,
    ONEDRIVE,
    DROPBOX,
    MAIL_RU,
    ICLOUD
}

@Composable
fun CloudBrandIcon(brand: CloudBrand, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        when (brand) {
            CloudBrand.GOOGLE_DRIVE -> {
                // Левая зелёная полоса
                val green = Path().apply {
                    moveTo(w * 0.36f, h * 0.14f)
                    lineTo(w * 0.10f, h * 0.62f)
                    lineTo(w * 0.26f, h * 0.86f)
                    lineTo(w * 0.50f, h * 0.40f)
                    close()
                }
                // Верхняя жёлтая полоса
                val yellow = Path().apply {
                    moveTo(w * 0.36f, h * 0.14f)
                    lineTo(w * 0.64f, h * 0.14f)
                    lineTo(w * 0.90f, h * 0.62f)
                    lineTo(w * 0.62f, h * 0.62f)
                    close()
                }
                // Нижняя синяя полоса
                val blue = Path().apply {
                    moveTo(w * 0.26f, h * 0.86f)
                    lineTo(w * 0.74f, h * 0.86f)
                    lineTo(w * 0.90f, h * 0.62f)
                    lineTo(w * 0.40f, h * 0.62f)
                    close()
                }
                drawPath(green, Color(0xFF00AC47))
                drawPath(yellow, Color(0xFFFFBA00))
                drawPath(blue, Color(0xFF2684FC))
            }

            CloudBrand.YANDEX_DISK -> {
                // Синий летящий диск (официальная форма Яндекс Диска)
                drawOval(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF4C8DFF), Color(0xFF1F5EFF))
                    ),
                    topLeft = Offset(w * 0.08f, h * 0.28f),
                    size = Size(w * 0.84f, h * 0.46f)
                )
                // Верхний белый купол
                drawArc(
                    color = Color(0xFFEAF1FF),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(w * 0.24f, h * 0.16f),
                    size = Size(w * 0.52f, h * 0.44f)
                )
                // Светлый нижний овал
                drawOval(
                    color = Color(0xFFFFFFFF),
                    topLeft = Offset(w * 0.26f, h * 0.48f),
                    size = Size(w * 0.48f, h * 0.19f)
                )
            }

            CloudBrand.ONEDRIVE -> {
                // Заднее светлое облако
                drawCircle(Color(0xFF28A8EA), radius = w * 0.23f, center = Offset(w * 0.57f, h * 0.46f))
                drawCircle(Color(0xFF0364B8), radius = w * 0.22f, center = Offset(w * 0.34f, h * 0.52f))
                drawRoundRect(
                    color = Color(0xFF1490DF),
                    topLeft = Offset(w * 0.12f, h * 0.49f),
                    size = Size(w * 0.76f, h * 0.30f),
                    cornerRadius = CornerRadius(h * 0.15f, h * 0.15f)
                )
                drawOval(
                    color = Color(0xFF50D9FF),
                    topLeft = Offset(w * 0.36f, h * 0.62f),
                    size = Size(w * 0.52f, h * 0.17f)
                )
            }

            CloudBrand.DROPBOX -> {
                val c = Color(0xFF0061FF)
                fun diamond(cx: Float, cy: Float, rx: Float, ry: Float) {
                    val p = Path().apply {
                        moveTo(cx, cy - ry)
                        lineTo(cx + rx, cy)
                        lineTo(cx, cy + ry)
                        lineTo(cx - rx, cy)
                        close()
                    }
                    drawPath(p, c)
                }
                val rx = w * 0.21f
                val ry = h * 0.135f
                diamond(w * 0.29f, h * 0.28f, rx, ry)
                diamond(w * 0.71f, h * 0.28f, rx, ry)
                diamond(w * 0.29f, h * 0.55f, rx, ry)
                diamond(w * 0.71f, h * 0.55f, rx, ry)
                diamond(w * 0.50f, h * 0.76f, rx * 0.96f, ry * 0.92f)
            }

            CloudBrand.MAIL_RU -> {
                // Голубое облако Mail.ru
                drawCircle(Color(0xFF0077FF), radius = w * 0.22f, center = Offset(w * 0.34f, h * 0.52f))
                drawCircle(Color(0xFF0077FF), radius = w * 0.25f, center = Offset(w * 0.56f, h * 0.44f))
                drawRoundRect(
                    color = Color(0xFF0077FF),
                    topLeft = Offset(w * 0.12f, h * 0.49f),
                    size = Size(w * 0.76f, h * 0.30f),
                    cornerRadius = CornerRadius(h * 0.15f, h * 0.15f)
                )
                // Жёлтый акцентный знак "@" внутри облака
                drawCircle(
                    color = Color(0xFFFFC107),
                    radius = w * 0.12f,
                    center = Offset(w * 0.50f, h * 0.58f),
                    style = Stroke(width = w * 0.065f)
                )
            }

            CloudBrand.ICLOUD -> {
                val cloud = Path().apply {
                    moveTo(w * 0.27f, h * 0.74f)
                    lineTo(w * 0.75f, h * 0.74f)
                    arcTo(
                        rect = Rect(w * 0.62f, h * 0.44f, w * 0.90f, h * 0.74f),
                        startAngleDegrees = 90f,
                        sweepAngleDegrees = -185f,
                        forceMoveTo = false
                    )
                    arcTo(
                        rect = Rect(w * 0.33f, h * 0.25f, w * 0.73f, h * 0.65f),
                        startAngleDegrees = 10f,
                        sweepAngleDegrees = -190f,
                        forceMoveTo = false
                    )
                    arcTo(
                        rect = Rect(w * 0.10f, h * 0.46f, w * 0.42f, h * 0.74f),
                        startAngleDegrees = -120f,
                        sweepAngleDegrees = -150f,
                        forceMoveTo = false
                    )
                    close()
                }
                drawPath(
                    path = cloud,
                    brush = Brush.verticalGradient(
                        listOf(Color(0xFFFFFFFF), Color(0xFFBBD8F5))
                    ),
                    style = Stroke(width = w * 0.06f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = cloud,
                    color = Color(0x33D6EBFF)
                )
            }
        }
    }
}
