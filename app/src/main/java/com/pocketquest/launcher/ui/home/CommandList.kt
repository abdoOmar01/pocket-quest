package com.pocketquest.launcher.ui.home

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.sp
import com.pocketquest.launcher.model.Menu
import com.pocketquest.launcher.model.UiEvent
import com.pocketquest.launcher.model.UiState
import com.pocketquest.launcher.model.WindowPalette
import com.pocketquest.launcher.ui.components.PixelHand
import com.pocketquest.launcher.ui.components.Roll
import com.pocketquest.launcher.ui.components.StepWindow
import com.pocketquest.launcher.ui.components.Txt
import com.pocketquest.launcher.ui.components.dim
import com.pocketquest.launcher.ui.components.retroClick
import com.pocketquest.launcher.ui.components.retroWindow
import com.pocketquest.launcher.ui.components.screenEdges
import com.pocketquest.launcher.ui.theme.Retro
import kotlin.math.roundToInt

/** What each command is called, and what it does. */
private val Commands: List<Pair<String, UiEvent>> =
    Menu.entries.filter { it.command }.map { it.name to UiEvent.OpenMenu(it) } + ("PORTAL" to UiEvent.OpenPortal)

/** Between two commands. */
private val RowGap = 2.dp

/** The commands under each other. The hand points at the one named [current]. */
@Composable
internal fun CommandWindow(
    current: String?,
    palette: WindowPalette,
    rowHeight: Dp?,
    onEvent: (UiEvent) -> Unit,
    modifier: Modifier = Modifier,
    finger: HoldingFinger? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .retroWindow(palette)
            .padding(horizontal = 2.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        // With no fixed height the rows share the window's height (landscape).
        val row = Modifier.fillMaxWidth().then(if (rowHeight != null) Modifier.height(rowHeight) else Modifier.weight(1f).heightIn(min = 24.dp))
        Commands.forEach { (name, event) ->
            val seen = if (finger == null) row else row.onGloballyPositioned { finger.rows[name] = it.boundsInRoot() }
            CommandRow(name, selected = current == name, seen) { onEvent(event) }
        }
    }
}

@Composable
private fun CommandRow(name: String, selected: Boolean, modifier: Modifier, onTap: () -> Unit) {
    Box(modifier.retroClick("Open ${name.lowercase()}", onClick = onTap), contentAlignment = Alignment.CenterStart) {
        if (selected) PixelHand()
        Txt(name, Retro.label(11.sp, if (selected) Retro.Gold else Retro.White), Modifier.padding(start = 28.dp), maxLines = 1, shrinkToFit = true)
    }
}

/** The finger that holds the sky to bring up the commands, and may then slide to one of them. */
@Stable
internal class HoldingFinger {
    /** Where a finger is on the screen right now. */
    internal var touch: Offset? = null

    /** It has brought up the commands, and has not been lifted since. */
    internal var holding = false

    /** Where it was when it did; null if no finger did, as with TalkBack. */
    var heldAt by mutableStateOf<Offset?>(null)
        private set

    /** The command it has slid to. */
    var pointed by mutableStateOf<String?>(null)
        internal set

    /** Where the commands are on the screen, by name. */
    internal val rows = mutableMapOf<String, Rect>()

    /** The height in the list, from 0 to 1, that is nearest to the finger. The list unrolls from there. */
    internal var from = 0.5f

    /** The commands come up for the finger that is down now, if there is one. */
    fun hold() {
        heldAt = touch
        holding = touch != null
        pointed = null
    }
}

/**
 * Knows where the finger is, before anything on the screen does. Once it has brought up the commands ([choosing]), its
 * moves are kept from the swipes: it slides to a command, and letting go there picks it. A finger that hasn't slid
 * leaves the list open for a tap, and so does one that is let go beside it.
 */
internal fun Modifier.heldBy(finger: HoldingFinger, choosing: Boolean, onEvent: (UiEvent) -> Unit): Modifier = composed {
    val open by rememberUpdatedState(choosing)
    val send by rememberUpdatedState(onEvent)
    pointerInput(finger) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            finger.touch = down.position
            finger.holding = false
            var slid = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (finger.holding) {
                        val from = finger.heldAt ?: down.position
                        if ((change.position - from).getDistance() > viewConfiguration.touchSlop) slid = true
                        val at = if (slid && open) finger.commandAt(change.position, RowGap.toPx()) else null
                        if (at != finger.pointed) {
                            finger.pointed = at
                            if (at != null && change.pressed) send(UiEvent.PointCommand)
                        }
                        if (!change.pressed && at != null) send(Commands.first { it.first == at }.second)
                        event.changes.forEach { it.consume() }
                    } else {
                        finger.touch = change.position
                    }
                    if (!change.pressed) break
                }
            } finally {
                finger.touch = null
                finger.holding = false
                finger.pointed = null
            }
        }
    }
}

