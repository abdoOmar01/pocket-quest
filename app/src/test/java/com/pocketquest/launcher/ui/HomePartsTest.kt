package com.pocketquest.launcher.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import com.pocketquest.launcher.model.HomePart
import com.pocketquest.launcher.model.Menu
import com.pocketquest.launcher.model.UiEvent
import com.pocketquest.launcher.model.UiState
import org.junit.Assert.assertEquals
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
}
