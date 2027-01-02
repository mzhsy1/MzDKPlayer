package org.mz.mzdkplayer.data.model

data class DanmakuSettings(
    val isSwitchEnabled: Boolean = false,
    val selectedRatio: String = "1/12",
    val fontSize: Int = 100,
    val transparency: Int = 100,
    val selectedTypes: Set<String> = emptySet(),
    val scrollSpeedPercent: Int = 100,
    /** 正数延后显示，负数提前显示。 */
    val timeOffsetMs: Int = 0,
    val mergeDuplicates: Boolean = false,
    val blockedWords: List<String> = emptyList(),
    /** 0 沿用渲染器默认时长。 */
    val fixedDurationSeconds: Int = 0,
) {
    companion object {
        val FONT_SIZE_RANGE = 10..200
        val OPACITY_RANGE = 0..100
        val SCROLL_SPEED_RANGE = 50..200
        val FIXED_DURATION_RANGE = 0..10
        val TIME_OFFSET_RANGE_MS = -120_000..120_000
    }

    internal fun clamped() = copy(
        fontSize = fontSize.coerceIn(FONT_SIZE_RANGE),
        transparency = transparency.coerceIn(OPACITY_RANGE),
        scrollSpeedPercent = scrollSpeedPercent.coerceIn(SCROLL_SPEED_RANGE),
        timeOffsetMs = timeOffsetMs.coerceIn(TIME_OFFSET_RANGE_MS),
        fixedDurationSeconds = fixedDurationSeconds.coerceIn(FIXED_DURATION_RANGE),
    )
}

/** 保留短语内部空格、首次输入的大小写及顺序，便于再次编辑。 */
fun parseDanmakuBlockedWords(text: String): List<String> =
    text.splitToSequence('\n', '\r', ',', '，', ';', '；')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .toList()
