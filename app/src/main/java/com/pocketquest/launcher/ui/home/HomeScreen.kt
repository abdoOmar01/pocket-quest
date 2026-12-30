package com.pocketquest.launcher.ui.home

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pocketquest.launcher.model.AppEntry
import com.pocketquest.launcher.model.Bard
import com.pocketquest.launcher.model.Hijri
import com.pocketquest.launcher.model.HomePart
import com.pocketquest.launcher.model.Menu
import com.pocketquest.launcher.model.QuestState
import com.pocketquest.launcher.model.Settings
import com.pocketquest.launcher.model.Sky
import com.pocketquest.launcher.model.StepsState
import com.pocketquest.launcher.model.UiEvent
import com.pocketquest.launcher.model.UiState
import com.pocketquest.launcher.model.WindowPalette
import com.pocketquest.launcher.pixel.Sprite
import com.pocketquest.launcher.pixel.Sprites
import com.pocketquest.launcher.ui.components.AppIcon
import com.pocketquest.launcher.ui.components.BardRow
import com.pocketquest.launcher.ui.components.ConsentWindow
import com.pocketquest.launcher.ui.components.CrtOverlay
import com.pocketquest.launcher.ui.components.LaunchOverlay
import com.pocketquest.launcher.ui.components.LocalPixelEmoji
import com.pocketquest.launcher.ui.components.LocalReduceMotion
import com.pocketquest.launcher.ui.components.LocalStillFrame
import com.pocketquest.launcher.ui.components.PixelBar
import com.pocketquest.launcher.ui.components.PixelHand
import com.pocketquest.launcher.ui.components.Roll
import com.pocketquest.launcher.ui.components.SkyBackground
import com.pocketquest.launcher.ui.components.SpriteImage
import com.pocketquest.launcher.ui.components.StepWindow
import com.pocketquest.launcher.ui.components.Txt
import com.pocketquest.launcher.ui.components.TypewriterText
import com.pocketquest.launcher.ui.components.blinkPhase
import com.pocketquest.launcher.ui.components.calm
import com.pocketquest.launcher.ui.components.clearOfEdges
import com.pocketquest.launcher.ui.components.dim
import com.pocketquest.launcher.ui.components.opening
import com.pocketquest.launcher.ui.components.retroClick
import com.pocketquest.launcher.ui.components.retroWindow
import com.pocketquest.launcher.ui.menus.ActionWindow
import com.pocketquest.launcher.ui.menus.MenuWindow
import com.pocketquest.launcher.ui.theme.Arabic
import com.pocketquest.launcher.ui.theme.Retro
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay

/** Sizes that shrink on short screens so everything still fits. */
private class Metrics(val compact: Boolean, twoDates: Boolean) {
    val dialogue: Dp = if (compact) 96.dp else 120.dp
    /** A second date in TIME takes its room from the commands above it. */
    val commandRow: Dp = if (compact) 28.dp else if (twoDates) 30.dp else 33.dp
}

/**
 * The phone's font size is followed up to this much larger than normal. The home screen is
 * one fixed screen of windows, like a game's, so beyond this its labels and dialogue would
 * no longer fit.
 */
const val MAX_FONT_SCALE = 1.3f

/** [away] keeps the screen ready but still, and silent for TalkBack, while PORTAL shows instead. */
@Composable
fun HomeScreen(state: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier, away: Boolean = false) {
    val density = LocalDensity.current
    val capped = remember(density) { Density(density.density, density.fontScale.coerceAtMost(MAX_FONT_SCALE)) }
    CompositionLocalProvider(LocalDensity provides capped, LocalReduceMotion provides (state.reduceMotion || away), LocalPixelEmoji provides state.settings.pixelIcons) {
        HomeContent(state, onEvent, if (away) modifier.clearAndSetSemantics { } else modifier)
    }
}

