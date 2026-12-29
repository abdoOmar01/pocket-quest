package com.pocketquest.launcher.keyboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.pocketquest.launcher.model.KeyLanguage
import com.pocketquest.launcher.model.Land
import com.pocketquest.launcher.model.MoonPhase
import com.pocketquest.launcher.model.WindowPalette
import com.pocketquest.launcher.pixel.EmojiArt
import com.pocketquest.launcher.pixel.PixelArt
import com.pocketquest.launcher.ui.components.SkyView
import com.pocketquest.launcher.ui.components.skyView
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws the keyboard, saves pictures of it to app/build/screenshots, and puts fingers on it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class KeyboardBoardTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf(KeyboardState())
    private val touched = mutableListOf<Press>()
    private val pressed = mutableListOf<Press>()
    private var picker = 0
    private var listening = true
    private val taps = object : KeyTaps {
        override fun touched(key: Key) { touched += key.press }
        override fun press(press: Press): Boolean {
            if (listening) pressed += press
            return listening
        }
        override fun pickKeyboard() { picker++ }
    }
    private val typed get() = pressed.joinToString("") { (it as? Press.Type)?.text ?: "<$it>" }

    private fun scene(land: Land, hour: Int): SkyView = skyView(land, alwaysNight = false, weather = null, hour * 60, now = 0, moon = MoonPhase(120.0))

    private fun show(
        with: KeyboardState = KeyboardState(),
        view: SkyView? = scene(Land.PEAKS, 23),
        palette: WindowPalette = WindowPalette.AZURE,
        fontScale: Float = 1f,
        direction: LayoutDirection = LayoutDirection.Ltr,
        pixelEmoji: Boolean = true,
    ) {
        state = with
        rule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale), LocalLayoutDirection provides direction) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                    KeyboardBoard(state, palette, view, taps, Modifier.testTag("board"), pixelEmoji)
                }
            }
        }
        rule.waitForIdle()
    }

    private fun snap(name: String) {
        val dir = File(System.getProperty("screenshots.dir") ?: "build/screenshots").apply { mkdirs() }
        val view = rule.activity.window.decorView
        val all = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(all))
        val board = rule.onNodeWithTag("board").fetchSemanticsNode().boundsInRoot
        val top = board.top.toInt().coerceAtLeast(0)
        val picture = Bitmap.createBitmap(all, 0, top, all.width, minOf(board.height.toInt(), all.height - top))
        File(dir, "$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** The middle of the key called [name], on the board. */
    private fun at(name: String): Offset {
        val board = rule.onNodeWithTag("board").fetchSemanticsNode().boundsInRoot
        return rule.onNodeWithContentDescription(name).fetchSemanticsNode().boundsInRoot.center - board.topLeft
    }

    private fun fingers(what: TouchInjectionScope.() -> Unit) {
        rule.onNodeWithTag("board").performTouchInput(what)
        rule.waitForIdle()
    }

    private fun pass(millis: Long) = rule.mainClock.advanceTimeBy(millis)

    /** The pictures of the open sheet and the tabs are made in the background. */
    private fun emojiDrawn(pixel: Boolean = true) {
        val shown = (state.rows.flatten() + KeyLayouts.tabs).filter { it.emoji }.map { it.label }
        rule.waitUntil(20_000) { shown.all { EmojiArt.ready(it, pixel) != null } }
        rule.waitForIdle()
    }

    // ---- Pictures ----

    @Test fun english() {
        show()
        snap("200-keys-english")
    }

    @Test fun capitals() {
        show(KeyboardState().tapShift(1).tapShift(2))
        snap("201-keys-caps-lock")
    }

    @Test fun arabic() {
        show(KeyboardState(language = KeyLanguage.ARABIC), scene(Land.DESERT, 12))
        snap("202-keys-arabic")
    }

    @Test fun symbols() {
        show(KeyboardState().turnTo(Page.SYMBOLS))
        snap("203-keys-symbols")
        state = state.turnTo(Page.MORE)
        rule.waitForIdle()
        snap("204-keys-more")
        state = KeyboardState(language = KeyLanguage.ARABIC).turnTo(Page.SYMBOLS)
        rule.waitForIdle()
        snap("205-keys-symbols-arabic")
        state = state.turnTo(Page.MORE)
        rule.waitForIdle()
        snap("206-keys-more-arabic")
    }

    @Test fun emoji() {
        show(KeyboardState(copied = true).turnTo(Page.EMOJI))
        for (sheet in Emoji.sheets.indices) {
            state = state.turnTo(Press.Sheet(sheet))
            rule.waitForIdle()
            emojiDrawn()
            snap("224-keys-emoji-$sheet")
        }
    }

    /** Drawn from a font for text, one would be black on black. */
    @Test fun `every emoji is a picture`() = runBlocking {
        for (text in EmojiGroup.entries.flatMap { it.emoji }) {
            val picture = EmojiArt.of(text, pixel = true).asAndroidBitmap()
            val pixels = IntArray(picture.width * picture.height).also { picture.getPixels(it, 0, picture.width, 0, 0, picture.width, picture.height) }
            val drawn = pixels.filter { it != 0 && it != PixelArt.INK }
            assertTrue("$text has ${drawn.size} pixels in ${drawn.toSet().size} colors", drawn.size > 30 && drawn.toSet().size > 1)
        }
    }

    @Test fun emojiAsTheyAre() {
        show(KeyboardState().turnTo(Page.EMOJI), pixelEmoji = false)
        emojiDrawn(pixel = false)
        snap("225-keys-emoji-original")
    }

    @Test fun emojiNarrowAndLarge() {
        RuntimeEnvironment.setQualifiers("w320dp-h533dp-hdpi")
        show(KeyboardState(language = KeyLanguage.ARABIC, copied = true).turnTo(Page.EMOJI), fontScale = 2f)
        emojiDrawn()
        snap("226-keys-emoji-narrow")
    }

    @Test fun emojiLandscape() {
        RuntimeEnvironment.setQualifiers("w844dp-h390dp-land-xhdpi")
        show(KeyboardState(copied = true).turnTo(Page.EMOJI))
        emojiDrawn()
        snap("227-keys-emoji-landscape")
        rule.onNodeWithContentDescription("Food and drink").assertDoesNotExist()
        fingers { down(at("Paste")); up() }
        assertEquals(listOf<Press>(Press.Paste), pressed)
    }

    @Test fun paste() {
        show(KeyboardState(copied = true))
        snap("228-keys-paste")
        state = KeyboardState(Field.of(InputType.TYPE_CLASS_NUMBER, EditorInfo.IME_ACTION_NEXT), copied = true)
        rule.waitForIdle()
        snap("229-keys-paste-numbers")
    }

    @Test fun pads() {
        for ((name, type) in listOf("numbers" to InputType.TYPE_CLASS_NUMBER, "phone" to InputType.TYPE_CLASS_PHONE)) {
            if (name == "numbers") show(KeyboardState(Field.of(type, EditorInfo.IME_ACTION_NEXT))) else state = KeyboardState(Field.of(type, EditorInfo.IME_ACTION_DONE))
            rule.waitForIdle()
            snap("207-keys-$name")
        }
    }

    @Test fun scenes() {
        var view by mutableStateOf(scene(Land.PEAKS, 12))
        rule.setContent { Box(Modifier.testTag("board")) { KeyboardBoard(state, WindowPalette.AZURE, view, taps) } }
        for (land in Land.entries) for (hour in listOf(7, 12, 23)) {
            view = scene(land, hour)
            rule.waitForIdle()
            snap("210-keys-${land.name.lowercase()}-$hour")
        }
    }

    @Test fun plainWindow() {
        show(KeyboardState(Field.of(InputType.TYPE_CLASS_TEXT, EditorInfo.IME_ACTION_SEND)), view = null, palette = WindowPalette.EMBER)
        snap("211-keys-window")
    }

    @Test fun largeText() {
        show(KeyboardState(Field.of(InputType.TYPE_CLASS_TEXT, EditorInfo.IME_ACTION_SEARCH)), fontScale = 2f)
        snap("212-keys-large-text")
        state = KeyboardState(language = KeyLanguage.ARABIC)
        rule.waitForIdle()
        snap("213-keys-large-text-arabic")
    }

    @Test fun narrow() {
        RuntimeEnvironment.setQualifiers("w320dp-h533dp-hdpi")
        show(KeyboardState(Field.of(InputType.TYPE_CLASS_TEXT, EditorInfo.IME_ACTION_SEARCH)))
        snap("214-keys-narrow")
        state = KeyboardState(language = KeyLanguage.ARABIC)
        rule.waitForIdle()
        snap("215-keys-narrow-arabic")
    }

    @Test fun landscape() {
        RuntimeEnvironment.setQualifiers("w844dp-h390dp-land-xhdpi")
        show(view = scene(Land.SEA, 18))
        snap("216-keys-landscape")
        // Not more than about half of the screen.
        assertTrue(rule.onNodeWithTag("board").fetchSemanticsNode().boundsInRoot.height < rule.activity.window.decorView.height * 0.56f)
    }

    @Test fun holding() {
        show()
        fingers { down(at("e")) }
        snap("220-keys-bubble")
        pass(BoardTouch.HOLD_MILLIS + 50)
        snap("221-keys-hold")
        fingers { up() }
        assertEquals("3", typed)
        pass(200)
        fingers { down(at("o")) }
        pass(BoardTouch.HOLD_MILLIS + 50)
        snap("222-keys-hold-two-rows")
        fingers { up() }
        state = KeyboardState(language = KeyLanguage.ARABIC)
        rule.waitForIdle()
        fingers { down(at("Full stop")) }
        pass(BoardTouch.HOLD_MILLIS + 50)
        snap("223-keys-harakat")
        fingers { up() }
        assertEquals("39\u064E", typed)
    }

    // ---- Fingers ----

    @Test fun `a tap types when the finger lifts, and sounds when it lands`() {
        show()
        fingers { down(at("h")) }
        assertEquals(listOf<Press>(Press.Type("h")), touched)
        assertEquals("", typed)
        fingers { up() }
        assertEquals("h", typed)
    }

    @Test fun `overlapping fingers type in the order they landed`() {
        show()
        fingers {
            down(1, at("t"))
            down(2, at("h"))
            up(1)
            down(3, at("e"))
            up(3)
            up(2)
        }
        assertEquals("the", typed)
    }

    @Test fun `there are no gaps between the keys`() {
        show()
        val between = (at("g") + at("h")) / 2f
        fingers { down(between + Offset(1f, 0f)); up() }
        // Left of A is still A.
        fingers { down(Offset(2f, at("a").y)); up() }
        assertEquals("ha", typed)
    }

    @Test fun `the sky above the keys types nothing`() {
        show()
        fingers { down(Offset(200f, 20f)); up() }
        assertEquals("" to 0, typed to touched.size)
    }

    @Test fun `a finger that slips slides over to the next key`() {
        show()
        fingers { down(at("g")); moveTo(at("h")); up() }
        assertEquals("h", typed)
    }

    @Test fun `sliding off Enter or the space bar takes it back`() {
        show()
        fingers { down(at("Enter")); moveTo(at("m")); up() }
        fingers { down(at("Space")); moveTo(at("g")); up() }
        assertEquals("", typed)
    }

    @Test fun `holding offers the other letters, and sliding picks one`() {
        show()
        val step = with(rule.density) { 44f * density }
        fingers { down(at("a")) }
        pass(BoardTouch.HOLD_MILLIS + 50)
        fingers { moveBy(Offset(step, 0f)); up() }
        assertEquals("à", typed)
        pressed.clear()
        // From the right half of the board they run to the left; the second row is above.
        fingers { down(at("o")) }
        pass(BoardTouch.HOLD_MILLIS + 50)
        fingers { moveBy(Offset(-step, 0f)); up() }
        assertEquals("ó", typed)
        pressed.clear()
        fingers { down(at("o")) }
        pass(BoardTouch.HOLD_MILLIS + 50)
        fingers { moveBy(Offset(0f, -step)); up() }
        assertEquals("õ", typed)
    }

    @Test fun `a second finger settles the choice of the first`() {
        show()
        fingers { down(1, at("e")) }
        pass(BoardTouch.HOLD_MILLIS + 50)
        fingers { down(2, at("d")); up(1); up(2) }
        assertEquals("3d", typed)
    }

    @Test fun `delete works at once and repeats while it is held`() {
        show()
        fingers { down(at("Delete")) }
        assertEquals(1, pressed.size)
        pass(BoardTouch.REPEAT_AFTER_MILLIS + 5 * BoardTouch.REPEAT_MILLIS + 20)
        assertTrue("${pressed.size}", pressed.size in 5..8)
        fingers { up() }
        val then = pressed.size
        pass(1_000)
        assertEquals(then, pressed.size)
        assertTrue(pressed.all { it == Press.Delete })
        assertEquals(1, touched.size) // one sound, not twenty a second
    }

    @Test fun `delete stops when the field is gone`() {
        show()
        fingers { down(at("Delete")) }
        listening = false
        pass(2_000)
        listening = true
        pass(2_000)
        assertEquals(1, pressed.size)
        fingers { up() }
    }

    @Test fun `the globe changes the language, or opens the list of keyboards when held`() {
        show()
        fingers { down(at("Switch to Arabic")); up() }
        assertEquals(listOf<Press>(Press.Language) to 0, pressed to picker)
        fingers { down(at("Switch to Arabic")) }
        pass(BoardTouch.HOLD_MILLIS + 50)
        fingers { up() }
        assertEquals(1 to 1, pressed.size to picker)
    }

    @Test fun `fingers that Android takes away type nothing`() {
        show()
        fingers { down(at("g")); cancel() }
        pass(1_000)
        assertEquals("", typed)
        fingers { down(at("h")); up() }
        assertEquals("h", typed)
    }

    @Test fun `shift counts at once, so a letter may overlap it`() {
        show()
        fingers { down(1, at("Shift")); down(2, at("a")); up(2); up(1) }
        assertEquals(listOf(Press.Shift, Press.Type("a")), pressed)
    }

    /** The strip of sky above the keys, where the bubbles of the first row go. */
    private fun sky(): Bitmap {
        val view = rule.activity.window.decorView
        val all = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(all))
        val top = rule.onNodeWithTag("board").fetchSemanticsNode().boundsInRoot.top.toInt()
        return Bitmap.createBitmap(all, 0, top, all.width, (30 * rule.density.density).toInt())
    }

    @Test fun `PASTE is there only while something is copied, and works on lifting`() {
        show()
        rule.onNodeWithContentDescription("Paste").assertDoesNotExist()
        state = state.copy(copied = true)
        rule.waitForIdle()
        fingers { down(at("Paste")) }
        assertEquals(emptyList<Press>(), pressed)
        fingers { up() }
        assertEquals(listOf<Press>(Press.Paste), pressed)
    }

    @Test fun `a finger that lands a little above p doesn't paste`() {
        show(KeyboardState(copied = true))
        val p = rule.onNodeWithContentDescription("p").fetchSemanticsNode().boundsInRoot
        val board = rule.onNodeWithTag("board").fetchSemanticsNode().boundsInRoot
        fingers { down(Offset(p.center.x, p.top - 8f) - board.topLeft); up() }
        assertEquals("p", typed)
    }

    @Test fun `emoji are typed, held for a skin color, and found by tabs`() {
        show(KeyboardState().turnTo(Page.EMOJI))
        fingers { down(at("Grinning face")); up() }
        fingers { down(at("Hands and hearts")); up() }
        assertEquals("😀<${Press.Sheet(Emoji.first(EmojiGroup.HANDS))}>", typed)
        state = state.turnTo(pressed.last() as Press.Sheet)
        rule.waitForIdle()
        pressed.clear()
        fingers { down(at("Thumbs up sign")) }
        pass(BoardTouch.HOLD_MILLIS + 50)
        rule.waitUntil(20_000) { EmojiArt.ready("👍🏿", true) != null }
        rule.waitForIdle()
        snap("231-keys-emoji-hold")
        fingers { up() }
        assertEquals("👍🏻", typed)
        assertTrue(rule.onNodeWithContentDescription("Hands and hearts").fetchSemanticsNode().config[SemanticsProperties.Selected])
    }

    @Test fun `passwords are never shown big above the key`() {
        show(KeyboardState(Field.of(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, 0)))
        val empty = sky()
        fingers { down(at("w")) }
        assertTrue(empty.sameAs(sky()))
        fingers { up() }
        // An ordinary field does show it.
        state = KeyboardState()
        rule.waitForIdle()
        fingers { down(at("w")) }
        assertFalse(empty.sameAs(sky()))
        fingers { up() }
    }

    // ---- TalkBack ----

    private fun node(name: String) = rule.onNodeWithContentDescription(name)

    @Test fun `TalkBack can press every key, and reach what is behind holding`() {
        show()
        node("q").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals("q", typed)
        assertEquals(1, touched.size)
        val more = node("a").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals("á", more[0].label)
        rule.runOnIdle { more[0].action() }
        assertEquals("qá", typed)
        val globe = node("Switch to Arabic").fetchSemanticsNode().config[SemanticsActions.CustomActions].single()
        rule.runOnIdle { globe.action() }
        assertEquals(1, picker)
    }

    @Test fun `TalkBack hears capitals, shift and what Enter does`() {
        show(KeyboardState(Field.of(InputType.TYPE_CLASS_TEXT, EditorInfo.IME_ACTION_SEARCH)).tapShift(1))
        node("Capital Q").assertExists()
        node("Search").assertExists()
        assertEquals("On", node("Shift").fetchSemanticsNode().config[SemanticsProperties.StateDescription])
    }

    @Test fun `the keys stay in place on a phone set to Arabic`() {
        show(direction = LayoutDirection.Rtl)
        assertTrue(at("q").x < at("p").x)
        assertTrue(at("Shift").x < at("Delete").x)
        fingers { down(at("q")); up() }
        assertEquals("q", typed)
    }

    @Test fun `a grid gives each place to the nearest key`() {
        val grid = KeyGrid(KeyLayouts.rows(Page.LETTERS, KeyLanguage.ENGLISH), 1_000f, 0f, 50f, 100f)
        assertEquals("q", grid.at(Offset(0f, 60f))?.key?.label)
        assertEquals("a", grid.at(Offset(0f, 160f))?.key?.label)
        assertEquals("l", grid.at(Offset(999f, 160f))?.key?.label)
        assertEquals(Press.Enter, grid.at(Offset(999f, 900f))?.key?.press)
        assertNull(grid.at(Offset(500f, 10f)))
        assertFalse(grid.spots.any { it.rect.left < -0.5f || it.rect.right > 1_000.5f })
    }
}
