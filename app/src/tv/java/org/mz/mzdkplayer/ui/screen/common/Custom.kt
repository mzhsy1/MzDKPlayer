package org.mz.mzdkplayer.ui.screen.common

import android.content.Context
import android.view.InputDevice
import android.view.KeyEvent.FLAG_SOFT_KEYBOARD
import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.ShapeDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import org.mz.mzdkplayer.common.MzToastManager
import org.mz.mzdkplayer.common.MzToastState
import org.mz.mzdkplayer.ui.theme.TvListItemPalette
import org.mz.mzdkplayer.ui.theme.myIconButtonColor
import org.mz.mzdkplayer.ui.videoplayer.components.PlaybackInset

/**
 * 搜索框的浏览和编辑共用一个焦点。只有 state 版 BasicTextField 支持
 * showKeyboardOnFocus，String 重载会在方向键经过时直接启动输入法。
 */
@Composable
fun TvSearchField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: Int? = null,
    onSubmit: (() -> Unit)? = null,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var keyboardRequested by remember { mutableStateOf(false) }
    var confirmKey by remember { mutableStateOf<Key?>(null) }
    val imeVisible = WindowInsets.isImeVisible
    // 返回由输入法自己处理。收起后仍停在搜索框，再次按确定可以继续输入。
    SideEffect(imeVisible) {
        if (!imeVisible) keyboardRequested = false
    }

    val isEmpty by remember(state) { computedStateOf { state.text.isEmpty() } }
    TvFieldContainer(
        modifier = modifier,
        isEmpty = isEmpty,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
    ) { interactionSource, fieldTextStyle ->
        BasicTextField(
            state = state,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = fieldTextStyle,
            cursorBrush = SolidColor(fieldTextStyle.color),
            interactionSource = interactionSource,
            keyboardOptions = KeyboardOptions(
                imeAction = if (onSubmit == null) ImeAction.Done else ImeAction.Search,
                showKeyboardOnFocus = keyboardRequested,
            ),
            onKeyboardAction = {
                keyboard?.hide()
                keyboardRequested = false
                onSubmit?.invoke()
            },
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged {
                    if (!it.isFocused) {
                        confirmKey = null
                        keyboardRequested = false
                    }
                }
                .onPreviewKeyEvent { event ->
                    // 软键盘发来的回车和外接键盘的文字编辑交给 BasicTextField。
                    val native = event.nativeKeyEvent
                    if (native.flags and FLAG_SOFT_KEYBOARD != 0) return@onPreviewKeyEvent false
                    val hardwareKeyboard = native.source == InputDevice.SOURCE_KEYBOARD &&
                        native.device?.let {
                            !it.isVirtual && it.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
                        } == true
                    when {
                        event.key == Key.DirectionCenter ||
                            (event.key == Key.Enter && !imeVisible && !hardwareKeyboard) -> {
                            // 只响应在本框按下并松开的确定键，跳转过来时的抬键不算。
                            if (event.type == KeyEventType.KeyDown && native.repeatCount == 0) {
                                confirmKey = event.key
                            } else if (event.type == KeyEventType.KeyUp) {
                                if (confirmKey == event.key && !native.isCanceled) {
                                    if (keyboardRequested) keyboard?.show()
                                    keyboardRequested = true
                                }
                                confirmKey = null
                            }
                            true
                        }
                        event.type != KeyEventType.KeyDown -> false
                        event.key == Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
                        event.key == Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Down)
                        hardwareKeyboard -> false
                        event.key == Key.DirectionLeft -> focusManager.moveFocus(FocusDirection.Left)
                        event.key == Key.DirectionRight -> focusManager.moveFocus(FocusDirection.Right)
                        else -> false
                    }
                },
        )
    }
}

internal object DigitsOnly : InputTransformation {
    override val keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)

    override fun TextFieldBuffer.transformInput() {
        if (!asCharSequence().all(Char::isDigit)) revertAllChanges()
    }
}

// 超过五位的粘贴整体拒绝，截短会变成另一个端口。
internal val PortInput = DigitsOnly.maxLengthReject(5)

