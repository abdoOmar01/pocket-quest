package com.pocketquest.launcher.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketquest.launcher.model.EmojiFinder
import com.pocketquest.launcher.pixel.EmojiArt
import com.pocketquest.launcher.ui.theme.Arabic
import com.pocketquest.launcher.ui.theme.Retro
import kotlin.math.roundToInt

/** Emoji in text are drawn in pixels (EQUIP > ICON STYLE). */
val LocalPixelEmoji = compositionLocalOf { false }

/** A character that is there, for the cursor and TalkBack, but not seen. */
private val Unseen = SpanStyle(color = Color.Transparent)

/** Pictures for the emoji in a text. Those without one, yet or at all, stay as the phone draws them. */
@Immutable
internal class PixelEmoji(private val pictures: Map<String, ImageBitmap>) {
    val isEmpty get() = pictures.isEmpty()

    private fun find(text: String): List<Pair<IntRange, ImageBitmap>> =
        if (isEmpty) emptyList() else EmojiFinder.find(text).mapNotNull { at -> pictures[text.substring(at)]?.let { at to it } }

    /** Hides the characters in [text] that [draw] puts pictures over. */
    fun spans(text: String) = find(text).map { (at, _) -> AnnotatedString.Range(Unseen, at.first, at.last + 1) }

    fun DrawScope.draw(layout: TextLayoutResult, left: Float = 0f, top: Float = 0f) {
        // What an ellipsis stands for isn't shown.
        val end = layout.getLineEnd(layout.lineCount - 1, visibleEnd = true)
        for ((at, picture) in find(layout.layoutInput.text.text)) {
            if (at.first >= end) continue
            val box = layout.getPathForRange(at.first, at.last + 1).getBounds()
            if (box.width <= 0f) continue
            // Whole pixels of the screen for each of the picture's, if they fit within the character or very nearly.
            val times = (box.width * 1.05f / picture.width).toInt()
            val side = if (times > 0) times * picture.width else box.width.roundToInt()
            drawImage(
                picture,
                dstOffset = IntOffset((box.center.x + left - side / 2f).roundToInt(), (box.center.y + top - side / 2f).roundToInt()),
                dstSize = IntSize(side, side),
                filterQuality = if (times > 0) FilterQuality.None else FilterQuality.Medium,
            )
        }
    }

    companion object {
        val None = PixelEmoji(emptyMap())
    }
}

/** Pictures for the emoji in [text], as soon as they are made. */
@Composable
internal fun pixelEmoji(text: String): PixelEmoji {
    val wanted = LocalPixelEmoji.current
    val found = remember(text, wanted) { if (wanted) EmojiFinder.find(text).map { text.substring(it) }.toSet() else emptySet() }
    var made by remember { mutableIntStateOf(0) }
    LaunchedEffect(found) {
        val missing = found.filter { EmojiArt.ready(it, pixel = true) == null && EmojiArt.has(it) }
        missing.forEach { EmojiArt.of(it, pixel = true) }
        if (missing.isNotEmpty()) made++
    }
    return remember(found, made) {
        val pictures = found.mapNotNull { emoji -> EmojiArt.ready(emoji, pixel = true)?.let { emoji to it } }.toMap()
        if (pictures.isEmpty()) PixelEmoji.None else PixelEmoji(pictures)
    }
}

/** What a field told of, until it comes back as its value; any other value was set from outside. */
private class Echo(first: String) {
    private val told = ArrayDeque(listOf(first))

    fun tell(text: String) { told += text }

    fun isEcho(value: String): Boolean {
        val at = told.indexOf(value)
        if (at < 0) { told.clear(); told += value } else repeat(at) { told.removeFirst() }
        return at >= 0
    }

    val last get() = told.last()
}

/** A line, or up to [maxLines], to type in: in VT323, with Arabic and emoji in pixels. [hint] shows while it is empty. It takes the keys as soon as it is there, and again for another [focusOn], unless that is null. */
@Composable
fun PixelField(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    description: String,
    options: KeyboardOptions,
    onEnter: () -> Unit,
    modifier: Modifier = Modifier,
    focusOn: Any? = null,
    maxLines: Int = 1,
    maxLength: Int = Int.MAX_VALUE,
) {
    val state = remember { TextFieldState(value) }
    val echo = remember { Echo(value) }
    val change by rememberUpdatedState(onChange)
    LaunchedEffect(value) { if (!echo.isEcho(value) && value != state.text.toString()) state.setTextAndPlaceCursorAtEnd(value) }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect {
            if (it != echo.last) {
                echo.tell(it)
                change(it)
            }
        }
    }
    val emoji by rememberUpdatedState(pixelEmoji(state.text.toString()))
    // One for as long as the field lives: with another it would start over, and so would the keyboard.
    val looks = remember {
        OutputTransformation {
            val text = toString()
            (Arabic.inPixels(text, Retro.body()).spanStyles + emoji.spans(text)).forEach { addStyle(it.item, it.start, it.end) }
        }
    }
    val limit = remember(maxLength) {
        InputTransformation {
            val kept = EmojiFinder.cut(toString(), maxLength).length
            if (kept < length) replace(kept, length, "")
        }
    }
    val focus = remember { FocusRequester() }
    val scroll: ScrollState = rememberScrollState()
    var layout by remember { mutableStateOf<() -> TextLayoutResult?>({ null }) }
    val oneLine = maxLines == 1
    BasicTextField(
        state = state,
        inputTransformation = limit,
        textStyle = Retro.body(22.sp),
        cursorBrush = SolidColor(Retro.Gold),
        keyboardOptions = options,
        onKeyboardAction = { onEnter() },
        lineLimits = if (oneLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(maxHeightInLines = maxLines),
        onTextLayout = { layout = it },
        outputTransformation = looks,
        scrollState = scroll,
        decorator = { field ->
            Box {
                if (state.text.isEmpty()) Txt(hint, Retro.body(22.sp, Retro.Slate), Modifier.padding(start = 6.dp))
                Box(
                    Modifier.drawWithContent {
                        drawContent()
                        if (emoji.isEmpty) return@drawWithContent
                        val shown = layout() ?: return@drawWithContent
                        val by = -scroll.value.toFloat()
                        clipRect { with(emoji) { draw(shown, left = if (oneLine) by else 0f, top = if (oneLine) 0f else by) } }
                    },
                    propagateMinConstraints = true,
                ) { field() }
            }
        },
        modifier = modifier.fillMaxWidth().focusRequester(focus).semantics { contentDescription = description },
    )
    // Only after the field above: it starts to listen for its focus once it is there, and without that has no cursor.
    LaunchedEffect(focusOn) { if (focusOn != null) focus.requestFocus() }
}
