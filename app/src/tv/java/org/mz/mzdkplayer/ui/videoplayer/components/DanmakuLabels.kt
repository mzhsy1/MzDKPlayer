package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.DanmakuScreenRatio
import org.mz.mzdkplayer.data.model.DanmakuType
import java.util.Locale

// 中文名称仍作为旧版偏好键使用，界面随应用语言切换。
@Composable
internal fun DanmakuScreenRatio.localizedName(): String =
    if (this == DanmakuScreenRatio.FULL) stringResource(R.string.danmaku_area_full)
    else getDisplayName()

@Composable
internal fun DanmakuType.localizedName(): String = stringResource(
    when (this) {
        DanmakuType.ROLLING -> R.string.danmaku_type_rolling
        DanmakuType.TOP -> R.string.danmaku_type_top
        DanmakuType.BOTTOM -> R.string.danmaku_type_bottom
        DanmakuType.COLORFUL -> R.string.danmaku_type_colored
    }
)

@Composable
internal fun danmakuOffsetLabel(offsetMs: Int): String {
    val seconds = when {
        offsetMs == 0 -> "0"
        offsetMs % 1000 == 0 -> String.format(Locale.ROOT, "%+d", offsetMs / 1000)
        else -> String.format(Locale.ROOT, "%+.1f", offsetMs / 1000.0)
    }
    return "$seconds ${stringResource(R.string.unit_seconds)}"
}

internal fun danmakuSpeedLabel(percent: Int): String = String.format(Locale.ROOT, "%.1f×", percent / 100.0)