@Composable
private fun HomeContent(state: UiState, onEvent: (UiEvent) -> Unit, modifier: Modifier) {
    // Once the phone is turned, the place that was held is somewhere else.
    val finger = remember(LocalConfiguration.current.orientation) { HoldingFinger() }
    val holdSky = {
        finger.hold()
        onEvent(UiEvent.HoldSky)
    }
    BoxWithConstraints(modifier.fillMaxSize().heldBy(finger, state.choosingCommand, onEvent)) {
        // Phones on their side, and wide windows: three columns instead of a stack.
        val landscape = maxWidth > maxHeight
        // A song needs room of its own, which medium screens only have with the smaller sizes.
        val m = Metrics(compact = maxHeight < if (state.hud.bard != null) 860.dp else 780.dp, twoDates = state.settings.hijri)
        val swipe = with(LocalDensity.current) { 90.dp.toPx() }
        val menuOpen = state.menu != null
        // In portrait a menu is drawn over the home screen, which TalkBack must then skip.
        // In landscape it takes the place of the right-hand columns, so nothing is covered.
        val held = state.actionTarget != null
        val covered = !landscape && (menuOpen || held) || state.choosingCommand
        // The question comes before everything else, for TalkBack too.
        val asking = state.consent != null
        val commands = state.settings.shows(HomePart.COMMANDS)
        val guide = state.settings.shows(HomePart.GUIDE)
        val topHeight = (maxHeight * 0.44f).coerceIn(if (m.compact) 356.dp else 384.dp, 420.dp)
            // On a short screen the windows would leave no sky to hold a finger on.
            .minus(if (m.compact && !commands && !state.settings.shows(HomePart.LETTERS)) 56.dp else 0.dp)

        SkyBackground(state.settings.sky == Sky.NIGHT, state.weather, moving = !calm(), land = state.settings.land)
        Column(
            Modifier
                .fillMaxSize()
                // Before the swipe detector, so a swipe's drag never counts as a tap.
                .pointerInput(menuOpen, state.settings.doubleTapLock, commands, held, finger) {
                    if (menuOpen || !state.settings.doubleTapLock && commands && !held) return@pointerInput
                    detectTapGestures(
                        // On its side nothing is dimmed behind an app's window, but the sky closes it too.
                        onTap = if (held) ({ onEvent(UiEvent.Back) }) else null,
                        onDoubleTap = if (state.settings.doubleTapLock) ({ onEvent(UiEvent.DoubleTapHome) }) else null,
                        // The way to the commands while they have no window.
                        onLongPress = if (commands) null else ({ holdSky() }),
                    )
                }
                .pointerInput(menuOpen) {
                    if (menuOpen) return@pointerInput
                    var total = 0f
                    var done = false
                    // A swipe counts as soon as it is long enough, and only once.
                    detectVerticalDragGestures(onDragStart = { total = 0f; done = false }) { _, dy ->
                        total += dy
                        if (done || abs(total) <= swipe) return@detectVerticalDragGestures
                        done = true
                        onEvent(if (total < 0) UiEvent.OpenMenu(Menu.ITEMS) else UiEvent.SwipeDown)
                    }
                }
                .pointerInput(menuOpen) {
                    if (menuOpen) return@pointerInput
                    var total = 0f
                    var done = false
                    detectHorizontalDragGestures(onDragStart = { total = 0f; done = false }) { _, dx ->
                        total += dx
                        if (done || total >= -swipe) return@detectHorizontalDragGestures
                        done = true
                        onEvent(UiEvent.OpenPortal)
                    }
                }
                .then(if (covered || asking) Modifier.clearAndSetSemantics { } else Modifier)
                .clearOfEdges()
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            if (landscape) {
                LandscapeHome(state, onEvent, holdSky)
            } else {
                PortraitHome(state, onEvent, holdSky, m, topHeight)
            }
        }

        if (!landscape) {
            // Without a guide below them, windows reach all the way down.
            val below = if (guide) m.dialogue + 12.dp else 0.dp
            val over = Modifier.fillMaxSize().clearOfEdges().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 8.dp + below)
            Box((if (asking || held) Modifier.clearAndSetSemantics { } else Modifier).then(over)) {
                StepWindow(state.takeIf { menuOpen }, ::rollOf, Modifier.fillMaxSize()) { MenuWindow(it, onEvent, Modifier.fillMaxSize()) }
            }
            if (held) Box(Modifier.fillMaxSize().dim { onEvent(UiEvent.Back) })
            Box((if (asking) Modifier.clearAndSetSemantics { } else Modifier).then(over), contentAlignment = Alignment.BottomCenter) {
                StepWindow(state.takeIf { it.actionTarget != null }, { Roll.MIDDLE }, Modifier.fillMaxWidth()) { last ->
                    last.actionTarget?.let { ActionWindow(it, last, onEvent, Modifier.fillMaxWidth()) }
                }
            }
        }

        if (!guide) {
            // On its side the popup is as wide as the party, so that it leaves menus free.
            GuidePopup(state, textSize = if (landscape) 20 else if (m.compact) 21 else 24, onEvent, Modifier.fillMaxWidth(if (landscape) 0.425f else 1f).height(if (landscape) 100.dp else m.dialogue))
        }

        CommandList(state, finger, maxHeight, onEvent)

        state.consent?.let { ConsentWindow(it, state.settings.palette, onEvent) }

        if (state.settings.crt) CrtOverlay()
        state.launching?.let { LaunchOverlay(it, state.settings.pixelIcons) }
    }
}

