package org.mz.mzdkplayer.ui.videoplayer.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonColors
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.DenseListItem
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.FilterChip
import androidx.tv.material3.FilterChipDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.ListItemDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Switch
import androidx.tv.material3.SwitchDefaults
import androidx.tv.material3.Text
import org.mz.mzdkplayer.R
import org.mz.mzdkplayer.data.model.DanmakuScreenRatio
import org.mz.mzdkplayer.data.model.DanmakuSettings
import org.mz.mzdkplayer.data.model.DanmakuType
import org.mz.mzdkplayer.data.model.parseDanmakuBlockedWords
import org.mz.mzdkplayer.ui.screen.common.MyIconButton
import org.mz.mzdkplayer.ui.screen.common.TvDialog
import org.mz.mzdkplayer.ui.screen.common.TvTextField
import org.mz.mzdkplayer.ui.theme.TvListItemPalette
import org.mz.mzdkplayer.ui.theme.myIconButtonColor
import org.mz.mzdkplayer.ui.theme.mySideFilterChipColor
import org.mz.mzdkplayer.ui.theme.mySideListItemColor

@Composable
internal fun playbackSwitchColors() = SwitchDefaults.colors(
    uncheckedThumbColor = TvListItemPalette.selectedContainer,
    uncheckedTrackColor = TvListItemPalette.container,
    uncheckedBorderColor = TvListItemPalette.selectedContainer,
    checkedThumbColor = TvListItemPalette.focusedSelectedContent,
    checkedTrackColor = TvListItemPalette.focusedSelectedContainer,
    checkedBorderColor = TvListItemPalette.focusedSelectedContent
)

// 公共圆形按钮组件
@Composable
fun CircularIconButton(
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    size: Int = 32,
    iconSize: Int = 18,
    enabled: Boolean = true,
    colors: ButtonColors = myIconButtonColor()
) {
    Button(
        onClick = onClick,
        modifier = modifier.size(size.dp),
        shape = ButtonDefaults.shape(shape = CircleShape),
        scale = ButtonDefaults.scale(1.0f),
        enabled = enabled,
        colors = colors,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = icon,
                modifier = Modifier.size(iconSize.dp),
                contentDescription = null
            )
        }
    }
}

// 公共数值控制组件
@Composable
fun NumberControl(
    value: Int,
    onValueChange: (Int) -> Unit,
    maxValue: Int = Int.MAX_VALUE,
    minValue: Int = Int.MIN_VALUE,
    label: String = "",
    /** 每按一次 ± 的步进，默认 1 */
    step: Int = 1,
    /** 中间那块显示什么，默认就是数值本身（例如字幕偏移要显示成 "+0.5 秒"） */
    displayValue: (Int) -> String = { it.toString() },
    /** 控件上方的说明，例如字幕偏移支持的格式。 */
    subtitle: String? = null,
    // 全局设置页沿用原有配色，播放面板单独传入列表配色。
    containerColor: Color = Color(0xFF333333),
    contentColor: Color = Color.White,
    buttonColors: ButtonColors = ButtonDefaults.colors(
        containerColor = Color(0xFF444444),
        contentColor = Color.White,
        focusedContainerColor = Color.White,
        focusedContentColor = Color(0xFF444444)
    )
) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = contentColor.copy(alpha = 0.8f),
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (label.isNotEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .background(containerColor, shape = RoundedCornerShape(6.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        label,
                        color = contentColor,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))
            }

            // 减少按钮
            CircularIconButton(
                onClick = {
                    val next = value - step
                    if (next >= minValue) {
                        onValueChange(next)
                    }
                },
                icon = Icons.Rounded.KeyboardArrowDown,
                colors = buttonColors
            )

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .background(containerColor, shape = RoundedCornerShape(6.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    displayValue(value),
                    color = contentColor,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // 增加按钮
            CircularIconButton(
                onClick = {
                    val next = value + step
                    if (next <= maxValue) {
                        onValueChange(next)
                    }
                },
                icon = Icons.Rounded.KeyboardArrowUp,
                colors = buttonColors
            )
        }
    }
}

private val screenAreas = DanmakuScreenRatio.entries.sortedBy { it.ratioValue }

