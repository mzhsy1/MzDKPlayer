package org.mz.mzdkplayer.tool.logic

/** VLC 的 sub-margin 以字幕输出像素为单位，正值上移，负值下移。 */
object VlcSubtitlePosition {
    const val MAX_PX = 200
    const val STEP_PX = 10

    fun clamp(px: Int): Int = px.coerceIn(-MAX_PX, MAX_PX)

    fun format(px: Int): String = if (px > 0) "+$px px" else "$px px"
}
