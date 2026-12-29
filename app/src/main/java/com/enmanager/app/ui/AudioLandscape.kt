package com.enmanager.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.enmanager.app.ui.theme.ENColors
import kotlin.math.roundToInt

/** Аудио плеердің альбомдық режимі: мұқаба сол жақта, басқару оң жақта. */
@Composable
internal fun AudioLandscapeContent(
    art: Bitmap?,
    title: String,
    subtitle: String,
    positionMs: Int,
    durationMs: Int,
    positionText: String,
    durationText: String,
    isPlaying: Boolean,
    volume: Float?,
    onSeek: (Int) -> Unit,
    onVolume: (Float) -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    volumeMax: Float = 1f,
    badge: @Composable () -> Unit
) {
    val registry = remember { LiquidGlassRegistry() }
    val densityPx = LocalDensity.current.density

    Box(Modifier.fillMaxSize()) {
        // Бұлыңғыр фон + шыны батырмалар (Видео бетіндегі шейдер)
        val version = registry.version
        AndroidView(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { registry.rootOffset = it.positionInRoot() },
            factory = { ctx -> LiquidGlassOverlayView(ctx).also { it.registry = registry } },
            update = { view ->
                @Suppress("UNUSED_VARIABLE")
                val v = version
                view.registry = registry
                view.setStaticBackdrop(art)
                view.invalidate()
            }
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight(0.94f)
                    .aspectRatio(1f, matchHeightConstraintsFirst = true)
                    .clip(RoundedCornerShape(28.dp))
                    .background(ENColors.Card)
                    .border(0.5.dp, ENColors.BorderHero, RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (art != null) {
                    Image(art.asImageBitmap(), title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Icon(Icons.Outlined.AudioFile, null, tint = ENColors.CatAudio, modifier = Modifier.size(64.dp))
                }
            }

            Spacer(Modifier.width(24.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Жан-жақтағы бос орын баптау батырмасына тиіп кетпеу үшін
                Text(
                    title,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 52.dp)
                )
                Spacer(Modifier.height(6.dp))
                Text(subtitle, color = ENColors.Text2, fontSize = 12.sp)
                Spacer(Modifier.height(16.dp))

                LiquidGlassScrubber(
                    value = positionMs.toFloat(),
                    valueRange = 0f..durationMs.coerceAtLeast(1).toFloat(),
                    onValueChange = { onSeek(it.toInt()) },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(positionText, color = Color(0xCCFFFFFF), fontSize = 11.5.sp)
                    badge()
                    Text(durationText, color = Color(0xCCFFFFFF), fontSize = 11.5.sp)
                }
                Spacer(Modifier.height(18.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ClearGlassButton(registry, "audio_prev", densityPx, GlassKind.HERO_SUB, 56.dp, onPrev) {
                        Icon(Icons.Outlined.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    ClearGlassButton(registry, "audio_play", densityPx, GlassKind.HERO, 78.dp, onPlayPause) {
                        OpticalPlayPauseIcon(isPlaying = isPlaying, modifier = Modifier.size(34.dp))
                    }
                    ClearGlassButton(registry, "audio_next", densityPx, GlassKind.HERO_SUB, 56.dp, onNext) {
                        Icon(Icons.Outlined.SkipNext, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }

                if (volume != null) {
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.VolumeUp, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        LiquidGlassScrubber(volume, 0f..volumeMax, onVolume, Modifier.weight(1f))
                        Text(
                            "${(volume * 100).roundToInt()}%",
                            color = Color.White,
                            fontSize = 11.sp,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(34.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ClearGlassButton(
    registry: LiquidGlassRegistry,
    id: String,
    densityPx: Float,
    kind: GlassKind,
    size: Dp,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .liquidGlass(registry, id, densityPx, kind)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) { content() }
}