@Composable
internal fun DanmakuPanel(settings: DanmakuSettings, push: (DanmakuSettings) -> Unit) {
    val initialFocus = remember { FocusRequester() }
    val scroll = rememberScrollState()
    var editingWords by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { initialFocus.requestFocus() }

    Column(Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.ui_label_danmaku_settings),
            fontWeight = FontWeight.Bold,
            color = TvListItemPalette.content,
            fontSize = 24.sp,
            modifier = Modifier.padding(start = 28.dp, top = 20.dp, bottom = 12.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    drawContent()
                    // 电视端看不到触摸滚动提示，用右侧滑块标出下方还有设置。
                    val max = scroll.maxValue
                    if (max in 1 until Int.MAX_VALUE) {
                        val scale = size.height / (size.height + max)
                        val top = scroll.value * scale
                        val x = size.width - 4.dp.toPx()
                        drawLine(
                            color = TvListItemPalette.content.copy(alpha = 0.35f),
                            start = Offset(x, top),
                            end = Offset(x, top + size.height * scale),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
                .verticalScroll(scroll)
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DanmakuSwitch(
                title = stringResource(R.string.ui_label_danmaku_toggle),
                checked = settings.isSwitchEnabled,
                modifier = Modifier.focusRequester(initialFocus)
            ) { push(settings.copy(isSwitchEnabled = it)) }

            DanmakuAdjustment(
                title = stringResource(R.string.danmaku_scroll_speed),
                value = settings.scrollSpeedPercent,
                displayValue = danmakuSpeedLabel(settings.scrollSpeedPercent),
                range = DanmakuSettings.SCROLL_SPEED_RANGE,
                step = 10
            ) { push(settings.copy(scrollSpeedPercent = it)) }

            DanmakuAdjustment(
                title = stringResource(R.string.danmaku_fixed_duration),
                value = settings.fixedDurationSeconds,
                displayValue = if (settings.fixedDurationSeconds == 0) {
                    stringResource(R.string.danmaku_default_duration)
                } else {
                    "${settings.fixedDurationSeconds} ${stringResource(R.string.unit_seconds)}"
                },
                range = DanmakuSettings.FIXED_DURATION_RANGE,
                step = 1
            ) { push(settings.copy(fixedDurationSeconds = it)) }

            OffsetAdjustment(settings.timeOffsetMs) { push(settings.copy(timeOffsetMs = it)) }

            DenseListItem(
                selected = false,
                onClick = { editingWords = true },
                shape = ListItemDefaults.shape(RoundedCornerShape(10.dp)),
                colors = mySideListItemColor(),
                headlineContent = { Text(stringResource(R.string.danmaku_blocked_words), fontSize = 15.sp) },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.danmaku_blocked_words_count, settings.blockedWords.size),
                            fontSize = 14.sp
                        )
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                    }
                }
            )
            DanmakuSwitch(
                title = stringResource(R.string.danmaku_merge_duplicates),
                checked = settings.mergeDuplicates
            ) { push(settings.copy(mergeDuplicates = it)) }
            BlockedTypes(settings.selectedTypes) { push(settings.copy(selectedTypes = it)) }

            val area = DanmakuScreenRatio.fromDisplayName(settings.selectedRatio)
            DanmakuAdjustment(
                title = stringResource(R.string.ui_label_danmaku_display_area),
                value = screenAreas.indexOf(area),
                displayValue = area.localizedName(),
                range = screenAreas.indices,
                step = 1
            ) { push(settings.copy(selectedRatio = screenAreas[it].getDisplayName())) }
            DanmakuAdjustment(
                title = stringResource(R.string.ui_label_danmaku_font_size),
                value = settings.fontSize,
                displayValue = "${settings.fontSize}%",
                range = DanmakuSettings.FONT_SIZE_RANGE,
                step = 5
            ) { push(settings.copy(fontSize = it)) }
            DanmakuAdjustment(
                title = stringResource(R.string.danmaku_opacity),
                value = settings.transparency,
                displayValue = "${settings.transparency}%",
                range = DanmakuSettings.OPACITY_RANGE,
                step = 5
            ) { push(settings.copy(transparency = it)) }
        }
    }

    if (editingWords) {
        BlockedWordsDialog(
            words = settings.blockedWords,
            onDismiss = { editingWords = false },
            onSave = {
                push(settings.copy(blockedWords = it))
                editingWords = false
            }
        )
    }
}

@Composable
private fun DanmakuSwitch(
    title: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onToggle: (Boolean) -> Unit
) {
    DenseListItem(
        modifier = modifier,
        selected = checked,
        onClick = { onToggle(!checked) },
        shape = ListItemDefaults.shape(RoundedCornerShape(10.dp)),
        colors = mySideListItemColor(),
        headlineContent = { Text(title, fontSize = 15.sp, lineHeight = 19.sp) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, colors = playbackSwitchColors()) }
    )
}