/** 连接表单等普通输入框沿用获焦即输入，和搜索框只共享外观。 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    label: String? = null,
    leadingIcon: Int? = null,
    isPassword: Boolean = false,
    isError: Boolean = false,
    enabled: Boolean = true,
    // 紧凑尺寸只给「带字段名的表单字段」用（连接表单页为了矮屏一屏放下）；
    // 搜索框这类没有 label 的输入框保持宽松高度，别被表单页的紧凑口径带跑
    compact: Boolean = label != null,
    inputTransformation: InputTransformation? = null,
    textStyle: TextStyle = TextStyle.Default,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isEmpty by remember(state) { computedStateOf { state.text.isEmpty() } }
    TvFieldContainer(
        modifier = modifier,
        isEmpty = isEmpty,
        placeholder = placeholder,
        label = label,
        leadingIcon = leadingIcon,
        isError = isError,
        enabled = enabled,
        compact = compact,
        textStyle = textStyle,
    ) { interactionSource, fieldTextStyle ->
        val inputModifier = Modifier
            .fillMaxWidth()
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyUp) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
                    Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Down)
                    Key.Back -> focusManager.moveFocus(FocusDirection.Exit)
                    Key.DirectionCenter -> keyboardController?.show()
                    else -> return@onKeyEvent false
                }
                true
            }
        if (isPassword) {
            BasicSecureTextField(
                state = state,
                modifier = inputModifier,
                enabled = enabled,
                textStyle = fieldTextStyle,
                cursorBrush = SolidColor(fieldTextStyle.color),
                interactionSource = interactionSource,
                textObfuscationMode = TextObfuscationMode.Hidden,
                onKeyboardAction = {},
            )
        } else {
            BasicTextField(
                state = state,
                modifier = inputModifier,
                enabled = enabled,
                lineLimits = TextFieldLineLimits.SingleLine,
                inputTransformation = inputTransformation,
                textStyle = fieldTextStyle,
                cursorBrush = SolidColor(fieldTextStyle.color),
                interactionSource = interactionSource,
                onKeyboardAction = {},
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvFieldContainer(
    modifier: Modifier,
    isEmpty: Boolean,
    placeholder: String,
    leadingIcon: Int?,
    label: String? = null,
    isError: Boolean = false,
    enabled: Boolean = true,
    compact: Boolean = false,
    textStyle: TextStyle = TextStyle.Default,
    content: @Composable (MutableInteractionSource, TextStyle) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isTfFocused by interactionSource.collectIsFocusedAsState()
    val shape = ShapeDefaults.Medium
    val containerColor by animateColorAsState(
        targetValue = when {
            !enabled -> Color(0xFF1A1A1A)
            isTfFocused -> Color(0xFF2F2F2F)
            else -> Color(0xFF232323)
        },
        label = "tvTextFieldContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> Color(0xFFE53935)
            !enabled -> Color(0xFF333333)
            isTfFocused -> Color.White
            else -> Color(0xFF3D3D3D)
        },
        label = "tvTextFieldBorder"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isTfFocused) 2.dp else 1.dp,
        label = "tvTextFieldBorderWidth"
    )
    val scale by animateFloatAsState(
        targetValue = if (isTfFocused) 1.02f else 1f,
        label = "tvTextFieldScale"
    )
    val contentColor = when {
        !enabled -> Color(0xFF7A7A7A)
        isError -> Color(0xFFFF8A80)
        else -> Color.White
    }
    // 调用方传进来的字号 / 字重优先，没写的部分用 tv-material3 的 bodyLarge 兜底
    val fieldTextStyle = MaterialTheme.typography.bodyLarge.merge(textStyle).copy(color = contentColor)
    val verticalPadding = if (compact) 7.dp else 16.dp
    val labelSpacing = if (compact) 2.dp else 4.dp

    Surface(
        modifier = modifier
            .scale(scale)
            .border(width = borderWidth, color = borderColor, shape = shape),
        shape = shape,
        colors = SurfaceDefaults.colors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = verticalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    painter = painterResource(leadingIcon),
                    contentDescription = null,
                    tint = if (isTfFocused) Color.White else Color(0xFF9E9E9E),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                if (label != null) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            isError -> Color(0xFFFF8A80)
                            isTfFocused -> Color.White
                            else -> Color(0xFF9E9E9E)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(labelSpacing))
                }
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (isEmpty && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            style = fieldTextStyle.copy(color = Color(0xFF6E6E6E)),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    content(interactionSource, fieldTextStyle)
                }
            }
        }
    }
}

// MyIconButton 代码保持不变
@Composable
fun MyIconButton(
    text: String,
    icon: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isFileBut: Boolean = false
) {
    val buttonWithIconContentPadding =
        PaddingValues(
            start = 6.dp,
            top = 4.dp,
            end = 10.dp,
            bottom = 4.dp
        )
    Button( // 明确指定是 Tv Material3 的 Button
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = if (isFileBut) buttonWithIconContentPadding else ButtonDefaults.ButtonWithIconContentPadding,
        shape = ButtonDefaults.shape(shape = ShapeDefaults.ExtraSmall),
        scale = ButtonDefaults.scale(focusedScale = 1.03f),
        colors = myIconButtonColor()

    ) {
        Icon(
            painter = painterResource(icon),
            modifier = if (isFileBut) Modifier.size(16.dp) else Modifier,
            contentDescription = null
        )
        Spacer(Modifier.size(6.dp))
        Text(
            text = text,
            style = if (isFileBut) MaterialTheme.typography.titleSmall.copy(
                fontSize = 10.sp
            ) else MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }


}

fun showToast(context: Context,  message: String, duration: Int = 0) {
    MzToastManager.show(message)
}

@Composable
fun rememberMzToastState() = remember { MzToastState() }

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun MzToast(state: MzToastState, overVideo: Boolean = false) {
    val background = if (overVideo) TvListItemPalette.container else Color.Black
    val foreground = if (overVideo) TvListItemPalette.content else Color.White
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = if (overVideo) Alignment.TopEnd else Alignment.BottomCenter
    ) {
        CapturedAnimatedVisibility(
            visible = state.isVisible,
            enter = if (overVideo) fadeIn() else fadeIn() + slideInVertically { it },
            exit = if (overVideo) fadeOut() else fadeOut() + slideOutVertically { it }
        ) {
            Surface(
                // 播放时留出底部的字幕和时间轴，提示放在时钟/网速下方。
                modifier = if (overVideo) {
                    Modifier.padding(top = 74.dp, end = PlaybackInset).widthIn(max = 320.dp)
                } else {
                    Modifier.padding(bottom = 80.dp)
                },
                shape = RoundedCornerShape(12.dp),
                colors = SurfaceDefaults.colors(
                    containerColor = background.copy(alpha = 0.85f),
                    contentColor = foreground
                )
            ) {
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = foreground,
                        fontSize = if (overVideo) 14.sp else 18.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    modifier = if (overVideo) Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    else Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                )
            }
        }
    }
}
