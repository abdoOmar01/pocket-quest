package com.pocketquest.launcher.keyboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as PictureCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangedIgnoreConsumed
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketquest.launcher.model.WindowPalette
import com.pocketquest.launcher.pixel.EmojiArt
import com.pocketquest.launcher.pixel.Sprite
import com.pocketquest.launcher.pixel.Sprites
import com.pocketquest.launcher.ui.components.BLOCK
import com.pocketquest.launcher.ui.components.START_MILLIS
import com.pocketquest.launcher.ui.components.SkyView
import com.pocketquest.launcher.ui.components.SpriteImage
import com.pocketquest.launcher.ui.components.Txt
import com.pocketquest.launcher.ui.components.drawScenery
import com.pocketquest.launcher.ui.home.MAX_FONT_SCALE
import com.pocketquest.launcher.ui.theme.Arabic
import com.pocketquest.launcher.ui.theme.Retro
import kotlin.math.roundToInt

/** The bar on top, in the colors of a window's frame. */
private val FRAME = 6.dp

/** Wider boards would only make thumbs travel. */
private val WIDEST = 640.dp

/** On a board this high the scenery is as big as on the home screen: its hills and the sun just clear the keys. */
private val SCENE_HEIGHT = 265.dp

/** Choices of a held key are this wide and high. */
private val CELL = 44.dp

/** The PASTE key, in the strip or beside the keys. */
private val PASTE = 64.dp

/** This much of the strip is left to the keys under it, for fingers that land a little high. */
private val APART = 6.dp

/**
 * The whole keyboard: the scenery of [view], or the window color without one, a strip of it on top, and
 * the keys. Everything it does goes to [taps]. Emoji are drawn in pixels, or without [pixelEmoji] as the phone has them.
 */
@Composable
fun KeyboardBoard(
    state: KeyboardState,
    palette: WindowPalette,
    view: SkyView?,
    taps: KeyTaps,
    modifier: Modifier = Modifier,
    pixelEmoji: Boolean = true,
) {
    val screen = LocalConfiguration.current
    val low = screen.screenHeightDp < 480
    val row = if (low) (screen.screenHeightDp * 0.105f).dp.coerceIn(36.dp, 42.dp) else (screen.screenHeightDp * 0.062f).dp.coerceIn(42.dp, 54.dp)
    val strip = if (low) 12.dp else 42.dp
    val below = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 4.dp
    val density = LocalDensity.current
    val capped = remember(density) { Density(density.density, density.fontScale.coerceAtMost(MAX_FONT_SCALE)) }
    // Arabic puts its keys in the same order as on the glass, whatever the phone's own direction is.
    CompositionLocalProvider(LocalDensity provides capped, LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(modifier.fillMaxWidth().height(FRAME + strip + row * 4 + below).backdrop(palette, view)) {
            val wide = minOf(maxWidth, WIDEST)
            val scope = rememberCoroutineScope()
            val touch = remember(taps, capped) { with(capped) { BoardTouch(scope, taps, slack = 10.dp.toPx(), cell = CELL.toPx()) } }
            val boardWidth = with(capped) { maxWidth.toPx() }
            val grid = remember(state.rows, state.page, state.pastes, maxWidth, row, strip, capped) {
                with(capped) {
                    val margin = 3.dp.toPx()
                    val width = wide.toPx() - 2 * margin
                    val left = (boardWidth - wide.toPx()) / 2 + margin
                    val top = (FRAME + strip).toPx()
                    val extras = extras(state, left, left + width, top, row.toPx(), inStrip = !low, boardWidth)
                    KeyGrid(state.rows, width, left, top, row.toPx(), extras)
                }
            }
            val shownGrid by rememberUpdatedState(grid)
            val shownWidth by rememberUpdatedState(boardWidth)
            Box(
                Modifier.matchParentSize().pointerInput(touch) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            for (change in event.changes) {
                                val id = change.id.value
                                when {
                                    change.changedToDownIgnoreConsumed() -> touch.down(id, change.position, shownGrid)
                                    // Taken away by Android rather than lifted.
                                    change.changedToUpIgnoreConsumed() -> if (change.isConsumed) touch.cancel() else touch.up(id)
                                    change.positionChangedIgnoreConsumed() -> touch.move(id, change.position, shownGrid, shownWidth)
                                }
                                change.consume()
                            }
                        }
                    }
                },
            ) {
                for (spot in grid.spots) KeyFace(spot, state, taps, pixelEmoji)
            }
            Overlay(touch, state, boardWidth, pixelEmoji)
        }
    }
}

