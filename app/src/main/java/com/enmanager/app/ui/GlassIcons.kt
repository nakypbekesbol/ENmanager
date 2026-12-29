package com.enmanager.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private fun icon(d: String): ImageVector = ImageVector.Builder("en", 24.dp, 24.dp, 24f, 24f).addPath(
    pathData = PathParser().parsePathString(d).toNodes(),
    stroke = SolidColor(Color.White), strokeLineWidth = 2f,
    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
).build()

internal object GlassIcons {
    val Open = icon("M10 5H7a3 3 0 0 0-3 3v9a3 3 0 0 0 3 3h9a3 3 0 0 0 3-3v-3 M14 4h6v6 M20 4l-9 9")
    val Share = icon("M12 15V3 M7.5 7.5L12 3l4.5 4.5 M5 12v6a3 3 0 0 0 3 3h8a3 3 0 0 0 3-3v-6")
    val Copy = icon("M11 8h6a3 3 0 0 1 3 3v6a3 3 0 0 1-3 3h-6a3 3 0 0 1-3-3v-6a3 3 0 0 1 3-3z M16 4H8a4 4 0 0 0-4 4v8")
    val Move = icon("M3 8V6h6l2 2h10v11H3v-3 M2 12h11 M10 9l3 3-3 3")
    val Zip = icon("M5 8h14v11a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2z M3 3h18v5H3z M12 11v1 M12 14v1 M12 17v1")
    val Star = icon("M12 3l2.7 5.6 6.1.8-4.5 4.2 1.2 6-5.500-3-5.500 3 1.2-6L3.2 9.4l6.100-.8z")
    val Rename = icon("M4 20l1-4L16 5a2.100 2.100 0 0 1 3 3L8 19z M14 7l3 3 M13 20h7")
    val Code = icon("M8 7l-5 5 5 5 M16 7l5 5-5 5 M14 4l-4 16")
    val Info = icon("M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18 M12 11v6 M12 7.500v.1")
    val Delete = icon("M4 7h16 M9 7V4h6v3 M6 7l1 13h10l1-13 M10 11v5 M14 11v5")
    val Search = icon("M10.500 4a6.500 6.500 0 1 0 0 13a6.500 6.500 0 1 0 0-13 M15.500 15.500L20 20")
    val Sort = icon("M4 6h16 M7 12h10 M10 18h4")
    val Grid = icon("M4 4h6v6H4z M14 4h6v6h-6z M4 14h6v6H4z M14 14h6v6h-6z")
    val List = icon("M9 6h11 M9 12h11 M9 18h11 M4 6h.1 M4 12h.1 M4 18h.1")

    val Rotate = icon("M9 4l11 11-5 5L4 9z M15 3a7 7 0 0 1 6 6 M9 21a7 7 0 0 1-6-6")
    val Gear = icon("M4 7h9 M19 7h1 M16 4a3 3 0 1 0 0 6a3 3 0 1 0 0-6 M4 17h1 M11 17h9 M8 14a3 3 0 1 0 0 6a3 3 0 1 0 0-6")
    val Close = icon("M7 7l10 10 M17 7L7 17")
    val Sun = icon("M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8 M12 2v2 M12 20v2 M2 12h2 M20 12h2 M5 5l1.500 1.500 M17.500 17.500L19 19 M19 5l-1.500 1.500 M6.500 17.500L5 19")
    val Drop = icon("M12 3c3 4 6 7 6 11a6 6 0 0 1-12 0c0-4 3-7 6-11z")
    val Contrast = icon("M12 3a9 9 0 1 0 0 18a9 9 0 1 0 0-18 M12 3v18 M15 6v12 M18 8v8")
    val Spark = icon("M12 3l2 7 7 2-7 2-2 7-2-7-7-2 7-2z")

    fun forSlider(label: String, fallback: ImageVector) = when (label) {
        "Яркость" -> Sun
        "Цветность" -> Drop
        "Контраст" -> Contrast
        "Резкость" -> Spark
        else -> fallback
    }

    fun forLabel(label: String, fallback: ImageVector) = when (label) {
        "Открыть в другом" -> Open
        "Поделиться" -> Share
        "Копировать" -> Copy
        "Переместить" -> Move
        "Добавить в ZIP" -> Zip
        "В избранное", "Убрать из избранного" -> Star
        "Переименовать" -> Rename
        "Фото в код", "Редактор APK" -> Code
        "Свойства" -> Info
        "Удалить" -> Delete
        else -> fallback
    }
}
