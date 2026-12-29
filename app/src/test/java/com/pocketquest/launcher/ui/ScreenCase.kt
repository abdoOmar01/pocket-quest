package com.pocketquest.launcher.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.pocketquest.launcher.model.MoonPhase
import com.pocketquest.launcher.model.UiEvent
import com.pocketquest.launcher.model.UiState
import com.pocketquest.launcher.ui.components.LocalIconLoader
import com.pocketquest.launcher.ui.components.LocalMoon
import com.pocketquest.launcher.ui.components.LocalSkyMinute
import com.pocketquest.launcher.ui.components.LocalStillFrame
import com.pocketquest.launcher.ui.home.HomeScreen
import java.io.File
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What the tests of the home screen and its menus share: see [ScreensTest]. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
abstract class ScreenCase {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    protected val events = mutableListOf<UiEvent>()
    protected val base = Fixtures.home
    /** Without scanlines, to look at single colors. */
    protected val noCrt = base.settings.copy(crt = false)

    /** Sends an event as if the screen had. */
    protected var send: (UiEvent) -> Unit = {}
        private set

    protected fun show(state: UiState) { typing(state) { s, _ -> s } }

    /** The screen with a state that changes as the view model would. */
    protected fun typing(first: UiState, change: (UiState, UiEvent) -> UiState): () -> UiState {
        var state by mutableStateOf(first)
        send = { events += it; state = change(state, it) }
        rule.setContent {
            CompositionLocalProvider(LocalWindowInfo provides InFront, LocalIconLoader provides FakeIcons(), LocalStillFrame provides true, LocalSkyMinute provides 23 * 60, LocalMoon provides MoonPhase(300.0)) {
                HomeScreen(state, send)
            }
        }
        rule.waitForIdle()
        return { state }
    }

    protected fun snap(name: String) {
        val dir = File(System.getProperty("screenshots.dir") ?: "build/screenshots").apply { mkdirs() }
        // What was tapped just before still looks pressed for a moment.
        if (rule.mainClock.autoAdvance) rule.mainClock.advanceTimeBy(100)
        // Draw the window's view tree directly; captureToImage() waits for a frame Robolectric never sends.
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Every color in the place of [node], as it is on screen. */
    protected fun colorsIn(node: SemanticsNodeInteraction): Set<Int> {
        val at = node.fetchSemanticsNode().boundsInRoot
        val view = rule.activity.window.decorView
        val whole = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        return (at.top.toInt() until at.bottom.toInt()).flatMap { y -> (at.left.toInt() until at.right.toInt()).map { x -> whole.getPixel(x, y) } }.toSet()
    }
}

/** Tests have no window in front, and only a field in one shows its cursor and scrolls to it. */
object InFront : WindowInfo {
    override val isWindowFocused = true
}