/**
 * What is not in the four rows. In the strip above them are the tabs of the emoji and PASTE. A phone on its side has no
 * room there: PASTE is beside the keys then, if they leave enough, and the arrows do for the tabs.
 */
private fun Density.extras(state: KeyboardState, left: Float, right: Float, top: Float, row: Float, inStrip: Boolean, boardWidth: Float): List<Spot> {
    val paste = PASTE.toPx()
    if (!inStrip) {
        val from = right + APART.toPx()
        val fits = state.pastes && from + paste <= boardWidth
        return if (fits) listOf(Spot(KeyLayouts.paste, Rect(from, top, from + paste, top + row))) else emptyList()
    }
    val upper = FRAME.toPx()
    val lower = top - APART.toPx()
    val tabs = if (state.page == Page.EMOJI) {
        val room = right - left - if (state.pastes) paste else 0f
        val width = minOf(room / KeyLayouts.tabs.size, CELL.toPx())
        KeyLayouts.tabs.mapIndexed { i, key -> Spot(key, Rect(left + i * width, upper, left + (i + 1) * width, lower)) }
    } else {
        emptyList()
    }
    return if (state.pastes) tabs + Spot(KeyLayouts.paste, Rect(right - paste, upper, right, lower)) else tabs
}

/** The scenery or the window color, under a frame. The scenery is painted once and kept as a picture. */
private fun Modifier.backdrop(palette: WindowPalette, view: SkyView?): Modifier = drawWithCache {
    val picture = view?.let { paint(it) }
    onDrawBehind {
        if (picture != null) {
            drawImage(picture)
        } else {
            drawRect(Brush.verticalGradient(listOf(Retro.top(palette), Retro.bottom(palette))))
        }
        val px = FRAME.toPx() / 3
        drawRect(Retro.Ink, size = Size(size.width, 3 * px))
        drawRect(Retro.White, Offset(0f, px), Size(size.width, px))
    }
}

