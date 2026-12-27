package com.enmanager.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable
fun GlassFolderIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Артқы қара-сұр папка бөлігі
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF2D2F33), Color(0xFF17181B))
            ),
            topLeft = Offset(w * 0.08f, h * 0.16f),
            size = Size(w * 0.84f, h * 0.72f),
            cornerRadius = CornerRadius(w * 0.13f, w * 0.13f)
        )

        // Ішіндегі ақ қағаздар (93605.jpg стилінде)
        drawRoundRect(
            color = Color(0xFFE9EAEE),
            topLeft = Offset(w * 0.16f, h * 0.20f),
            size = Size(w * 0.44f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        drawRoundRect(
            color = Color(0xFFF6F7F9),
            topLeft = Offset(w * 0.36f, h * 0.23f),
            size = Size(w * 0.42f, h * 0.42f),
            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
        )
        drawRoundRect(
            color = Color(0xFFD0D4DB),
            topLeft = Offset(w * 0.42f, h * 0.31f),
            size = Size(w * 0.28f, h * 0.045f),
            cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
        )
        drawRoundRect(
            color = Color(0xFFD0D4DB),
            topLeft = Offset(w * 0.42f, h * 0.39f),
            size = Size(w * 0.20f, h * 0.045f),
            cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
        )

        // Алдыңғы мөлдір қара-шыны қалта (tab)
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
                listOf(Color(0xD9595D64), Color(0xEC1B1C1F))
            )
        )
        drawPath(
            path = front,
            color = Color(0x2BFFFFFF),
            style = Stroke(width = w * 0.018f)
        )
    }
}