/** LETTERS comes down like a curtain; the other menus open from their middle. */
private fun rollOf(state: UiState) = if (state.menu == Menu.LETTERS) Roll.CURTAIN else Roll.MIDDLE

@Composable
private fun ColumnScope.PortraitHome(state: UiState, onEvent: (UiEvent) -> Unit, holdSky: () -> Unit, m: Metrics, topHeight: Dp) {
    val palette = state.settings.palette
    val s = state.settings
    val commands = s.shows(HomePart.COMMANDS)
    val letters = s.shows(HomePart.LETTERS)
    Row(Modifier.fillMaxWidth().height(topHeight), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PartyWindow(state, onEvent, holdSky, Modifier.weight(1f).fillMaxHeight())
        if (commands || letters) {
            Column(Modifier.width(128.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Alone, it is as tall as the party beside it. TIME would only be empty, so it leaves its room to the scene.
                if (commands) CommandWindow(state.menu?.name, palette, m.commandRow.takeIf { letters }, onEvent, if (letters) Modifier else Modifier.weight(1f))
                if (letters) {
                    LettersWindow(state.hud.gold, palette) { onEvent(UiEvent.TapGold) }
                    TimeWindow(s, if (commands) Modifier.weight(1f) else Modifier) { onEvent(UiEvent.TapTime) }
                }
            }
        }
    }
    if (s.shows(HomePart.HUD)) {
        Spacer(Modifier.height(10.dp))
        HudWindow(state, onEvent)
    }
    if (s.shows(HomePart.QUEST)) {
        Spacer(Modifier.height(10.dp))
        QuestWindow(state.hud.quest, palette) { onEvent(UiEvent.TapQuest) }
    }
    BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        val song = state.hud.bard
        val room = maxHeight
        // An open menu may leave a strip of it showing, cut through the middle of its text.
        val hint = state.menu == null && s.shows(HomePart.SWIPE_HINT)
        if (song != null && room >= BardSmall) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BardWindow(song, palette, small = room < BardFull, onEvent)
                if (hint && room >= BardFull + 60.dp) SwipeHint { onEvent(UiEvent.OpenMenu(Menu.ITEMS)) }
            }
        } else if (hint) {
            SwipeHint { onEvent(UiEvent.OpenMenu(Menu.ITEMS)) }
        }
    }
    if (s.shows(HomePart.GUIDE)) {
        DialogueBox(
            message = state.message,
            continues = state.dialogueContinues,
            palette = palette,
            textSize = if (m.compact) 21 else 24,
            onContinue = { onEvent(UiEvent.AdvanceDialogue) },
            modifier = Modifier.height(m.dialogue),
            onHold = holdForCommands(state, holdSky),
        )
    }
}

/**
 * Party and dialogue on the left; commands and LETTERS in the middle; TIME, HUD and the next
 * quest on the right. Menus and the long-press window take the place of the two right
 * columns, so the party stays in view, as in an RPG's menu screen.
 */
