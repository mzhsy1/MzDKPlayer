package org.mz.mzdkplayer.ui.audioplayer.components

import android.graphics.Bitmap
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.mz.mzdkplayer.ui.screen.common.ClassicCoverBackdrop

@Composable
internal fun AudioPlayerBackground(
    coverBitmap: Bitmap?,
    isPlaying: Boolean,
    currentAudioSessionId: Int,
    advancedEffects: Boolean,
    hasAudioPermission: Boolean
) {
    if (!advancedEffects) {
        ClassicCoverBackdrop(coverBitmap)
        return
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF18171D))) {
        Crossfade(coverBitmap, animationSpec = tween(650), label = "Album colors") { cover ->
            AmbientMeshGradient(cover, isPlaying, Modifier.fillMaxSize())
        }
        // 保留封面取色。唱盘后侧补一束暖光，歌词侧压暗，亮封面也能读清。
        Box(
            Modifier.fillMaxSize().drawWithCache {
                val light = Brush.radialGradient(
                    colors = listOf(Color(0x9966432F), Color.Transparent),
                    center = Offset(size.width * 0.17f, size.height * 0.23f),
                    radius = size.height * 0.78f
                )
                val shade = Brush.horizontalGradient(
                    0f to Color(0x140A090D), 0.52f to Color(0x800A090D), 1f to Color(0xAE0A090D)
                )
                val vignette = Brush.verticalGradient(
                    0f to Color.Transparent, 0.44f to Color(0x0C0A090D), 1f to Color(0xAD09080D)
                )
                onDrawBehind {
                    drawRect(light)
                    drawRect(shade)
                    drawRect(vignette)
                }
            }
        )
        if (isPlaying && currentAudioSessionId > 0 && hasAudioPermission) {
            AudioVisualizer(
                audioSessionId = currentAudioSessionId,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(92.dp)
            )
        }
    }
}
