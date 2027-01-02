package org.mz.mzdkplayer.ui.screen.common

import android.content.Context
import android.view.InputDevice
import android.view.KeyEvent.FLAG_SOFT_KEYBOARD
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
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

@Composable
fun TvSearchField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: Int? = null,
    onSubmit: (() -> Unit)? = null,
) {
    TvTextField(
        state = state,
        modifier = modifier,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        confirmToEdit = true,
        onSubmit = onSubmit,
    )
}

internal object DigitsOnly : InputTransformation {
    override val keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)

    override fun TextFieldBuffer.transformInput() {
        if (!asCharSequence().all(Char::isDigit)) revertAllChanges()
    }
}

// 超过五位的粘贴整体拒绝，截短会变成另一个端口。
internal val PortInput = DigitsOnly.maxLength(5)

/** 搜索和连接表单按确定键才弹出输入法，季集等数字框保留获焦即编辑。 */
@OptIn(ExperimentalLayoutApi::class)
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
    compact: Boolean = label != null,
    inputTransformation: InputTransformation? = null,
    textStyle: TextStyle = TextStyle.Default,
    accentColor: Color = Color.White,
    confirmToEdit: Boolean = label != null,
    onSubmit: (() -> Unit)? = null,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var keyboardRequested by remember { mutableStateOf(false) }
    var confirmKey by remember { mutableStateOf<Key?>(null) }
    val imeVisible = WindowInsets.isImeVisible
    // 返回由输入法自己处理。收起后仍停在输入框，再次按确定可以继续输入。
    LaunchedEffect(imeVisible) {
        if (!imeVisible) keyboardRequested = false
    }

    val inputModifier = Modifier
        .fillMaxWidth()
        .semantics { if (label != null) contentDescription = label }
        .onFocusChanged {
            if (!it.isFocused) {
                confirmKey = null
                keyboardRequested = false
            }
        }
        .onPreviewKeyEvent { event ->
            if (!confirmToEdit) return@onPreviewKeyEvent false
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
        }
    val editor = if (confirmToEdit) inputModifier else inputModifier.onKeyEvent { event ->
        if (event.type != KeyEventType.KeyUp) return@onKeyEvent false
        when (event.key) {
            Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
            Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Down)
            Key.Back -> focusManager.moveFocus(FocusDirection.Exit)
            Key.DirectionCenter -> keyboard?.show()
            else -> return@onKeyEvent false
        }
        true
    }
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val isEmpty by remember(state) { derivedStateOf { state.text.isEmpty() } }
    val isForm = label != null
    val fieldPosition = remember { BringIntoViewRequester() }
    LaunchedEffect(focused, imeVisible) {
        if (isForm && focused) fieldPosition.bringIntoView()
    }
    val shape = if (isForm) RoundedCornerShape(11.dp) else ShapeDefaults.Medium
    val containerColor by animateColorAsState(
        targetValue = when {
            !enabled -> Color(0xFF1A1A1A)
            isForm && focused -> accentColor.copy(alpha = 0.13f).compositeOver(Color(0xFF19191F))
            isForm -> Color(0xFF23232C)
            focused -> Color(0xFF2F2F2F)
            else -> Color(0xFF232323)
        },
        label = "tvTextFieldContainer",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> Color(0xFFFF867E)
            !enabled -> Color(0xFF333333)
            focused -> accentColor
            isForm -> Color(0xFF393943)
            else -> Color(0xFF3D3D3D)
        },
        label = "tvTextFieldBorder",
    )
    val borderWidth by animateDpAsState(if (focused) 2.dp else 1.dp, label = "tvTextFieldBorderWidth")
    val scale by animateFloatAsState(
        targetValue = if (!focused) 1f else if (isForm) 1.01f else 1.02f,
        label = "tvTextFieldScale",
    )
    val contentColor = when {
        !enabled -> Color(0xFF7A7A7A)
        isError -> Color(0xFFFFA19A)
        else -> Color.White
    }
    val fieldTextStyle = MaterialTheme.typography.bodyLarge.merge(textStyle).copy(color = contentColor)
    val keyboardOptions = KeyboardOptions(
        imeAction = if (onSubmit == null) ImeAction.Done else ImeAction.Search,
        showKeyboardOnFocus = !confirmToEdit || keyboardRequested,
        autoCorrectEnabled = if (isPassword || isForm) false else null,
        keyboardType = if (isPassword) KeyboardType.Password else KeyboardType.Unspecified,
    )
    val finishInput: () -> Unit = {
        if (confirmToEdit) {
            keyboard?.hide()
            keyboardRequested = false
            onSubmit?.invoke()
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .bringIntoViewRequester(fieldPosition)
            .scale(scale)
            .background(containerColor, shape)
            .border(borderWidth, borderColor, shape)
            .heightIn(min = if (compact) 44.dp else 56.dp)
            .padding(horizontal = 14.dp, vertical = if (isForm) 8.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                painter = painterResource(leadingIcon),
                contentDescription = null,
                tint = if (focused) borderColor else Color(0xFFABAAB9),
                modifier = Modifier.size(if (isForm) 18.dp else 20.dp),
            )
            Spacer(Modifier.width(12.dp))
        }
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = if (isError) contentColor else if (focused) Color.White else Color(0xFFD5D4DF),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(144.dp),
            )
        }
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (isEmpty && placeholder.isNotEmpty()) {
                Text(
                    text = placeholder,
                    style = fieldTextStyle.copy(color = if (isForm) Color(0xFFA1A2B3) else Color(0xFF6E6E6E)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isPassword) {
                BasicSecureTextField(
                    state = state,
                    modifier = editor,
                    enabled = enabled,
                    textStyle = fieldTextStyle,
                    cursorBrush = SolidColor(contentColor),
                    interactionSource = interactionSource,
                    keyboardOptions = keyboardOptions,
                    textObfuscationMode = TextObfuscationMode.Hidden,
                    onKeyboardAction = { finishInput() },
                )
            } else {
                BasicTextField(
                    state = state,
                    modifier = editor,
                    enabled = enabled,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    inputTransformation = inputTransformation,
                    textStyle = fieldTextStyle,
                    cursorBrush = SolidColor(contentColor),
                    interactionSource = interactionSource,
                    keyboardOptions = keyboardOptions,
                    onKeyboardAction = { finishInput() },
                )
            }
        }
    }
}