private fun CacheDrawScope.paint(view: SkyView): ImageBitmap {
    // Blocks of whole screen pixels leave no seams.
    val block = (BLOCK * density * size.height / SCENE_HEIGHT.toPx()).roundToInt().coerceAtLeast(1)
    val picture = ImageBitmap(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
    CanvasDrawScope().draw(this, LayoutDirection.Ltr, PictureCanvas(picture), size) {
        drawScenery(view, START_MILLIS, twinkling = false, zoom = block / (BLOCK * density), open = true)
    }
    return picture
}

/** One key. Fingers go to the board; only TalkBack taps the key itself. */
@Composable
private fun KeyFace(spot: Spot, state: KeyboardState, taps: KeyTaps, pixelEmoji: Boolean) {
    val key = spot.key
    val density = LocalDensity.current
    val width = with(density) { spot.rect.width.toDp() }
    val height = with(density) { spot.rect.height.toDp() }
    val raised = state.raised
    val label = key.choice?.let { if (raised) it.raised().label else it.label } ?: key.label
    val gold = key.press == Press.Enter
    val plain = key.press is Press.Type || key.press == Press.Space
    val tab = key.emoji && key.press is Press.Sheet
    val open = tab && Emoji.sheets[key.press.index].group == Emoji.sheets[state.sheet].group
    val on = open || key.press == Press.Shift && state.shift != Shift.OFF
    Box(
        Modifier
            .offset { IntOffset(spot.rect.left.roundToInt(), spot.rect.top.roundToInt()) }
            .size(width, height)
            .clearAndSetSemantics {
                role = Role.Button
                contentDescription = when {
                    key.press == Press.Enter -> state.field.enter.spoken
                    key.choice != null && raised && label != key.label -> "Capital $label"
                    else -> key.spoken
                }
                if (key.press == Press.Shift) {
                    stateDescription = when (state.shift) {
                        Shift.OFF -> "Off"
                        Shift.ONCE -> "On"
                        Shift.LOCK -> "Caps lock"
                    }
                }
                if (tab) selected = open
                onClick {
                    taps.touched(key)
                    taps.press(key.press)
                }
                customActions = when {
                    key.press == Press.Language -> listOf(CustomAccessibilityAction("Choose a keyboard") { taps.pickKeyboard(); true })
                    else -> key.holds.map { hold ->
                        val typed = if (raised) hold.raised() else hold
                        CustomAccessibilityAction(KeyLayouts.nameOf(typed.text)) { taps.press(Press.Type(hold.text)) }
                    }
                }
            }
            .padding(horizontal = 2.dp, vertical = 3.dp)
            .drawWithContent {
                keyCap(pressed = spot.pressed, gold = gold, plain = plain, on = on)
                translate(top = if (spot.pressed) 2.dp.toPx() else 0f) { this@drawWithContent.drawContent() }
            },
        contentAlignment = Alignment.Center,
    ) {
        when (key.press) {
            Press.Shift -> Sign(if (state.shift == Shift.LOCK) Sprites.shiftLock else if (on) Sprites.shiftOn else Sprites.shift)
            Press.Delete -> Sign(Sprites.delete)
            Press.Language -> Sign(Sprites.globe)
            Press.Enter -> state.field.enter.label.let { word ->
                if (word == null) Sign(Sprites.enter) else Label(word, 9.sp, Retro.Ink, width)
            }
            Press.Space -> if (key.width > 1f) Txt(state.language.label, Retro.body(18.sp, Retro.Mist), maxLines = 1, align = TextAlign.Center) else Sign(Sprites.space)
            is Press.Turn -> if (key.press.page == Page.EMOJI) Sign(Sprites.smiley) else Label(label, 10.sp, Retro.Mist, width)
            is Press.Sheet -> if (tab) EmojiPicture(label, pixelEmoji, minOf(width, height) - 8.dp) else Label(label, 12.sp, Retro.White, width)
            Press.Paste -> Label(label, 9.sp, Retro.Mist, width)
            is Press.Type -> if (key.emoji) {
                EmojiPicture(label, pixelEmoji, minOf(width, height) - 8.dp)
            } else {
                val digit = key.holds.firstOrNull()?.label?.takeIf { it[0].isDigit() && !key.label[0].isDigit() }
                if (digit != null) Txt(digit, Retro.label(6.sp, Retro.Steel), Modifier.align(AbsoluteAlignment.TopRight).padding(top = 4.dp, end = 4.dp))
                Label(label, 14.sp, Retro.White, width, if (digit != null) Modifier.padding(top = 5.dp) else Modifier, height)
            }
        }
    }
}

@Composable
private fun Sign(sprite: Sprite) = SpriteImage(sprite, Modifier.size((sprite.width * 1.5f).dp, (sprite.height * 1.5f).dp))

/** An emoji, [room] wide and high or a little less: its pixels are whole pixels of the screen. */
@Composable
private fun EmojiPicture(text: String, pixel: Boolean, room: Dp) {
    val picture by produceState(EmojiArt.ready(text, pixel), text, pixel) { value = EmojiArt.of(text, pixel) }
    Canvas(Modifier.size(room)) {
        val image = picture ?: return@Canvas
        val side = if (pixel) (size.width / image.width).toInt().coerceAtLeast(1) * image.width else (size.width * 0.85f).toInt()
        val corner = IntOffset(((size.width - side) / 2).roundToInt(), ((size.height - side) / 2).roundToInt())
        drawImage(image, dstOffset = corner, dstSize = IntSize(side, side), filterQuality = if (pixel) FilterQuality.None else FilterQuality.Medium)
    }
}

/** A key's text, as big as [size] but never bigger than its key. */
@Composable
private fun Label(text: String, size: TextUnit, color: Color, width: Dp, modifier: Modifier = Modifier, height: Dp = width) {
    val room = with(LocalDensity.current) {
        if (Arabic.isIn(text) && text.length < 3) {
            // The widest letters are 17 pixels, and dots and tails take 19 rows; 8 pixels are the size of the font.
            minOf((width - 7.dp) * 8 / 17, (height - 16.dp) * 8 / 19).toSp()
        } else {
            ((width - 14.dp) / text.length.coerceAtLeast(1)).toSp()
        }
    }
    Txt(text, Retro.label(if (room.value < size.value) room else size, color), modifier, maxLines = 1, align = TextAlign.Center)
}

/** The key itself: ink in a frame, on a darker edge that it sinks into while it is [pressed]. */
private fun DrawScope.keyCap(pressed: Boolean, gold: Boolean, plain: Boolean, on: Boolean) {
    val px = 2.dp.toPx()
    val round = CornerRadius(4.dp.toPx())
    val inner = CornerRadius(2.dp.toPx())
    val sunk = if (pressed) px else 0f
    val cap = Size(size.width, size.height - px)
    drawRoundRect(Retro.Ink, cornerRadius = round)
    drawRoundRect(if (pressed || on || gold) Retro.Gold else if (plain) Retro.Steel else Retro.Slate, Offset(0f, sunk), cap, round)
    val fill = when {
        gold -> if (pressed) Retro.White else Retro.Gold
        pressed -> Retro.Slate
        plain -> Retro.Ink
        else -> lerp(Retro.Ink, Retro.Slate, 0.45f)
    }
    drawRoundRect(fill, Offset(px, sunk + px), Size(cap.width - 2 * px, cap.height - 2 * px), inner)
}

/** What is above the keys while a finger is down: the key's letter, or its other choices. */
@Composable
private fun Overlay(touch: BoardTouch, state: KeyboardState, boardWidth: Float, pixelEmoji: Boolean) {
    val raised = state.raised
    val density = LocalDensity.current
    touch.bubble?.takeIf { !state.field.secret }?.let { spot ->
        val choice = spot.key.choice ?: return@let
        with(density) {
            val width = maxOf(spot.rect.width * 1.3f, 44.dp.toPx())
            val height = 46.dp.toPx()
            val left = (spot.rect.center.x - width / 2).coerceIn(0f, boardWidth - width)
            Box(
                Modifier
                    .absoluteOffset { IntOffset(left.roundToInt(), (spot.rect.top - height + 3.dp.toPx()).coerceAtLeast(0f).roundToInt()) }
                    .size(width.toDp(), height.toDp())
                    .clearAndSetSemantics { }
                    .drawBehind { panel() },
                contentAlignment = Alignment.Center,
            ) {
                if (spot.key.emoji) EmojiPicture(choice.text, pixelEmoji, 34.dp) else Label((if (raised) choice.raised() else choice).label, 20.sp, Retro.Gold, width.toDp())
            }
        }
    }
    touch.hold?.let { hold ->
        with(density) {
            val cell = CELL.toPx()
            val edge = 4.dp.toPx()
            val lines = (hold.choices.size - 1) / hold.columns + 1
            val width = hold.columns * cell + 2 * edge
            val height = lines * cell + 2 * edge
            val left = if (hold.runsLeft(boardWidth)) hold.spot.rect.center.x + cell / 2 + edge - width else hold.spot.rect.center.x - cell / 2 - edge
            val x = left.coerceIn(0f, (boardWidth - width).coerceAtLeast(0f))
            val y = (hold.spot.rect.top - height).coerceAtLeast(0f)
            Column(
                Modifier.absoluteOffset { IntOffset(x.roundToInt(), y.roundToInt()) }.clearAndSetSemantics { }.drawBehind { panel() }.padding(4.dp),
            ) {
                for (line in lines - 1 downTo 0) Row {
                    for (place in 0 until hold.columns) {
                        val index = line * hold.columns + if (hold.runsLeft(boardWidth)) hold.columns - 1 - place else place
                        val choice = hold.choices.getOrNull(index)
                        val picked = index == hold.picked
                        Box(
                            Modifier.size(CELL).padding(2.dp).then(
                                if (picked) Modifier.background(Retro.Gold, RoundedCornerShape(3.dp)).border(2.dp, Retro.White, RoundedCornerShape(3.dp)) else Modifier,
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (choice != null && hold.spot.key.emoji) EmojiPicture(choice.text, pixelEmoji, CELL - 8.dp)
                            else if (choice != null) Label((if (raised) choice.raised() else choice).label, if (choice.label != choice.text) 20.sp else 15.sp, if (picked) Retro.Ink else Retro.White, CELL)
                        }
                    }
                }
            }
        }
    }
}

/** A small window over the keys. */
private fun DrawScope.panel() {
    val px = 2.dp.toPx()
    drawRoundRect(Retro.Ink, cornerRadius = CornerRadius(3 * px))
    drawRoundRect(Retro.White, Offset(px / 2, px / 2), Size(size.width - px, size.height - px), CornerRadius(2.5f * px))
    drawRoundRect(Retro.Ink, Offset(1.5f * px, 1.5f * px), Size(size.width - 3 * px, size.height - 3 * px), CornerRadius(2 * px))
}