@Composable
private fun LandscapeHome(state: UiState, onEvent: (UiEvent) -> Unit, holdSky: () -> Unit) {
    val palette = state.settings.palette
    val s = state.settings
    val commands = s.shows(HomePart.COMMANDS)
    val letters = s.shows(HomePart.LETTERS)
    val middle = commands || letters
    val last = letters || s.shows(HomePart.HUD) || s.shows(HomePart.QUEST) || state.hud.bard != null
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1.2f).fillMaxHeight()) {
            PartyWindow(state, onEvent, holdSky, Modifier.weight(1f).fillMaxWidth(), compact = true)
            if (s.shows(HomePart.GUIDE)) {
                DialogueBox(
                    message = state.message,
                    continues = state.dialogueContinues,
                    palette = palette,
                    textSize = 20,
                    onContinue = { onEvent(UiEvent.AdvanceDialogue) },
                    modifier = Modifier.height(100.dp),
                    onHold = holdForCommands(state, holdSky),
                )
            }
        }
        val right = Modifier.weight(1.6f).fillMaxHeight()
        val target = state.actionTarget
        when {
            state.menu != null -> Column(right) {
                MenuWindow(state, onEvent, Modifier.weight(1f).fillMaxWidth().opening(rollOf(state)), wide = true)
                if (target != null) {
                    Spacer(Modifier.height(8.dp))
                    ActionWindow(target, state, onEvent, Modifier.fillMaxWidth().opening(Roll.MIDDLE))
                }
            }
            target != null -> Column(right) {
                Spacer(Modifier.weight(1f))
                ActionWindow(target, state, onEvent, Modifier.fillMaxWidth().opening(Roll.MIDDLE))
            }
            // With nothing beside it, the party still leaves a strip of the scene, to hold a finger on.
            !middle && !last -> Spacer(Modifier.weight(0.4f))
            // A column that is gone leaves its width to the others.
            else -> Row(Modifier.weight((if (middle) 0.5f else 0f) + (if (last) 1.1f else 0f)).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (middle) Column(Modifier.weight(0.5f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (commands) CommandWindow(state.menu?.name, palette, rowHeight = null, onEvent = onEvent, modifier = Modifier.weight(1f))
                    if (letters) LettersWindow(state.hud.gold, palette) { onEvent(UiEvent.TapGold) }
                }
                if (last) Column(Modifier.weight(1.1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (letters) TimeWindow(state.settings, Modifier) { onEvent(UiEvent.TapTime) }
                    if (s.shows(HomePart.HUD)) HudWindow(state, onEvent)
                    if (s.shows(HomePart.QUEST)) QuestWindow(state.hud.quest, palette) { onEvent(UiEvent.TapQuest) }
                    state.hud.bard?.let { song ->
                        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                            // Phones too short for it still have the song in STATUS.
                            if (maxHeight >= BardSmall) BardWindow(song, palette, small = maxHeight < BardFull, onEvent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartyWindow(state: UiState, onEvent: (UiEvent) -> Unit, holdSky: () -> Unit, modifier: Modifier, compact: Boolean = false) {
    val size = state.settings.partySize
    // Four members get full rows. Six fit as short rows standing up; on its side, and with
    // eight, the party becomes two columns of small tiles.
    val tiles = size == 8 || (size == 6 && compact)
    // Holding the sky is nothing TalkBack can do, so there the party has it as an action.
    val toCommands = if (state.settings.shows(HomePart.COMMANDS)) {
        Modifier
    } else {
        Modifier.semantics { customActions = listOf(CustomAccessibilityAction("Open commands") { holdSky(); true }) }
    }
    val slots = (0 until size).map { slot ->
        val app = state.party.getOrNull(slot)
        PartySlot(
            slot = slot,
            app = app,
            selected = state.menu == null && state.partyCursor == slot,
            unread = app?.let { state.hud.goldFor(it) } ?: 0,
        )
    }
    Column(
        modifier
            .retroWindow(state.settings.palette)
            .padding(horizontal = 2.dp, vertical = 4.dp)
            .semantics { contentDescription = "Party" }
            .then(toCommands),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (tiles) {
            slots.chunked(2).forEach { pair ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    pair.forEach { p ->
                        PartyTile(
                            p, state.settings.pixelIcons, Modifier.weight(1f).fillMaxHeight().then(toCommands),
                            onTap = { onEvent(UiEvent.TapParty(p.slot)) },
                            onHold = p.app?.let { { onEvent(UiEvent.LongPress(it)) } },
                        )
                    }
                }
            }
        } else {
            slots.forEach { p ->
                PartyRow(
                    app = p.app,
                    selected = p.selected,
                    pixelIcons = state.settings.pixelIcons,
                    unread = p.unread,
                    compact = compact || size > 4,
                    modifier = Modifier.weight(1f).fillMaxWidth().then(toCommands),
                    onTap = { onEvent(UiEvent.TapParty(p.slot)) },
                    onHold = p.app?.let { { onEvent(UiEvent.LongPress(it)) } },
                )
            }
        }
    }
}

private class PartySlot(val slot: Int, val app: AppEntry?, val selected: Boolean, val unread: Int)

private fun partyDescription(app: AppEntry?, unread: Int): String {
    if (app == null) return "Empty party slot"
    val letters = when (unread) {
        0 -> ""
        1 -> ", 1 unread"
        else -> ", $unread unread"
    }
    return "${app.label}, level ${app.level}$letters"
}

/** A party member's portrait in a frame, with the unread badge on its corner. */
@Composable
private fun Portrait(app: AppEntry?, pixelIcons: Boolean, unread: Int, frame: Dp, icon: Dp = frame - 6.dp, selected: Boolean = false) {
    // The badge sits outside the portrait's frame, which would otherwise draw over it.
    Box {
        Box(
            Modifier
                .size(frame)
                .background(Retro.Ink, RoundedCornerShape(3.dp))
                .border(2.dp, if (selected) Retro.Gold else Retro.Steel, RoundedCornerShape(3.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (app != null) AppIcon(app, pixelIcons, icon)
        }
        if (unread > 0) UnreadBadge(unread, Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-8).dp))
    }
}

/**
 * A small party slot for six or eight members: portrait, name, level and bar side by side.
 * The selected tile is lit and framed in gold instead of getting the pointing hand.
 */
@Composable
private fun PartyTile(p: PartySlot, pixelIcons: Boolean, modifier: Modifier, onTap: () -> Unit, onHold: (() -> Unit)?) {
    val app = p.app
    BoxWithConstraints(
        modifier
            .background(if (p.selected) Retro.Highlight else Retro.Highlight.copy(alpha = 0f), RoundedCornerShape(4.dp))
            .retroClick(app?.let { "Select ${it.label}" } ?: "Empty slot", onLongClick = onHold, onClick = onTap)
            .semantics { contentDescription = partyDescription(app, p.unread) }
            .padding(start = 8.dp, end = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val fontScale = LocalDensity.current.fontScale
        val sideFrame = (maxHeight - 8.dp).coerceIn(28.dp, 44.dp)
        // Too narrow for name and level beside the portrait (small phones, large text):
        // stack them under it instead.
        if (maxWidth - sideFrame - 20.dp < 64.dp * fontScale) {
            val frame = (maxHeight - 48.dp * fontScale).coerceIn(28.dp, 44.dp)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Portrait(app, pixelIcons, p.unread, frame, selected = p.selected)
                if (app == null) {
                    Txt("EMPTY", Retro.label(8.sp, Retro.Mist), maxLines = 1)
                } else {
                    Txt(app.displayName, Retro.label(8.sp, if (p.selected) Retro.Gold else Retro.White), maxLines = 1, shrinkToFit = true)
                    Txt("LV ${app.level}", Retro.body(17.sp, Retro.Mist), maxLines = 1)
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Portrait(app, pixelIcons, p.unread, sideFrame, selected = p.selected)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (app == null) {
                        Txt("EMPTY", Retro.label(9.sp, Retro.Mist), maxLines = 1)
                    } else {
                        Txt(app.displayName, Retro.label(9.sp, if (p.selected) Retro.Gold else Retro.White), maxLines = 1, shrinkToFit = true)
                        Txt("LV ${app.level}", Retro.body(17.sp, Retro.Mist), maxLines = 1)
                        PixelBar(app.expPercent / 100f, Retro.Green, Modifier.fillMaxWidth(), height = 5.dp)
                    }
                }
            }
        }
    }
}

/** So much of the room beside a portrait goes to the level's bar: with nothing beside the party there is a lot of it. */
private const val BAR_SHARE = 0.65f

@Composable
private fun PartyRow(
    app: AppEntry?,
    selected: Boolean,
    pixelIcons: Boolean,
    unread: Int,
    compact: Boolean,
    modifier: Modifier,
    onTap: () -> Unit,
    onHold: (() -> Unit)?,
) {
    Box(
        modifier
            .background(if (selected) Retro.Highlight else Retro.Highlight.copy(alpha = 0f), RoundedCornerShape(4.dp))
            .retroClick(app?.let { "Select ${it.label}" } ?: "Empty slot", onLongClick = onHold, onClick = onTap)
            .semantics { contentDescription = partyDescription(app, unread) },
    ) {
        if (selected) PixelHand(Modifier.align(Alignment.CenterStart))
        Row(
            Modifier.fillMaxSize().padding(start = 26.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Portrait(app, pixelIcons, unread, if (compact) 40.dp else 52.dp, icon = if (compact) 34.dp else 44.dp)
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 5.dp)) {
                if (app == null) {
                    Txt("EMPTY", Retro.label(11.sp, Retro.Mist))
                    Txt("Equip from ITEMS", Retro.body(18.sp, Retro.Mist), maxLines = if (compact) 1 else 2)
                } else if (compact) {
                    // Short rows: the level and its bar share a line.
                    Txt(app.displayName, Retro.label(11.sp), maxLines = 1, shrinkToFit = true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Txt("LV ${app.level}", Retro.body(19.sp, Retro.Mist), maxLines = 1)
                        PixelBar(app.expPercent / 100f, Retro.Green, Modifier.widthIn(min = 64.dp).fillMaxWidth(BAR_SHARE), height = 7.dp)
                    }
                } else {
                    Txt(app.displayName, Retro.label(11.sp), maxLines = 1, shrinkToFit = true)
                    Txt("LV ${app.level}", Retro.body(20.sp, Retro.Mist))
                    PixelBar(app.expPercent / 100f, Retro.Green, Modifier.widthIn(min = 84.dp).fillMaxWidth(BAR_SHARE), height = 7.dp)
                }
            }
        }
    }
}

/** A gold tag on a party portrait: how many unread notifications that app has. */
@Composable
private fun UnreadBadge(count: Int, modifier: Modifier) {
    Box(
        modifier
            .heightIn(min = 18.dp)
            .widthIn(min = 18.dp)
            .background(Retro.Gold, RoundedCornerShape(3.dp))
            .border(2.dp, Retro.Ink, RoundedCornerShape(3.dp))
            .padding(horizontal = 3.dp)
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center,
    ) {
        Txt(if (count > 9) "9+" else count.toString(), Retro.label(7.sp, Retro.Ink), maxLines = 1)
    }
}

@Composable
private fun LettersWindow(gold: Int?, palette: WindowPalette, onTap: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .retroWindow(palette)
            .retroClick(if (gold == null) "Enable unread count" else "Unread notifications", onClick = onTap)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Txt("LETTERS", Retro.label(9.sp, Retro.Gold), maxLines = 1)
            SpriteImage(Sprites.envelope, Modifier.size(15.dp).alpha(if (gold == null) 0.4f else 1f))
        }
        if (gold == null) {
            Txt("OFF", Retro.label(12.sp))
            Txt("Tap to enable", Retro.body(18.sp, Retro.Mist), maxLines = 1)
        } else {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Txt(gold.toString(), Retro.label(16.sp), maxLines = 1)
                Txt("unread", Retro.body(19.sp, Retro.Mist), maxLines = 1)
            }
        }
    }
}

/** The Hijri date keeps its year down to this part of its size. */
private const val SMALLEST_WITH_YEAR = 0.8f

/** A line of text that takes [edge] less room above and below it, where its letters don't reach. */
private fun Modifier.lessHigh(edge: TextUnit) = layout { text, room ->
    val placeable = text.measure(room.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val less = edge.roundToPx()
    layout(placeable.width, (placeable.height - 2 * less).coerceAtLeast(0)) { placeable.place(0, -less) }
}

@Composable
internal fun TimeWindow(settings: Settings, modifier: Modifier, at: Date? = null, onTap: () -> Unit) {
    val context = LocalContext.current
    val still = LocalStillFrame.current
    val ticking by produceState(Date()) {
        while (!still) {
            delay(1000)
            value = Date()
        }
    }
    val now = at ?: ticking
    val is24 = DateFormat.is24HourFormat(context)
    val clock = SimpleDateFormat(if (is24) "HH:mm" else "h:mm", Locale.getDefault()).format(now)
    val date = SimpleDateFormat("EEE MMM d", Locale.getDefault()).format(now).uppercase()
    val today = now.toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
    val hijri = if (settings.hijri) Hijri.format(today, settings.hijriOffset) else null
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .retroWindow(settings.palette)
            .retroClick("Open the clock", onClick = onTap)
            .padding(horizontal = 6.dp, vertical = 4.dp),
    ) {
        // A second date fills the window: on short screens and with large text the label makes room for it.
        val roomForLabel = hijri == null || maxHeight >= with(LocalDensity.current) { 74.sp.toDp() } + 6.dp
        // Standing up, the window's height is given: two dates spread over all of it.
        val spread = hijri != null && constraints.hasFixedHeight
        val room = constraints.maxWidth
        // Without that room the lines close up too.
        fun Modifier.close(edge: TextUnit) = if (roomForLabel) this else lessHigh(edge)
        Column(
            if (spread) Modifier.fillMaxHeight() else Modifier,
            verticalArrangement = if (spread) Arrangement.SpaceBetween else Arrangement.spacedBy(if (hijri == null) 4.dp else 2.dp),
        ) {
            if (roomForLabel) Txt("TIME", Retro.label(9.sp, Retro.Gold))
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                // Measured last, so it shrinks before AM or PM is cut off.
                Txt(clock, Retro.label(16.sp), Modifier.weight(1f, fill = false).close(2.sp), maxLines = 1, shrinkToFit = true)
                if (!is24) Txt(SimpleDateFormat("a", Locale.getDefault()).format(now), Retro.body(18.sp, Retro.Mist), Modifier.close(2.sp), maxLines = 1)
            }
            Txt(date, Retro.body(19.sp, Retro.Mist), Modifier.close(3.sp), maxLines = 1)
            if (hijri != null) {
                val style = Retro.body(19.sp, Retro.Mist)
                val width = rememberTextMeasurer().measure(Arabic.inPixels(hijri, style), style, softWrap = false, maxLines = 1).size.width
                // A long month leaves its year out rather than get too small to read. TalkBack still says it.
                val shown = if (width * SMALLEST_WITH_YEAR <= room) hijri else Hijri.format(today, settings.hijriOffset, year = false) ?: hijri
                Txt(shown, style, Modifier.close(1.5.sp).semantics { contentDescription = hijri }, maxLines = 1, shrinkToFit = true)
            }
        }
    }
}

@Composable
private fun HudWindow(state: UiState, onEvent: (UiEvent) -> Unit) {
    val hud = state.hud
    val battery = hud.batteryPercent
    val numbers = NumberFormat.getIntegerInstance()
    Column(
        Modifier
            .fillMaxWidth()
            .retroWindow(state.settings.palette)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatRow(
            label = "HP",
            sub = if (hud.charging) "Charging" else "Battery",
            fraction = (battery ?: 0) / 100f,
            color = if (battery != null && battery < 20) Retro.Red else Retro.Green,
            value = battery?.let { "$it%" } ?: "--",
            description = battery?.let { "Battery $it percent${if (hud.charging) ", charging" else ""}" } ?: "Battery unknown",
            onTap = { onEvent(UiEvent.TapHp) },
            mark = Sprites.bolt.takeIf { hud.charging },
            alarm = battery != null && battery < 20 && !hud.charging,
        )
        val goal = state.settings.stepGoal
        when (val steps = hud.steps) {
            is StepsState.Count -> StatRow(
                label = "XP", sub = "Steps", fraction = steps.steps / goal.toFloat(), color = Retro.Gold,
                value = numbers.format(steps.steps), description = "${steps.steps} steps of $goal today",
                onTap = { onEvent(UiEvent.TapSteps) },
            )
            StepsState.NeedsPermission -> StatRow(
                label = "XP", sub = "Steps", fraction = 0f, color = Retro.Gold, value = "OFF",
                description = "Step tracking is off. Tap to turn it on", onTap = { onEvent(UiEvent.TapSteps) },
            )
            StepsState.NoSensor -> StatRow(
                label = "XP", sub = "Steps", fraction = 0f, color = Retro.Gold, value = "--",
                description = "No step counter on this phone", onTap = { onEvent(UiEvent.TapSteps) },
            )
        }
    }
}

@Composable
private fun StatRow(
    label: String,
    sub: String,
    fraction: Float,
    color: Color,
    value: String,
    description: String,
    onTap: (() -> Unit)? = null,
    /** A small picture beside the label. */
    mark: Sprite? = null,
    alarm: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onTap != null) Modifier.retroClick(description, onClick = onTap) else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.width(74.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Txt(label, Retro.label(11.sp))
                if (mark != null) SpriteImage(mark, Modifier.size(11.dp, 14.dp))
            }
            Txt(sub, Retro.body(18.sp, Retro.Mist))
        }
        PixelBar(fraction, color, Modifier.weight(1f), alarm = alarm)
        Txt(value, Retro.label(11.sp), Modifier.widthIn(min = 66.dp), maxLines = 1, align = TextAlign.End)
    }
}