@Composable
fun MyIconButton(
    text: String,
    icon: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    enabled: Boolean = true,
    isFileBut: Boolean = false,
    accentColor: Color? = null,
    destructive: Boolean = false,
    fillWidth: Boolean = false,
) {
    val shape = RoundedCornerShape(if (isFileBut) 9.dp else 13.dp)
    val focusColor = when {
        destructive -> Color(0xFFFF918D)
        accentColor != null -> accentColor
        else -> TvListItemPalette.focusedContainer
    }
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = if (isFileBut) PaddingValues(8.dp, 4.dp)
            else PaddingValues(if (fillWidth) 10.dp else 16.dp, 10.dp),
        shape = ButtonDefaults.shape(shape = shape),
        scale = ButtonDefaults.scale(focusedScale = 1.035f, pressedScale = 0.98f),
        colors = myIconButtonColor(accentColor?.let { lerp(it, Color.White, 0.18f) }, destructive),
        border = ButtonDefaults.border(
            border = Border(BorderStroke(1.dp, Color.White.copy(alpha = 0.11f)), shape = shape),
            focusedBorder = Border(BorderStroke(2.dp, focusColor), inset = 2.dp, shape = shape),
            pressedBorder = Border.None,
            disabledBorder = Border.None,
            focusedDisabledBorder = Border(BorderStroke(2.dp, Color.Gray), shape = shape),
        ),
    ) {
        Row(
            modifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier,
            horizontalArrangement = Arrangement.spacedBy(if (isFileBut) 5.dp else 8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(icon),
                modifier = Modifier.size(if (isFileBut) 16.dp else ButtonDefaults.IconSize),
                contentDescription = null,
            )
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                fontSize = if (isFileBut) 10.sp else 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
        AnimatedVisibility(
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
