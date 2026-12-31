package org.mz.mzdkplayer.ui.theme

import androidx.compose.runtime.compositionLocalOf

/** 关闭时统一使用轻量背景。开启后各页面仍需判断系统版本和设备能力。 */
internal val LocalAdvancedVisualEffects = compositionLocalOf { true }