@Composable
private fun QuestWindow(quest: QuestState, palette: WindowPalette, onTap: () -> Unit) {
    val context = LocalContext.current
    val (title, time) = when (quest) {
        is QuestState.Next -> {
            val now = System.currentTimeMillis()
            val pattern = if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm a"
            quest.title to if (quest.beginMillis <= now) "NOW" else SimpleDateFormat(pattern, Locale.getDefault()).format(Date(quest.beginMillis))
        }
        QuestState.NoneToday -> "No quests in the next day" to ""
        QuestState.NeedsPermission -> "Tap to read your calendar" to ""
    }
    Row(
        Modifier
            .fillMaxWidth()
            .retroWindow(palette)
            .retroClick("Next quest: $title", onClick = onTap)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpriteImage(Sprites.calendar, Modifier.size(32.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Txt("NEXT QUEST", Retro.label(9.sp, Retro.Gold))
            Txt(title, Retro.body(22.sp), maxLines = 1)
        }
        if (time.isNotEmpty()) Txt(time.uppercase(), Retro.label(11.sp), maxLines = 1)
    }
}

/** Heights of the BARD window with full-size and with small buttons. */
private val BardFull = 64.dp
private val BardSmall = 50.dp

/** The song that is playing, while there is one. */
@Composable
private fun BardWindow(song: Bard, palette: WindowPalette, small: Boolean, onEvent: (UiEvent) -> Unit) {
    BardRow(song, onEvent, Modifier.retroWindow(palette).padding(horizontal = 6.dp, vertical = if (small) 0.dp else 4.dp), small)
}

@Composable
private fun SwipeHint(onTap: () -> Unit) {
    val blink = blinkPhase()
    Column(
        Modifier
            .background(Retro.Ink.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
            .retroClick("Open items", onClick = onTap)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SpriteImage(Sprites.arrowUp, Modifier.size(14.dp, 8.dp).alpha(if (blink) 0f else 1f))
        Txt("SWIPE UP · ITEMS", Retro.label(9.sp, Retro.Mist))
    }
}

/** The guide's box takes a held finger as the sky does: with a song playing there may be little sky left. */
private fun holdForCommands(state: UiState, holdSky: () -> Unit): (() -> Unit)? =
    if (state.settings.shows(HomePart.COMMANDS)) null else holdSky

/** The guide while GUIDE is on WHEN NEEDED: comes up over everything, says it, and goes. A tap sends it away. */
@Composable
private fun BoxScope.GuidePopup(state: UiState, textSize: Int, onEvent: (UiEvent) -> Unit, modifier: Modifier) {
    StepWindow(
        state.takeIf { it.guideSpeaks && it.consent == null && it.launching == null },
        { Roll.RISE },
        Modifier.align(Alignment.BottomStart).clearOfEdges().imePadding().padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        DialogueBox(
            message = it.message,
            continues = it.dialogueContinues,
            palette = it.settings.palette,
            textSize = textSize,
            onContinue = { onEvent(UiEvent.AdvanceDialogue) },
            modifier = modifier.semantics { paneTitle = "Guide: ${it.message}" },
            popup = true,
        )
    }
}

@Composable
private fun DialogueBox(
    message: String,
    continues: Boolean,
    palette: WindowPalette,
    textSize: Int,
    onContinue: () -> Unit,
    modifier: Modifier,
    popup: Boolean = false,
    onHold: (() -> Unit)? = null,
) {
    var done by remember { mutableStateOf(false) }
    val blink = blinkPhase()
    Box(modifier.fillMaxWidth().padding(top = 10.dp)) {
        Box(
            Modifier
                .fillMaxSize()
                .retroWindow(palette)
                .then(
                    when {
                        continues || popup -> Modifier.retroClick(if (continues) "Continue" else "Close", onLongClick = onHold, onClick = onContinue)
                        onHold != null -> Modifier.pointerInput(onHold) { detectTapGestures(onLongPress = { onHold() }) }
                        else -> Modifier
                    },
                )
                .padding(horizontal = 10.dp, vertical = 8.dp)
                // One that pops up is announced as a pane instead.
                .then(if (popup) Modifier else Modifier.semantics { liveRegion = LiveRegionMode.Polite }),
        ) {
            TypewriterText(message, Retro.body(textSize.sp), Modifier.padding(top = 6.dp)) { done = it }
            // The blinking arrow means "tap to continue", as in the games.
            if (done && continues) {
                SpriteImage(Sprites.arrowDown, Modifier.align(Alignment.BottomEnd).size(14.dp, 8.dp).alpha(if (blink) 0f else 1f))
            }
        }
        Txt(
            "GUIDE",
            Retro.label(9.sp, Retro.Gold),
            Modifier
                .offset(x = 12.dp, y = (-10).dp)
                .background(Retro.Ink, RoundedCornerShape(4.dp))
                .border(2.dp, Retro.White, RoundedCornerShape(4.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .semantics { heading() },
        )
    }
}
