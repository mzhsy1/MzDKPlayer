package org.mz.mzdkplayer.ui.audioplayer.components

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale

@Composable
internal fun AlbumCoverDisplay(coverArt: Bitmap?, isPlaying: Boolean, modifier: Modifier = Modifier) {
    val rotation = remember(coverArt) { Animatable(0f) }
    LaunchedEffect(rotation, isPlaying) {
        if (isPlaying) {
            rotation.animateTo(
                rotation.value + 360f,
                infiniteRepeatable(tween(34_000, easing = LinearEasing))
            )
        }
    }
    val armAngle = animateFloatAsState(
        targetValue = if (isPlaying) 0f else -15f,
        animationSpec = tween(650),
        label = "Tonearm"
    )

    Box(modifier, contentAlignment = Alignment.Center) {
        // 为唱臂留出横向空间。沟槽和环境反光固定，只有唱片标签需要每帧旋转。
        Box(Modifier.fillMaxWidth(0.84f).wrapContentSize().aspectRatio(1f), contentAlignment = Alignment.Center) {
            VinylSurface()
            Box(
                Modifier.fillMaxSize(0.57f).graphicsLayer {
                    rotationZ = rotation.value
                    shape = CircleShape
                    clip = true
                }
            ) {
                if (coverArt != null) {
                    Image(
                        bitmap = remember(coverArt) { coverArt.asImageBitmap() },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    PaperLabel()
                }
            }
            Canvas(Modifier.fillMaxSize()) {
                // 以直径 300 为设计坐标，唱臂、轴心和唱片等比缩放。
                scale(size.width / 300f, pivot = Offset.Zero) {
                    drawSpindle(Offset(150f, 150f), 5.5f)
                    drawTonearm(armAngle.value)
                }
            }
        }
    }
}

@Composable
private fun VinylSurface() {
    Box(
        Modifier.fillMaxSize().drawWithCache {
            val radius = size.width / 2f
            val shadow = Brush.radialGradient(
                0.68f to Color.Black.copy(alpha = 0.65f),
                0.82f to Color.Black.copy(alpha = 0.25f),
                1f to Color.Transparent,
                center = Offset(radius, radius * 1.07f),
                radius = radius * 1.25f
            )
            val black = Color(0xFF0A0A0C)
            val sheen = Brush.sweepGradient(
                0f to black, 0.065f to Color(0xFF1A191C), 0.118f to Color(0xFF454448),
                0.14f to Color(0xFF302F33), 0.21f to black, 0.31f to Color(0xFF151417),
                0.38f to Color(0xFF29282A), 0.46f to black,
                0.54f to Color(0xFF131316), 0.61f to Color(0xFF403F43),
                0.64f to Color(0xFF5B595A), 0.685f to Color(0xFF28272B),
                0.75f to black, 0.84f to Color(0xFF131316),
                0.9f to Color(0xFF242327), 1f to black
            )
            val rim = Brush.linearGradient(
                listOf(Color(0xFFCAC4B9), Color(0xFF383739), black, Color(0xFF817F7C))
            )
            // 两条细纹至少间隔两个像素，低分辨率屏幕上避免出现摩尔纹。
            val grooves = (radius * 0.36f / 2.1f).toInt().coerceIn(1, 52)
            val step = radius * 0.36f / grooves
            val groove = Stroke(step * 0.46f)
            val separators = listOf(0.18f, 0.45f, 0.69f, 0.86f).map { (it * grooves).toInt() }
            val separatorStroke = Stroke(step * 1.6f)
            onDrawBehind {
                drawCircle(shadow, radius * 1.34f)
                drawCircle(rim)
                drawCircle(black, radius * 0.994f)
                drawCircle(sheen, radius * 0.979f)
                // 密纹之间留几圈较宽的分轨带。
                for (i in 0..grooves) {
                    val r = radius * 0.61f + step * i
                    val band = i in separators
                    drawCircle(
                        Color.Black.copy(alpha = if (band) 0.55f else 0.34f),
                        r,
                        style = if (band) separatorStroke else groove
                    )
                    drawCircle(Color.White.copy(alpha = 0.09f), r + step * 0.46f, style = groove)
                }
                drawCircle(Color.White.copy(alpha = 0.25f), radius * 0.987f, style = groove)
                drawCircle(Color.White.copy(alpha = 0.22f), radius * 0.59f, style = groove)
                drawCircle(black, radius * 0.585f)
            }
        }
    )
}

// 缺封面时用有方向感的落日纸标，播放和暂停仍能看出唱片的转动。
@Composable
private fun PaperLabel() {
    Canvas(Modifier.fillMaxSize()) {
        val r = size.width * 0.5f
        drawCircle(Brush.verticalGradient(listOf(Color(0xFFFFE5AB), Color(0xFFD16842))))
        drawCircle(Color(0xFFFFF2CA), r * 0.32f, center + Offset(0f, -r * 0.36f))
        for (i in 0..16) {
            drawCircle(
                Color(0xFF3B2526),
                radius = r * (0.68f + 0.053f * i),
                center = Offset(0.33f * r, 2.4f * r),
                style = Stroke(r * 0.032f)
            )
        }
        drawCircle(Color(0xFF3B2526), radius = r * 0.96f, style = Stroke(r * 0.008f))
    }
}

private fun DrawScope.drawSpindle(at: Offset, radius: Float) {
    val half = Offset(radius, radius)
    drawCircle(Color(0xFF111014), radius, at)
    drawCircle(
        Brush.linearGradient(
            listOf(Color.White, Color(0xFFB4AFA8), Color(0xFF454449), Color(0xFFE1DACE)),
            start = at - half,
            end = at + half
        ),
        radius * 0.8f, at
    )
}

private fun DrawScope.drawTonearm(angle: Float) {
    val pivot = Offset(302f, 34f)
    val graphite = Color(0xFF242327)
    val steel = Color(0xFFC8C4BF)
    drawCircle(Color.Black.copy(alpha = 0.32f), 19f, pivot + Offset(1f, 3f))
    drawSpindle(pivot, 18f)
    drawCircle(graphite, 13f, pivot)
    rotate(angle, pivot) {
        val shaft = Path().apply {
            moveTo(302f, 19f)
            lineTo(302f, 136f)
            quadraticTo(302f, 145f, 297f, 152f)
            lineTo(266f, 197f)
        }
        drawPath(shaft, Color.Black.copy(alpha = 0.45f), style = Stroke(9f, cap = StrokeCap.Round))
        drawPath(shaft, steel, style = Stroke(5f))
        drawPath(shaft, Color.White, style = Stroke(1.5f))
        drawRoundRect(graphite, Offset(296f, 12f), Size(12f, 50f), CornerRadius(3f))
        drawSpindle(pivot, 10f)
        drawCircle(graphite, 3f, pivot)
        drawLine(VinylAccent, Offset(296f, 58f), Offset(308f, 58f), strokeWidth = 2f)
        rotate(34.5f, Offset(270f, 191f)) {
            drawRoundRect(Color.Black, Offset(263f, 174f), Size(15f, 35f), CornerRadius(3f))
            drawRoundRect(graphite, Offset(264f, 175f), Size(12f, 27f), CornerRadius(2f))
            drawRoundRect(VinylAccent, Offset(265f, 201f), Size(10f, 6f), CornerRadius(1f))
            drawCircle(steel, 1.7f, Offset(270f, 181f))
            drawLine(steel, Offset(276f, 192f), Offset(286f, 192f), strokeWidth = 2f)
        }
    }
}
