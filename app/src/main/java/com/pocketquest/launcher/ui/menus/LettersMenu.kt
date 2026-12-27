package com.pocketquest.launcher.ui.menus

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketquest.launcher.model.Letter
import com.pocketquest.launcher.model.Reply
import com.pocketquest.launcher.model.UiEvent
import com.pocketquest.launcher.model.UiState
import com.pocketquest.launcher.model.letterAge
import com.pocketquest.launcher.pixel.Sprites
import com.pocketquest.launcher.ui.components.AppIcon
import com.pocketquest.launcher.ui.components.BardRow
import com.pocketquest.launcher.ui.components.PixelBar
import com.pocketquest.launcher.ui.components.RetroButton
import com.pocketquest.launcher.ui.components.ScrollArrows
import com.pocketquest.launcher.ui.components.SpriteImage
import com.pocketquest.launcher.ui.components.Txt
import com.pocketquest.launcher.ui.components.calm
import com.pocketquest.launcher.ui.components.inset
import com.pocketquest.launcher.ui.components.retroClick
import com.pocketquest.launcher.ui.theme.Arabic
import com.pocketquest.launcher.ui.theme.Retro
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A letter dragged this far across its own width is dismissed. */
private const val DISMISS_AT = 0.35f

/** So is one thrown this fast, in dp a second, once it has clearly left its place. */
private const val THROW_SPEED = 900
private val THROW_FROM = 24.dp

/** How long a letter takes to slide out, and how long each of DISMISS ALL waits for the one above it. */
internal const val SLIDE_MILLIS = 160
private const val NEXT_MILLIS = 45

/** The list of letters, and which of them DISMISS ALL is sending out. */
@Stable
internal class Mail(val list: LazyListState) {
    /** How long each letter in view waits before it goes; empty when nothing is being cleared. */
    var waits by mutableStateOf(emptyMap<String, Int>())
        private set

    /** Sends the letters in view out one after another, then says [gone]: also if the window closes before that. */
    suspend fun sendOut(keys: Set<String>, gone: () -> Unit) {
        val inView = list.layoutInfo.visibleItemsInfo.map { it.key }.filter { it in keys }
        waits = inView.withIndex().associate { (i, key) -> key as String to i * NEXT_MILLIS }
        try {
            delay((inView.size - 1).coerceAtLeast(0) * NEXT_MILLIS + SLIDE_MILLIS.toLong())
        } finally {
            gone()
            waits = emptyMap()
        }
    }
}

@Composable
internal fun rememberMail(): Mail {
    val list = rememberLazyListState()
    return remember(list) { Mail(list) }
}

/** A push upwards, as rolls up a curtain. */
internal fun Modifier.pushUp(onPush: () -> Unit): Modifier = composed {
    val push by rememberUpdatedState(onPush)
    pointerInput(Unit) {
        var total = 0f
        var done = false
        detectVerticalDragGestures(onDragStart = { total = 0f; done = false }) { change, dy ->
            change.consume()
            total += dy
            if (!done && total < -PUSH.toPx()) {
                done = true
                push()
            }
        }
    }
}

private val PUSH = 32.dp

/** The notifications, in place of Android's shade. [buttons] is off when they sit beside the title. */
@Composable
internal fun ColumnScope.LettersMenu(state: UiState, mail: Mail, onEvent: (UiEvent) -> Unit, buttons: Boolean) {
    val letters = state.shownLetters
    val reply = state.reply
    val answering = reply?.let { r -> letters?.firstOrNull { it.key == r.key } }
    if (reply != null && answering != null) {
        ReplyEditor(reply, answering, state, onEvent)
        return
    }
    if (buttons) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) { LetterButtons(state, mail, onEvent, Modifier.weight(1f)) }
    }
    state.hud.bard?.let { BardRow(it, onEvent, Modifier.inset().padding(8.dp)) }
    if (letters.isNullOrEmpty()) {
        Column(
            Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        ) {
            if (letters != null) SpriteImage(Sprites.mailbox, Modifier.size(78.dp, 66.dp))
            Txt(if (letters == null) "Fetching the mail..." else "The mailbox is empty.", Retro.body(22.sp, Retro.Mist), align = TextAlign.Center)
        }
        return
    }
    val now = System.currentTimeMillis()
    val (ongoing, unread) = letters.partition { it.ongoing }
    val still = calm()
    Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(Modifier.fillMaxSize(), mail.list, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // The letters below close the gap that one leaves; nothing fades in this world.
            fun LazyItemScope.moves() = if (still) Modifier else Modifier.animateItem(fadeInSpec = null, placementSpec = tween(CLOSE_MILLIS), fadeOutSpec = null)
            items(unread, key = { it.key }) { LetterRow(it, state, now, mail.waits[it.key], onEvent, moves()) }
            if (ongoing.isNotEmpty()) {
                item(key = "ongoing") { Txt("ONGOING", Retro.label(9.sp, Retro.Mist), moves().padding(top = 4.dp).semantics { heading() }) }
                items(ongoing, key = { it.key }) { LetterRow(it, state, now, null, onEvent, moves()) }
            }
        }
        ScrollArrows(mail.list)
    }
}

