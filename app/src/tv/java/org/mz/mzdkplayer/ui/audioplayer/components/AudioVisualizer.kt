package org.mz.mzdkplayer.ui.audioplayer.components

import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.audiofx.Visualizer
import android.util.Log
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
internal fun AudioVisualizer(audioSessionId: Int, modifier: Modifier = Modifier) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    if (audioSessionId <= 0 || !lifecycle.isAtLeast(Lifecycle.State.STARTED)) return

    val spectrum = remember(audioSessionId) { AudioSpectrum() }
    val frame = remember(spectrum) { mutableLongStateOf(0L) }
    LaunchedEffect(spectrum) {
        val capture = launch(Dispatchers.IO) { captureSpectrum(audioSessionId, spectrum) }
        var previous = 0L
        while (capture.isActive) {
            withFrameNanos { now ->
                val elapsedMs = if (previous == 0L) 16f else (now - previous) / 1_000_000f
                previous = now
                if (spectrum.advance(elapsedMs)) frame.longValue = now
            }
        }
        // 采集设备失效时清掉最后一帧，避免条形停在屏幕上。
        frame.longValue = 0L
    }

    // 限制每帧重绘范围，频谱变化不需要重新绘制唱片、歌词和整个背景。
    Spacer(modifier.graphicsLayer { clip = true }.drawWithCache {
        val pitch = size.width / AudioSpectrum.BAR_COUNT
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = pitch * 0.58f
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                0f, 0f, 0f, size.height,
                VinylAccent.copy(alpha = 0.58f).toArgb(),
                VinylAccent.copy(alpha = 0.09f).toArgb(),
                Shader.TileMode.CLAMP
            )
        }
        val lines = FloatArray(AudioSpectrum.BAR_COUNT * 4)
        val bottom = size.height + paint.strokeWidth / 2f
        onDrawBehind {
            if (frame.longValue == 0L) return@onDrawBehind
            var count = 0
            for (i in 0 until AudioSpectrum.BAR_COUNT) {
                val height = spectrum.heightAt(i) * size.height
                if (height < 1f) continue
                val x = (i + 0.5f) * pitch
                lines[count++] = x
                lines[count++] = bottom
                lines[count++] = x
                lines[count++] = bottom - height
            }
            if (count > 0) drawIntoCanvas { it.nativeCanvas.drawLines(lines, 0, count, paint) }
        }
    })
}

/** 在后台按独立节奏读取 FFT，复用同一个数组，不持有系统回调中的临时数据。 */
private suspend fun captureSpectrum(audioSessionId: Int, spectrum: AudioSpectrum) {
    try {
        val visualizer = Visualizer(audioSessionId)
        try {
            val range = Visualizer.getCaptureSizeRange()
            val size = 512.coerceIn(range[0], range[1])
            if (visualizer.setCaptureSize(size) != Visualizer.SUCCESS ||
                visualizer.setEnabled(true) != Visualizer.SUCCESS
            ) return
            val fft = ByteArray(size)
            while (currentCoroutineContext().isActive) {
                if (visualizer.getFft(fft) != Visualizer.SUCCESS) break
                spectrum.submit(fft)
                delay(50)
            }
        } finally {
            visualizer.release()
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: RuntimeException) {
        // 部分电视没有实现 Visualizer，或播放中权限、音频会话失效。
        Log.w("AudioVisualizer", "Spectrum unavailable for session $audioSessionId", error)
    }
}
