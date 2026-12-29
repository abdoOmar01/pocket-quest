package com.pocketquest.launcher.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.pocketquest.launcher.model.HomePart
import com.pocketquest.launcher.model.Menu
import com.pocketquest.launcher.model.UiEvent
import com.pocketquest.launcher.model.UiState
import com.pocketquest.launcher.ui.theme.Retro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** EQUIP > HOME SCREEN: each window can go, alone or with all the others. */
class HomePartsTest : ScreenCase() {
    private fun without(vararg parts: HomePart) = base.copy(settings = base.settings.copy(hiddenParts = parts.toSet()))
    private val everything = HomePart.entries.toTypedArray()

    /** A text that only this part shows. */
    private val mark = mapOf(
        HomePart.GUIDE to "GUIDE", HomePart.SWIPE_HINT to "SWIPE UP · ITEMS", HomePart.COMMANDS to "PORTAL",
        HomePart.HUD to "HP", HomePart.QUEST to "NEXT QUEST", HomePart.LETTERS to "TIME",
    )

    private fun count(text: String) = rule.onAllNodes(hasText(text)).fetchSemanticsNodes().size

    private fun eachAlone(where: String, hint: Boolean = true) {
        var change: (UiState) -> UiState = { it }
        val now = typing(base) { s, e -> if (e == UiEvent.TapHp) change(s) else s }
        val marks = if (hint) mark else mark - HomePart.SWIPE_HINT
        for (gone in HomePart.entries) {
            change = { without(gone) }
            // Any event will do to pass a new state in.
            rule.runOnIdle { send(UiEvent.TapHp) }
            rule.waitForIdle()
            assertEquals(setOf(gone), now().settings.hiddenParts)
            for ((part, text) in marks) assertEquals("$part without $gone", if (part == gone) 0 else 1, count(text))
            snap("95-$where-without-${gone.name.lowercase()}")
        }
    }

    @Test fun eachWindowAlone() = eachAlone("home")

    @Test @Config(qualifiers = "w844dp-h390dp-land-xhdpi") fun eachWindowAloneOnItsSide() = eachAlone("landscape", hint = false)

    private fun allGone(name: String) {
        show(without(*everything))
        for ((part, text) in mark) assertEquals("$part", 0, count(text))
        rule.onNodeWithContentDescription("Party").assertIsDisplayed()
        snap(name)
        // Somewhere there is sky, for the way back.
        holdTheSky()
        assertEquals(listOf<UiEvent>(UiEvent.HoldSky), events)
    }

    /** Holds a finger where there is no window: finds such a place of at least 40dp across. */
    private fun holdTheSky() {
        val windows = rule.onNodeWithContentDescription("Party").fetchSemanticsNode().boundsInRoot
        val root = rule.onRoot().fetchSemanticsNode().boundsInRoot
        val below = root.bottom - windows.bottom
        val beside = root.right - windows.right
        val room = 40 * rule.density.density
        assertTrue("room for a finger: $below below, $beside beside", maxOf(below, beside) >= room)
        val at = if (below >= room) Offset(root.center.x, root.bottom - below / 2) else Offset(root.right - beside / 2, root.center.y)
        rule.onRoot().performTouchInput { longClick(at) }
    }

    @Test fun everythingGone() = allGone("96-home-bare")

    @Test @Config(qualifiers = "w844dp-h390dp-land-xhdpi") fun everythingGoneOnItsSide() = allGone("96-landscape-bare")

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun everythingGoneOnAShortScreenWithLargeText() {
        RuntimeEnvironment.setFontScale(1.3f)
        allGone("96-short-bare")
    }