/** The row under [at], counting the [gap] below it. */
private fun HoldingFinger.commandAt(at: Offset, gap: Float): String? =
    rows.entries.firstOrNull { (_, row) -> at.x >= row.left && at.x < row.right && at.y >= row.top && at.y < row.bottom + gap }?.key

/** The commands in a window of their own beside the [finger], which holding the sky opens while they have none on the home screen. */
@Composable
internal fun CommandList(state: UiState, finger: HoldingFinger, maxHeight: Dp, onEvent: (UiEvent) -> Unit) {
    if (state.choosingCommand) Box(Modifier.fillMaxSize().dim { onEvent(UiEvent.Back) })
    val edges = screenEdges().asPaddingValues()
    val direction = LocalLayoutDirection.current
    val top = edges.calculateTopPadding() + 8.dp
    val bottom = edges.calculateBottomPadding() + 8.dp
    // Low screens: smaller rows, so that all of them fit. The rest is the window's frame and the gaps.
    val row = ((maxHeight - top - bottom - 20.dp - RowGap * (Commands.size - 1)) / Commands.size).coerceIn(24.dp, 46.dp)
    Layout(
        content = {
            StepWindow(state.takeIf { it.choosingCommand }, { Roll.MIDDLE }, from = { finger.from }) {
                CommandWindow(finger.pointed, it.settings.palette, row, onEvent, Modifier.width(200.dp).semantics { paneTitle = "Commands" }, finger)
            }
        },
        Modifier.fillMaxSize(),
    ) { windows, constraints ->
        val room = IntRect(
            (edges.calculateLeftPadding(direction) + 10.dp).roundToPx(),
            top.roundToPx(),
            constraints.maxWidth - (edges.calculateRightPadding(direction) + 10.dp).roundToPx(),
            constraints.maxHeight - bottom.roundToPx(),
        )
        val list = windows.firstOrNull()?.measure(Constraints(maxWidth = room.width.coerceAtLeast(0), maxHeight = room.height.coerceAtLeast(0)))
        layout(constraints.maxWidth, constraints.maxHeight) {
            if (list == null) return@layout
            val size = IntSize(list.width, list.height)
            val touch = finger.heldAt?.round()
            val at = if (touch == null) Alignment.Center.align(size, room.size, layoutDirection) + room.topLeft else besideFinger(touch, size, room, FingerGap.roundToPx())
            finger.from = if (touch == null) 0.5f else ((touch.y - at.y) / size.height.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
            list.place(at)
        }
    }
}

/** Between the finger and the list: enough to see the nearest command, and not to slide to it by accident. */
private val FingerGap = 24.dp

/**
 * Where a [window] goes that a finger at [touch] has brought up, all of it inside [room] if that is big enough: centered above
 * the finger, where the hand doesn't cover it; else below it; else beside it, on the side with more room.
 */
internal fun besideFinger(touch: IntOffset, window: IntSize, room: IntRect, gap: Int): IntOffset {
    fun within(at: Int, size: Int, from: Int, to: Int) = at.coerceAtMost(to - size).coerceAtLeast(from)
    val x = within((touch.x - window.width / 2f).roundToInt(), window.width, room.left, room.right)
    val y = within((touch.y - window.height / 2f).roundToInt(), window.height, room.top, room.bottom)
    val above = touch.y - gap - window.height
    val below = touch.y + gap
    val left = touch.x - gap - window.width
    val right = touch.x + gap
    return when {
        above >= room.top -> IntOffset(x, within(above, window.height, room.top, room.bottom))
        below + window.height <= room.bottom -> IntOffset(x, within(below, window.height, room.top, room.bottom))
        touch.x < room.center.x -> IntOffset(within(right, window.width, room.left, room.right), y)
        else -> IntOffset(within(left, window.width, room.left, room.right), y)
    }
}
