package com.enmanager.app.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object ENColors {
    // Apple стиліндегі шыны: жарық жоғарыдан түседі
    val GlassFill = Brush.verticalGradient(listOf(Color(0x24FFFFFF), Color(0x12FFFFFF)))
    val GlassRim = Brush.verticalGradient(listOf(Color(0x59FFFFFF), Color(0x0FFFFFFF), Color(0x26FFFFFF)))
    val Bg = Color(0xFF000000)
    val TopBar = Color(0x66000000)
    val Card = Color(0x99222228)
    val CardHover = Color(0xDB2C2C2E)
    val HeroTop = Color(0xDB242427)
    val HeroBottom = Color(0xD1161618)
    val Input = Color(0x2EFFFFFF)

    val Border = Color(0x18FFFFFF)
    val BorderHero = Color(0x24FFFFFF)
    val BorderBright = Color(0x38FFFFFF)
    val Track = Color(0x1AFFFFFF)

    val Blue = Color(0xFF0A84FF)
    val BlueBright = Color(0xFF409CFF)
    val CyanBar = Color(0xFF64D2FF)
    val Danger = Color(0xFFFF453A)
    val Success = Color(0xFF30D158)

    val Text = Color(0xFFF5F5F7)
    val Text2 = Color(0xFFA1A1AA)
    val Text3 = Color(0xFF6E6E76)

    // Категория иконкалары (HTML-мен 1:1)
    val CatPhoto = Color(0xFFBF5AF2)
    val CatPhotoBg = Color(0x295E5CE6)
    val CatPhotoBorder = Color(0x338E9BF0)

    val CatAudio = Color(0xFFFF375F)
    val CatAudioBg = Color(0x24FF375F)
    val CatAudioBorder = Color(0x33DC8498)

    val CatVideo = Color(0xFFFF9F0A)
    val CatVideoBg = Color(0x24FF9F0A)
    val CatVideoBorder = Color(0x33D9A166)

    val CatDoc = Color(0xFF0A84FF)
    val CatDocBg = Color(0x260A84FF)
    val CatDocBorder = Color(0x336BA5E6)

    // Быстрый доступ squircle иконкалары (HTML-мен 1:1)
    val QInternal = Color(0xFF5E8CFF)
    val QInternalTop = Color(0x386491D2)
    val QInternalBottom = Color(0x24325082)
    val QInternalBorder = Color(0x4793B8E8)

    val QSd = Color(0xFF00C7BE)
    val QSdTop = Color(0x3840B49B)
    val QSdBottom = Color(0x241E645A)
    val QSdBorder = Color(0x4270C4B2)

    val QTransfer = Color(0xFF30D158)
    val QTransferTop = Color(0x3830D158)
    val QTransferBottom = Color(0x24186930)
    val QTransferBorder = Color(0x4772C88C)

    val QCloud = Color(0xFF32ADE6)
    val QCloudTop = Color(0x3864C8FF)
    val QCloudBottom = Color(0x24246491)
    val QCloudBorder = Color(0x4778BCE6)

    // Очистка жайпақ батырмасы (HTML-мен 1:1)
    val CleanBtnBg = Color(0x0FFFFFFF)
    val CleanBtnBorder = Color(0x1FFFFFFF)
    val CleanBtnText = Color(0xDBEBEBF5)
}