    /** The hardest case: only the commands and what stands beside them are gone, on a short screen. */
    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun shortScreenKeepsSomeSky() {
        show(without(HomePart.COMMANDS, HomePart.LETTERS))
        snap("97-short-no-commands")
        val quest = rule.onNodeWithText("Team sync").fetchSemanticsNode().boundsInRoot
        val guide = rule.onNodeWithText("GUIDE").fetchSemanticsNode().boundsInRoot
        val sky = guide.top - quest.bottom
        assertTrue("$sky of sky", sky >= 48 * rule.density.density)
        rule.onRoot().performTouchInput { longClick(Offset(width - 60f, quest.bottom + sky / 2)) }
        assertEquals(listOf<UiEvent>(UiEvent.HoldSky), events)
        rule.onRoot().performTouchInput { longClick(Offset(width / 2f, guide.bottom + 60)) }
        assertEquals("the guide's box will do too", listOf<UiEvent>(UiEvent.HoldSky, UiEvent.HoldSky), events)
    }

    @Test fun menusTakeTheRoomOfTheGuide() {
        show(without(HomePart.GUIDE).copy(menu = Menu.EQUIP))
        val list = rule.onNodeWithText("BACK").fetchSemanticsNode().boundsInRoot
        assertTrue(list.top < 100)
        rule.onNodeWithText("LETTERS & TIME").performScrollTo()
        snap("98-equip-home-screen")
    }

    @Test fun theSwitches() {
        show(base.copy(menu = Menu.EQUIP))
        rule.onNodeWithText("WHEN NEEDED").performScrollTo().performClick()
        rule.onNodeWithText("COMMANDS").performScrollTo().performClick()
        rule.onNodeWithText("LETTERS & TIME").performScrollTo().performClick()
        assertEquals(listOf(UiEvent.ShowPart(HomePart.GUIDE, false), UiEvent.ShowPart(HomePart.COMMANDS, false), UiEvent.ShowPart(HomePart.LETTERS, false)), events)
    }

    @Test fun theGuidePopsUpAndATapSendsItAway() {
        show(without(*everything).copy(message = "The spell fizzles. This phone has no flashlight to light.", guideSpeaks = true))
        rule.onNodeWithText("GUIDE").assertIsDisplayed()
        snap("99-guide-popup")
        rule.onNodeWithText("The spell fizzles. This phone has no flashlight to light.").performClick()
        assertEquals(listOf<UiEvent>(UiEvent.AdvanceDialogue), events)
    }

    @Test @Config(qualifiers = "w844dp-h390dp-land-xhdpi") fun theGuidePopsUpOnItsSide() {
        show(without(HomePart.GUIDE).copy(menu = Menu.EQUIP, message = "Hold a finger on the sky to bring up your commands.", guideSpeaks = true))
        rule.onNodeWithText("Hold a finger on the sky to bring up your commands.").assertIsDisplayed()
        snap("99-guide-popup-landscape")
    }

    @Test fun theGuidePopsUpOverAMenu() {
        show(without(HomePart.GUIDE).copy(menu = Menu.ITEMS, message = "NOTES joined the party!", guideSpeaks = true))
        rule.onNodeWithText("NOTES joined the party!").assertIsDisplayed()
        snap("99-guide-popup-menu")
    }

    @Test fun commandsFromTheSky() {
        show(without(*everything).copy(choosingCommand = true))
        snap("99-commands-from-the-sky")
        rule.onNodeWithText("MAGIC").performClick()
        rule.onRoot().performTouchInput { click(Offset(20f, height - 300f)) }
        assertEquals(listOf(UiEvent.OpenMenu(Menu.MAGIC), UiEvent.Back), events)
    }

    // ---- The commands come up at the finger ----

    /** Home without the given windows, where holding the sky and choosing a command do what they do in the view model. */
    private fun holding(vararg gone: HomePart = everything): () -> UiState = typing(without(*gone)) { s, e ->
        when (e) {
            UiEvent.HoldSky -> s.copy(choosingCommand = true)
            UiEvent.Back -> s.copy(choosingCommand = false)
            is UiEvent.OpenMenu -> s.copy(choosingCommand = false, menu = e.menu)
            else -> s
        }
    }

    private fun press(at: Offset) {
        rule.onRoot().performTouchInput { down(at) }
        rule.mainClock.advanceTimeBy(600) // longer than a long press takes
        rule.waitForIdle()
    }