@Composable
private fun DanmakuAdjustment(
    title: String,
    value: Int,
    displayValue: String,
    range: IntRange,
    step: Int,
    onChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, modifier = Modifier.weight(1f), color = TvListItemPalette.content, fontSize = 15.sp)
        AdjustmentButton(
            text = "−",
            modifier = Modifier.width(36.dp).semantics { contentDescription = "$title −" },
            enabled = value > range.first
        ) { onChange((value - step).coerceIn(range)) }
        Text(
            text = displayValue,
            modifier = Modifier.width(80.dp),
            color = TvListItemPalette.focusedSelectedContainer,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        AdjustmentButton(
            text = "+",
            modifier = Modifier.width(36.dp).semantics { contentDescription = "$title +" },
            enabled = value < range.last
        ) { onChange((value + step).coerceIn(range)) }
    }
}

@Composable
private fun AdjustmentButton(
    text: String,
    modifier: Modifier,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Button(
        modifier = modifier.heightIn(min = 34.dp),
        onClick = onClick,
        enabled = enabled,
        colors = myIconButtonColor(),
        contentPadding = PaddingValues(0.dp),
        shape = ButtonDefaults.shape(shape = RoundedCornerShape(9.dp)),
        border = ButtonDefaults.border(
            focusedDisabledBorder = Border(
                BorderStroke(2.dp, TvListItemPalette.selectedContainer),
                shape = RoundedCornerShape(9.dp)
            )
        ),
        scale = ButtonDefaults.scale(focusedScale = 1.04f)
    ) { Text(text, fontSize = 14.sp) }
}

@Composable
private fun OffsetAdjustment(offsetMs: Int, onChange: (Int) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.danmaku_offset), color = TvListItemPalette.content, fontSize = 15.sp)
            Text(danmakuOffsetLabel(offsetMs), color = TvListItemPalette.focusedSelectedContainer, fontSize = 15.sp)
        }
        Text(
            text = stringResource(R.string.danmaku_offset_hint),
            color = TvListItemPalette.content.copy(alpha = 0.75f),
            fontSize = 13.sp,
            lineHeight = 17.sp
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (step in listOf(-5000, -500, 0, 500, 5000)) {
                val target = if (step == 0) 0 else (offsetMs + step).coerceIn(DanmakuSettings.TIME_OFFSET_RANGE_MS)
                AdjustmentButton(
                    text = if (step == 0) stringResource(R.string.danmaku_offset_reset) else danmakuOffsetLabel(step),
                    modifier = Modifier.weight(if (step == 0) 1.25f else 1f),
                    enabled = target != offsetMs
                ) { onChange(target) }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun BlockedTypes(selected: Set<String>, onChange: (Set<String>) -> Unit) {
    Text(
        text = stringResource(R.string.danmaku_block_types),
        modifier = Modifier.padding(start = 12.dp, top = 4.dp),
        color = TvListItemPalette.content,
        fontSize = 15.sp
    )
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
        maxItemsInEachRow = 2,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (type in DanmakuType.entries) {
            // 旧版用中文名存储，切换界面语言时仍按同一键增删。
            val key = type.getDisplayName()
            val blocked = key in selected
            FilterChip(
                modifier = Modifier.weight(1f),
                selected = blocked,
                onClick = { onChange(if (blocked) selected - key else selected + key) },
                colors = mySideFilterChipColor(),
                scale = FilterChipDefaults.scale(focusedScale = 1.04f),
                leadingIcon = {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp).alpha(if (blocked) 1f else 0f)
                    )
                }
            ) { Text(type.localizedName(), fontSize = 14.sp) }
        }
    }
}

@Composable
private fun BlockedWordsDialog(words: List<String>, onDismiss: () -> Unit, onSave: (List<String>) -> Unit) {
    val input = rememberTextFieldState(words.joinToString(", "))
    val focus = remember { FocusRequester() }
    TvDialog(onDismissRequest = onDismiss, modifier = Modifier.width(460.dp)) {
        LaunchedEffect(Unit) { focus.requestFocus() }
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(stringResource(R.string.danmaku_blocked_words), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.danmaku_blocked_words_hint), style = MaterialTheme.typography.bodyMedium)
            TvTextField(
                state = input,
                modifier = Modifier.focusRequester(focus),
                confirmToEdit = true
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)
            ) {
                MyIconButton(
                    text = stringResource(R.string.ui_label_clear),
                    icon = R.drawable.delete24dp,
                    onClick = {
                        input.setTextAndPlaceCursorAtEnd("")
                        focus.requestFocus()
                    }
                )
                MyIconButton(
                    text = stringResource(R.string.ui_label_cancel),
                    icon = R.drawable.close24dp,
                    onClick = onDismiss
                )
                MyIconButton(
                    text = stringResource(R.string.phone_action_save),
                    icon = R.drawable.save24dp,
                    onClick = { onSave(parseDanmakuBlockedWords(input.text.toString())) }
                )
            }
        }
    }
}