private const val CLOSE_MILLIS = 140

/** DISMISS ALL, and the way to Android's own shade with its Wi-Fi and Bluetooth switches. */
@Composable
internal fun LetterButtons(state: UiState, mail: Mail, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    if (state.reply != null) return
    val going = state.shownLetters.orEmpty().filter { !it.ongoing }.map { it.key }.toSet()
    val still = calm()
    val scope = rememberCoroutineScope()
    RetroButton("DISMISS ALL", modifier, enabled = going.isNotEmpty() && mail.waits.isEmpty(), size = 8.sp) {
        if (still) onEvent(UiEvent.DismissAllLetters(going)) else scope.launch { mail.sendOut(going) { onEvent(UiEvent.DismissAllLetters(going)) } }
    }
    RetroButton("ANDROID", modifier, size = 8.sp, description = "Open Android's notification shade") { onEvent(UiEvent.OpenShade) }
}

/**
 * One letter, which can be slid out sideways. It is dismissed once it is out, not before; DISMISS and
 * DISMISS ALL (after [wait] milliseconds) send it the same way.
 */
@Composable
private fun LetterRow(letter: Letter, state: UiState, now: Long, wait: Int?, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    val still = calm()
    val send by rememberUpdatedState(onEvent)
    val scope = rememberCoroutineScope()
    var width by remember { mutableIntStateOf(0) }
    var dragged by remember { mutableFloatStateOf(0f) }
    var leaving by remember { mutableStateOf(false) }
    // What moves the letter while no finger does.
    var glide by remember { mutableStateOf<Job?>(null) }
    val away by remember { derivedStateOf { dragged != 0f } }
    val loose by remember { derivedStateOf { leaving || abs(dragged) > width * DISMISS_AT } }

    suspend fun slideTo(x: Float, millis: Int) = animate(dragged, x, animationSpec = tween(millis, easing = LinearEasing)) { at, _ -> dragged = at }

    suspend fun slideOut(side: Float) {
        leaving = true
        // What is left of the way, at one speed.
        val left = 1 - abs(dragged) / width.coerceAtLeast(1)
        slideTo(side * width, (SLIDE_MILLIS * left).roundToInt().coerceAtLeast(1))
    }

    /** Slides it out, then dismisses it. A letter that is still here after that was refused, and comes back. */
    fun go(side: Float = 1f) {
        if (leaving) return
        if (still) {
            dragged = 0f
            send(UiEvent.DismissLetter(letter.key))
            return
        }
        glide?.cancel()
        glide = scope.launch {
            slideOut(side)
            send(UiEvent.DismissLetter(letter.key))
            delay(REFUSED_MILLIS)
            slideTo(0f, SLIDE_MILLIS)
            leaving = false
        }
    }
    LaunchedEffect(wait) {
        if (wait != null && !leaving) {
            glide?.cancel()
            delay(wait.toLong())
            slideOut(1f)
        } else if (wait == null && leaving && glide?.isActive != true) {
            delay(REFUSED_MILLIS)
            slideTo(0f, SLIDE_MILLIS)
            leaving = false
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .onSizeChanged { width = it.width }
            .clipToBounds()
            .then(
                if (letter.ongoing) Modifier else Modifier.pointerInput(letter.key, still) {
                    // This box stays where it is, so the finger's speed can be read off it.
                    val speed = VelocityTracker()
                    fun back() {
                        if (leaving) return
                        glide = scope.launch { if (still) dragged = 0f else slideTo(0f, BACK_MILLIS) }
                    }
                    detectHorizontalDragGestures(
                        onDragStart = {
                            if (!leaving) glide?.cancel()
                            speed.resetTracking()
                        },
                        onDragEnd = {
                            val throwing = speed.calculateVelocity().x
                            val thrown = abs(throwing) > THROW_SPEED.dp.toPx() && throwing * dragged > 0 && abs(dragged) > THROW_FROM.toPx()
                            if (loose || thrown) go(sign(dragged)) else back()
                        },
                        onDragCancel = ::back,
                    ) { change, dx ->
                        change.consume()
                        speed.addPointerInputChange(change)
                        if (!leaving) {
                            val before = loose
                            dragged += dx
                            if (loose && !before) send(UiEvent.LetterLoose)
                        }
                    }
                },
            )
            .then(if (letter.ongoing) Modifier else Modifier.semantics { dismiss { go(); true } }),
    ) {
        if (away) DismissSlot(fromLeft = dragged > 0, loose, Modifier.matchParentSize())
        LetterPaper(letter, state, now, onEvent, onDismiss = { go() }, Modifier.graphicsLayer { translationX = dragged })
    }
}

/** How long a letter that Android won't let go stays out of sight. */
private const val REFUSED_MILLIS = 500L
private const val BACK_MILLIS = 110

/** What a letter leaves behind as it slides: the word lights up once letting go dismisses it. */
@Composable
private fun DismissSlot(fromLeft: Boolean, loose: Boolean, modifier: Modifier) {
    val color = if (loose) Retro.Gold else Retro.Slate
    Box(
        modifier
            .background(Retro.Ink.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
            .border(2.dp, color, RoundedCornerShape(4.dp))
            .padding(horizontal = 12.dp)
            .clearAndSetSemantics { },
        contentAlignment = if (fromLeft) Alignment.CenterStart else Alignment.CenterEnd,
    ) { Txt("DISMISS", Retro.label(8.sp, if (loose) Retro.Gold else Retro.Mist), maxLines = 1) }
}

@Composable
private fun LetterPaper(letter: Letter, state: UiState, now: Long, onEvent: (UiEvent) -> Unit, onDismiss: () -> Unit, modifier: Modifier) {
    val unfolded = state.letterCursor == letter.key
    Column(
        modifier
            .fillMaxWidth()
            .inset()
            .border(2.dp, if (unfolded) Retro.Gold else Retro.Slate, RoundedCornerShape(4.dp))
            .padding(2.dp),
    ) {
        val opens = letter.canOpen && (unfolded || state.settings.singleTapLaunch)
        Column(
            Modifier
                .fillMaxWidth()
                .retroClick(
                    if (opens) "Open" else if (unfolded) "Fold" else "Unfold",
                    onLongClick = { onEvent(UiEvent.HoldLetter(letter.key)) },
                ) { onEvent(UiEvent.TapLetter(letter.key)) }
                .padding(8.dp),
        ) { LetterText(letter, state, now, unfolded) }
        if (unfolded) LetterActions(letter, onEvent, onDismiss)
    }
}

@Composable
private fun LetterText(letter: Letter, state: UiState, now: Long, unfolded: Boolean) {
    val app = state.appOf(letter)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (app != null) AppIcon(app, state.settings.pixelIcons, 32.dp) else SpriteImage(Sprites.letter, Modifier.size(32.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Txt((app?.label ?: letter.appName).uppercase(), Retro.label(8.sp, Retro.Gold), Modifier.weight(1f), maxLines = 1)
                Txt(letterAge(letter.postedMillis, now), Retro.label(8.sp, Retro.Mist), maxLines = 1)
            }
            Txt(letter.heading, Retro.body(21.sp), maxLines = if (unfolded) Int.MAX_VALUE else 1)
            val text = if (unfolded) letter.text else letter.preview
            if (text.isNotEmpty()) Txt(text, Retro.body(19.sp, Retro.Mist), maxLines = if (unfolded) Int.MAX_VALUE else 2)
            letter.progress?.let { PixelBar(it, Retro.Green, Modifier.fillMaxWidth().padding(top = 2.dp), height = 9.dp) }
        }
    }
}

/** OPEN, REPLY, the notification's own buttons and DISMISS, on as many lines as they need. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LetterActions(letter: Letter, onEvent: (UiEvent) -> Unit, onDismiss: () -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (letter.canOpen) RetroButton("OPEN", size = 8.sp) { onEvent(UiEvent.OpenLetter(letter.key)) }
        if (letter.canReply) RetroButton("REPLY", size = 8.sp) { onEvent(UiEvent.StartReply(letter.key)) }
        letter.actions.forEach { action ->
            RetroButton(action.title.uppercase(), size = 8.sp, description = action.title) { onEvent(UiEvent.PressLetterAction(letter.key, action)) }
        }
        if (!letter.ongoing) RetroButton("DISMISS", size = 8.sp, onClick = onDismiss)
    }
}

/** The answer on top, where the keyboard can't cover it, and the letter it answers below. */
@Composable
private fun ColumnScope.ReplyEditor(reply: Reply, letter: Letter, state: UiState, onEvent: (UiEvent) -> Unit) {
    val field = remember { FocusRequester() }
    LaunchedEffect(reply.key) { field.requestFocus() }
    // Kept here as well: a keyboard that corrects words needs each change back at once.
    var draft by remember(reply.key) { mutableStateOf(reply.draft) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .weight(1f)
                .heightIn(min = 44.dp)
                .background(Retro.Ink, RoundedCornerShape(4.dp))
                .border(2.dp, Retro.Gold, RoundedCornerShape(4.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (draft.isEmpty()) Txt("write a reply", Retro.body(22.sp, Retro.Slate), Modifier.padding(start = 6.dp))
            BasicTextField(
                value = draft,
                onValueChange = {
                    draft = it
                    onEvent(UiEvent.EditReply(it))
                },
                maxLines = 3,
                textStyle = Retro.body(22.sp),
                visualTransformation = Arabic.whileTyping,
                cursorBrush = SolidColor(Retro.Gold),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onEvent(UiEvent.SendReply) }),
                modifier = Modifier.fillMaxWidth().focusRequester(field).semantics { contentDescription = "Reply" },
            )
        }
        RetroButton("SEND", filled = true, enabled = draft.isNotBlank(), size = 9.sp) { onEvent(UiEvent.SendReply) }
    }
    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).inset().padding(10.dp)) {
        LetterText(letter, state, System.currentTimeMillis(), unfolded = true)
    }
}
