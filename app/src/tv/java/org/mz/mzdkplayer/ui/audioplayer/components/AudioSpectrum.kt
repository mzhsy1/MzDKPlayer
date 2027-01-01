package org.mz.mzdkplayer.ui.audioplayer.components

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

/** 只计算中心到右侧的频带，左右两根柱子共享同一个高度。 */
internal class AudioSpectrum {
    companion object {
        private const val SIDE_BARS = 52
        const val BAR_COUNT = SIDE_BARS * 2 + 1
        private const val BANDS = SIDE_BARS + 1
    }

    // 采集线程复用频带边界和临时缓冲。第 0 个复数包含直流和奈奎斯特分量，跳过。
    private val edges = IntArray(BANDS + 1)
    private val energy = FloatArray(BANDS)
    private val taper = FloatArray(BANDS) { i ->
        val x = i.toFloat() / SIDE_BARS
        val falloff = 1f - x * x
        0.08f + 0.92f * falloff * falloff
    }
    private val targets = FloatArray(BANDS)
    private var ageMs = 0f

    // 只有界面线程访问当前高度，绘制时无需持锁。
    private val heights = FloatArray(BANDS)
    fun heightAt(bar: Int): Float = heights[abs(bar - SIDE_BARS)]

    fun submit(fft: ByteArray) {
        val end = fft.size / 2
        if (end < 2) return
        if (edges[BANDS] != end) {
            // 低频细分，高频合并相邻采样点，避免只抽一个点而漏掉峰值。
            for (i in edges.indices) {
                val x = i.toFloat() / BANDS
                edges[i] = 1 + ((end - 1) * x * (0.06f + 0.94f * x)).toInt()
            }
        }

        for (i in energy.indices) {
            val start = edges[i]
            val stop = maxOf(start + 1, edges[i + 1])
            var sum = 0
            var peak = 0
            for (bin in start until stop) {
                val real = fft[bin * 2].toInt()
                val imaginary = fft[bin * 2 + 1].toInt()
                val power = real * real + imaginary * imaginary
                sum += power
                peak = maxOf(peak, power)
            }
            // 平均能量保留底色，峰值突出鼓点。软限幅避免重低音长时间顶格。
            val level = sqrt(0.7f * sum / (stop - start) + 0.3f * peak)
            energy[i] = level / (level + 24f)
        }

        synchronized(targets) {
            for (i in targets.indices) {
                val left = energy[maxOf(0, i - 1)]
                val right = energy[minOf(SIDE_BARS, i + 1)]
                targets[i] = (0.15f * left + 0.7f * energy[i] + 0.15f * right) * taper[i]
            }
            ageMs = 0f
        }
    }

    /** 按实际帧间隔计算升降幅度，30 Hz 和 60 Hz 的电视保持相同节奏。 */
    fun advance(elapsedMs: Float): Boolean {
        val attack = 1f - exp(-elapsedMs / 32f)
        val release = 1f - exp(-elapsedMs / 130f)
        var changed = false
        synchronized(targets) {
            ageMs += elapsedMs
            for (i in heights.indices) {
                val target = if (ageMs > 180f) 0f else targets[i]
                val delta = target - heights[i]
                if (delta == 0f) continue
                val response = if (delta > 0f) attack else release
                heights[i] = if (abs(delta) < 0.001f) target else heights[i] + delta * response
                changed = true
            }
        }
        return changed
    }
}