    private fun slideTo(at: Offset) {
        rule.onRoot().performTouchInput { moveTo(at) }
        rule.waitForIdle()
    }

    private fun lift() {
        rule.onRoot().performTouchInput { up() }
        rule.waitForIdle()
    }

    private fun screen() = rule.onRoot().fetchSemanticsNode().boundsInRoot
    private fun commands(): Rect = rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, "Commands")).fetchSemanticsNode().boundsInRoot
    private fun row(name: String) = rule.onNodeWithText(name).fetchSemanticsNode().boundsInRoot
    private fun Rect.holds(other: Rect) = other.left >= left && other.top >= top && other.right <= right && other.bottom <= bottom

    /** Holds the sky [across] and [down] the screen, each from 0 to 1, and gives the place held and that of the list. */
    private fun listFor(across: Float, down: Float): Pair<Offset, Rect> {
        val at = Offset(screen().width * across, screen().height * down)
        press(at)
        lift()
        return at to commands()
    }

    @Test fun theCommandsComeUpAboveTheFinger() {
        holding()
        val (at, list) = listFor(0.5f, 0.85f)
        val gap = at.y - list.bottom
        assertTrue("$gap above the finger", gap > 0 && gap <= 25 * rule.density.density)
        assertEquals("centered on it", at.x, list.center.x, 2f)
        snap("100-commands-at-the-finger")
    }

    @Test fun theCommandsStayOnTheScreenInItsCorners() {
        holding()
        for (across in listOf(0.02f, 0.98f)) {
            val (at, list) = listFor(across, 0.97f)
            assertTrue("$list", screen().holds(list))
            assertTrue("above the finger", list.bottom < at.y)
            rule.runOnIdle { send(UiEvent.Back) }
            rule.waitForIdle()
        }
    }

    @Test @Config(qualifiers = "w844dp-h390dp-land-xhdpi") fun theCommandsComeUpBesideTheFingerOnItsSide() {
        holding()
        val (at, list) = listFor(0.9f, 0.5f)
        assertTrue("$list", screen().holds(list))
        assertTrue("$list left of $at", list.right < at.x)
        snap("100-commands-at-the-finger-landscape")
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi") fun theCommandsComeUpFromTheGuidesBox() {
        RuntimeEnvironment.setFontScale(1.3f)
        holding(HomePart.COMMANDS)
        val guide = rule.onNodeWithText("GUIDE").fetchSemanticsNode().boundsInRoot
        val at = Offset(screen().width * 0.7f, guide.bottom + 60)
        press(at)
        lift()
        assertTrue("above the finger", commands().bottom < at.y)
        assertTrue(screen().holds(commands()))
        snap("100-commands-from-the-guide")
    }

    @Test fun talkBackHasTheCommandsInTheMiddle() {
        holding()
        // A finger has held the sky before: that place no longer counts.
        listFor(0.5f, 0.9f)
        rule.runOnIdle { send(UiEvent.Back) }
        rule.waitForIdle()
        val open = rule.onNodeWithContentDescription("Party").fetchSemanticsNode().config[SemanticsActions.CustomActions].single()
        rule.runOnIdle { open.action() }
        rule.waitForIdle()
        assertEquals(screen().center.x, commands().center.x, 2f)
        assertEquals(screen().center.y, commands().center.y, 2f)
    }

    @Test fun slidingToACommandAndLettingGoOpensIt() {
        val now = holding()
        press(Offset(screen().width / 2, screen().height * 0.85f))
        slideTo(row("STATUS").center)
        slideTo(row("MAGIC").center)
        assertTrue("the hand points at it", colorsIn(rule.onNodeWithText("MAGIC")).contains(Retro.Gold.toArgb()))
        snap("100-commands-slide")
        lift()
        assertEquals(listOf(UiEvent.HoldSky, UiEvent.PointCommand, UiEvent.PointCommand, UiEvent.OpenMenu(Menu.MAGIC)), events)
        assertEquals(Menu.MAGIC, now().menu)
    }

    @Test fun lettingGoWithoutSlidingLeavesTheCommandsOpen() {
        val now = holding()
        val at = Offset(screen().width / 2, screen().height * 0.85f)
        press(at)
        slideTo(at + Offset(2f, 2f)) // a finger is never quite still
        lift()
        assertEquals(listOf<UiEvent>(UiEvent.HoldSky), events)
        assertTrue(now().choosingCommand)
        rule.onNodeWithText("ITEMS").performClick()
        assertEquals(listOf(UiEvent.HoldSky, UiEvent.OpenMenu(Menu.ITEMS)), events)
    }

    @Test fun lettingGoBesideTheCommandsLeavesThemOpen() {
        val now = holding()
        press(Offset(screen().width / 2, screen().height * 0.85f))
        slideTo(row("ITEMS").center)
        slideTo(Offset(4f, 4f))
        lift()
        assertEquals(listOf(UiEvent.HoldSky, UiEvent.PointCommand), events)
        assertTrue(now().choosingCommand)
        assertNull(now().menu)
    }

    @Test fun draggingUpAfterHoldingIsNoSwipe() {
        holding()
        val start = Offset(4f, screen().height * 0.97f)
        press(start)
        // Along the edge of the screen, past the list.
        repeat(8) { slideTo(start - Offset(0f, 100f * (it + 1))) }
        lift()
        assertEquals(listOf<UiEvent>(UiEvent.HoldSky), events)
    }

    @Test fun theCommandsLieOverTheGuidePopup() {
        show(without(*everything).copy(choosingCommand = true, message = "The spell fizzles.", guideSpeaks = true))
        rule.onNodeWithText("PORTAL").performClick()
        assertEquals(listOf<UiEvent>(UiEvent.OpenPortal), events)
    }

    @Test fun talkBackHasTheCommandsAsAnAction() {
        show(without(HomePart.COMMANDS))
        val actions = rule.onNodeWithContentDescription("Party").fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        assertEquals(listOf("Open commands"), actions.map { it.label })
        actions.single().action()
        assertEquals(listOf<UiEvent>(UiEvent.HoldSky), events)
    }

    @Test fun holdingTheSkyDoesNothingWhileTheCommandsShow() {
        show(without(*(everything.toList() - HomePart.COMMANDS).toTypedArray()))
        holdTheSky()
        assertEquals(emptyList<UiEvent>(), events)
    }

    @Test fun theSearchCanBeCleared() {
        val now = typing(base.copy(menu = Menu.ITEMS)) { s, e -> if (e is UiEvent.Query) s.copy(query = e.text) else s }
        rule.onNodeWithContentDescription("Clear").assertDoesNotExist()
        rule.onNodeWithContentDescription("Find item").performTextInput("ca")
        rule.onNodeWithText("Music").assertDoesNotExist()
        val button = rule.onNodeWithContentDescription("Clear").fetchSemanticsNode()
        val least = 44 * rule.density.density
        assertTrue("${button.touchBoundsInRoot}", button.touchBoundsInRoot.width >= least && button.touchBoundsInRoot.height >= least)
        rule.onNodeWithContentDescription("Clear").performClick()
        assertEquals("", now().query)
        rule.onNodeWithText("Music").assertExists()
        rule.onNodeWithContentDescription("Find item").performTextInput("mu")
        assertEquals("nothing is left of the old search", "mu", now().query)
    }

    /** The keyboard goes with the cursor. It would cover the window. */
    @Test fun anAppsWindowClosesTheKeyboardOfItems() {
        typing(base.copy(menu = Menu.ITEMS)) { s, e -> if (e is UiEvent.LongPress) s.copy(actionTarget = e.app) else s }
        rule.onNodeWithContentDescription("Find item").performClick().assertIsFocused()
        rule.onNodeWithText("Clock").performTouchInput { longClick() }
        rule.onNodeWithText("USE").assertIsDisplayed()
        // The field is behind the window now, where TalkBack and tests don't find it: look at what has the focus.
        rule.onAllNodes(isFocused(), useUnmergedTree = true).assertCountEquals(0)
    }
}
