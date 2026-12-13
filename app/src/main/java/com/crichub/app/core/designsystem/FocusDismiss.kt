package com.crichub.app.core.designsystem

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.crichub.app.R

@Stable
class TextInputFocusRegistry(
    private val parent: TextInputFocusRegistry? = null,
) {
    private val boundsMap = LinkedHashMap<Any, Rect>()

    fun updateBounds(key: Any, rect: Rect) {
        boundsMap[key] = rect
        parent?.updateBounds(key, rect)
    }

    fun remove(key: Any) {
        boundsMap.remove(key)
        parent?.remove(key)
    }

    fun containsPointInWindow(pointInWindow: Offset): Boolean {
        val hit = boundsMap.values.any { rect ->
            pointInWindow.x in (rect.left - 24f)..(rect.right + 24f) &&
                pointInWindow.y in (rect.top - 24f)..(rect.bottom + 24f)
        }
        return hit || (parent?.containsPointInWindow(pointInWindow) == true)
    }
}

val LocalTextInputFocusRegistry = compositionLocalOf<TextInputFocusRegistry?> { null }

/**
 * Registers this input field's window bounds with the nearest [DismissFocusContainer]
 * so tapping inside this (or any other) input field keeps focus intact while tapping
 * anywhere outside clears focus and dismisses the keyboard.
 */
fun Modifier.trackTextInputFocus(): Modifier = composed {
    val registry = LocalTextInputFocusRegistry.current
    val key = remember { Any() }
    DisposableEffect(registry, key) {
        onDispose {
            registry?.remove(key)
        }
    }
    if (registry == null) {
        this
    } else {
        this.onGloballyPositioned { coords ->
            if (coords.isAttached) {
                registry.updateBounds(key, coords.boundsInWindow())
            } else {
                registry.remove(key)
            }
        }
    }
}

/**
 * Automatically clears focus when the software keyboard is dismissed (e.g., via system Back
 * or the keyboard minimize button) after having opened for this field.
 */
@OptIn(ExperimentalLayoutApi::class)
fun Modifier.clearFocusOnKeyboardDismiss(): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    var keyboardAppearedSinceLastFocused by remember { mutableStateOf(false) }

    if (isFocused) {
        val imeVisible = WindowInsets.isImeVisible
        val focusManager = LocalFocusManager.current
        LaunchedEffect(imeVisible) {
            if (imeVisible) {
                keyboardAppearedSinceLastFocused = true
            } else if (keyboardAppearedSinceLastFocused) {
                keyboardAppearedSinceLastFocused = false
                focusManager.clearFocus(force = true)
            }
        }
    }

    onFocusChanged { focusState ->
        if (isFocused != focusState.isFocused) {
            isFocused = focusState.isFocused
            if (isFocused) {
                keyboardAppearedSinceLastFocused = false
            }
        }
    }
}

/**
 * Wraps a window root (Activity, ModalBottomSheet, or Dialog content) so tapping anywhere
 * outside registered text input fields—including on empty backgrounds, cards, switches,
 * chips, or buttons—clears text field focus and hides the soft keyboard without blocking
 * child clicks or scrolling.
 */
@Composable
fun DismissFocusContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val parentRegistry = LocalTextInputFocusRegistry.current
    val registry = remember(parentRegistry) { TextInputFocusRegistry(parent = parentRegistry) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val viewConfiguration = LocalViewConfiguration.current
    var containerCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    CompositionLocalProvider(LocalTextInputFocusRegistry provides registry) {
        Box(
            modifier = modifier
                .onGloballyPositioned { containerCoords = it }
                .pointerInput(registry, focusManager, keyboardController, viewConfiguration) {
                    awaitEachGesture {
                        val down = awaitFirstDown(
                            requireUnconsumed = false,
                            pass = PointerEventPass.Initial,
                        )
                        val downPosition = down.position
                        var movedPastSlop = false
                        var upChange: PointerInputChange? = null

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            val changes = event.changes
                            if (changes.size > 1) {
                                movedPastSlop = true
                            }
                            val tracked = changes.firstOrNull { it.id == down.id } ?: changes.firstOrNull()
                            if (tracked == null) break
                            if ((tracked.position - downPosition).getDistance() > viewConfiguration.touchSlop) {
                                movedPastSlop = true
                            }
                            if (tracked.changedToUpIgnoreConsumed()) {
                                upChange = tracked
                                break
                            }
                            if (!tracked.pressed) {
                                break
                            }
                        }

                        if (!movedPastSlop && upChange != null) {
                            val coords = containerCoords
                            val pointInWindow = if (coords != null && coords.isAttached) {
                                coords.localToWindow(upChange.position)
                            } else {
                                upChange.position
                            }
                            if (!registry.containsPointInWindow(pointInWindow)) {
                                focusManager.clearFocus(force = true)
                                keyboardController?.hide()
                            }
                        }
                    }
                },
        ) {
            content()
        }
    }
}

/**
 * Drop-in replacement for Material 3 [OutlinedTextField] that:
 * 1. Registers its bounds with [DismissFocusContainer] so tapping outside blurs cleanly.
 * 2. Clears focus if the soft keyboard is dismissed via system Back.
 * 3. Clears focus and hides the keyboard on IME Done/Search when no custom action overrides it.
 */
@Composable
fun CricHubOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    prefix: @Composable (() -> Unit)? = null,
    suffix: @Composable (() -> Unit)? = null,
    supportingText: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions? = null,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    minLines: Int = 1,
    interactionSource: MutableInteractionSource? = null,
    shape: Shape = OutlinedTextFieldDefaults.shape,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
    showClearButton: Boolean = true,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val resolvedKeyboardOptions = if (singleLine && keyboardOptions.imeAction == ImeAction.Default) {
        keyboardOptions.copy(imeAction = ImeAction.Done)
    } else {
        keyboardOptions
    }
    val resolvedKeyboardActions = keyboardActions ?: KeyboardActions(
        onDone = {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        },
        onSearch = {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        },
    )

    val canShowClear = showClearButton && enabled && !readOnly && value.isNotEmpty()
    val resolvedTrailingIcon: @Composable (() -> Unit)? = when {
        canShowClear && trailingIcon != null -> {
            {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    IconButton(
                        onClick = { onValueChange("") },
                        modifier = Modifier.testTag("clear_input_button"),
                    ) {
                        Icon(
                            imageVector = CricHubIcons.Close,
                            contentDescription = stringResource(R.string.action_clear_input),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    trailingIcon()
                }
            }
        }
        canShowClear -> {
            {
                IconButton(
                    onClick = { onValueChange("") },
                    modifier = Modifier.testTag("clear_input_button"),
                ) {
                    Icon(
                        imageVector = CricHubIcons.Close,
                        contentDescription = stringResource(R.string.action_clear_input),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        else -> trailingIcon
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .trackTextInputFocus()
            .clearFocusOnKeyboardDismiss(),
        enabled = enabled,
        readOnly = readOnly,
        textStyle = textStyle,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = resolvedTrailingIcon,
        prefix = prefix,
        suffix = suffix,
        supportingText = supportingText,
        isError = isError,
        visualTransformation = visualTransformation,
        keyboardOptions = resolvedKeyboardOptions,
        keyboardActions = resolvedKeyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        minLines = minLines,
        interactionSource = interactionSource,
        shape = shape,
        colors = colors,
    )
}
