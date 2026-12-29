package com.pocketquest.launcher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.pocketquest.launcher.ui.theme.Retro
import kotlin.math.ceil
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Movement in this many jumps, like an old console's. */
fun inSteps(count: Int) = Easing { ceil(it * count) / count }

/** How a window opens; it closes the same way back. */
enum class Roll(internal val steps: Int, internal val openMillis: Int, internal val closeMillis: Int) {
    /** From its middle line outwards. */
    MIDDLE(steps = 4, openMillis = 110, closeMillis = 80),

    /** From the top down, like a curtain. */
    CURTAIN(steps = 7, openMillis = 180, closeMillis = 120),

    /** Whole, from below the screen's edge. */
    RISE(steps = 5, openMillis = 150, closeMillis = 100),
}

/**
 * Shows [window] while there is something to show ([now]). It opens in hard steps and takes taps from
 * the start. For the moment it takes to close, it shows what it showed last, takes no taps and says
 * nothing to TalkBack; then that is forgotten. One that opens from its [Roll.MIDDLE] can do so from another height, from 0 to 1.
 */
@Composable
fun <T : Any> StepWindow(now: T?, roll: (T) -> Roll, modifier: Modifier = Modifier, from: () -> Float = { 0.5f }, window: @Composable (T) -> Unit) {
    val still = calm()
    val open = remember { Animatable(0f) }
    var last by remember { mutableStateOf<T?>(null) }
    SideEffect { if (now != null) last = now }
    LaunchedEffect(now != null, still) {
        val way = last?.let(roll) ?: Roll.MIDDLE
        val to = if (now != null) 1f else 0f
        if (still) open.snapTo(to) else open.animateTo(to, tween(if (now != null) way.openMillis else way.closeMillis, easing = LinearEasing))
        if (now == null) last = null
    }
    val shown = now ?: last?.takeIf { !still } ?: return
    Box(modifier.unrolled(roll(shown), from) { if (still) 1f else open.value }) {
        Box(if (now == null) Modifier.clearAndSetSemantics { } else Modifier) { window(shown) }
        if (now == null) Box(Modifier.matchParentSize().blockTouches())
    }
}

/** Opens in hard steps when it first appears, for windows that take another's place. */
@Composable
fun Modifier.opening(roll: Roll): Modifier {
    val still = calm()
    val open = remember { Animatable(0f) }
    LaunchedEffect(still) { if (still) open.snapTo(1f) else open.animateTo(1f, tween(roll.openMillis, easing = LinearEasing)) }
    return unrolled(roll) { if (still) 1f else open.value }
}

private fun Modifier.unrolled(roll: Roll, middle: () -> Float = { 0.5f }, part: () -> Float): Modifier = drawWithContent {
    val open = inSteps(roll.steps).transform(part())
    if (open >= 1f) {
        drawContent()
        return@drawWithContent
    }
    if (open <= 0f) return@drawWithContent
    if (roll == Roll.RISE) {
        translate(top = (size.height + 48.dp.toPx()) * (1 - open)) { this@drawWithContent.drawContent() }
        return@drawWithContent
    }
    val start = if (roll == Roll.CURTAIN) 0f else middle()
    val from = size.height * start * (1 - open)
    val to = from + size.height * open
    // Room for the window's own shadow beside it.
    val beside = 8.dp.toPx()
    clipRect(-beside, from, size.width + beside, to) { this@drawWithContent.drawContent() }
    // An edge that stays where it is has its own frame already.
    if (start > 0f) rod(from)
    if (start < 1f) rod(to)
}

/** The edge of a window that is not all there yet: a bar in the colors of its frame. */
private fun DrawScope.rod(y: Float) {
    val px = 2.dp.toPx()
    drawRect(Retro.Ink, Offset(0f, y - 3 * px), Size(size.width, 4 * px))
    drawRect(Retro.White, Offset(px, y - 2 * px), Size(size.width - 2 * px, 2 * px))
}

/** While a finger is on something it lights up and what is on it sinks by a pixel, long enough to be seen. */
object PixelPress : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource)
    override fun equals(other: Any?) = other === this
    override fun hashCode() = 0x50E55
}

private class PressNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private var pressed = false

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collectLatest { touch ->
                when (touch) {
                    is PressInteraction.Press -> set(true)
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        // A quick tap would be over before anyone could see it.
                        delay(SEEN_MILLIS)
                        set(false)
                    }
                }
            }
        }
    }

    override fun onDetach() {
        pressed = false
    }

    private fun set(on: Boolean) {
        if (pressed == on) return
        pressed = on
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        if (!pressed) {
            drawContent()
            return
        }
        drawRoundRect(Retro.White.copy(alpha = 0.14f), cornerRadius = CornerRadius(4.dp.toPx()))
        translate(top = 2.dp.toPx()) { this@draw.drawContent() }
    }

    private companion object {
        const val SEEN_MILLIS = 70L
    }
}
