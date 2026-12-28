package com.pocketquest.launcher.keyboard

import android.app.Application
import android.content.ComponentName
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import com.pocketquest.launcher.data.SettingsStore
import com.pocketquest.launcher.model.KeyLanguage
import com.pocketquest.launcher.model.KeyboardStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.util.ReflectionHelpers

/** Drives the real service, with Robolectric in Android's place. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class KeyboardServiceTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val controller = Robolectric.buildService(KeyboardService::class.java)

    private val sentences = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
    private val box = BaseInputConnection(View(app), true)
    private val text get() = box.editable.toString()

    private fun KeyboardService.show(type: Int, options: Int = 0) {
        val info = EditorInfo().apply { inputType = type; imeOptions = options }
        ReflectionHelpers.setField(android.inputmethodservice.InputMethodService::class.java, this, "mStartedInputConnection", box)
        onStartInputView(info, false)
    }

    private fun KeyboardService.type(keys: String) = keys.forEach { press(if (it == ' ') Press.Space else Press.Type("$it")) }

    private fun until(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!done()) {
            assertTrue("no $what", System.currentTimeMillis() < end)
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
    }

    // The settings outlive a test.
    @Before fun startInEnglish() = runBlocking { SettingsStore(app).update { it.copy(keyLanguage = KeyLanguage.ENGLISH, keyScene = false) } }
    @After fun leaveDefaults() = runBlocking { SettingsStore(app).update { it.copy(keyLanguage = KeyLanguage.ENGLISH, keyScene = true) } }

    @Test fun `settings that load after the field opens leave its capital alone`() {
        val keyboard = controller.create().get()
        keyboard.show(sentences)
        assertTrue(keyboard.state.raised)
        until("settings") { !keyboard.settings.keyScene }
        assertTrue(keyboard.state.raised)
        controller.destroy()
    }

    @Test fun `settings that load after a tap on the globe leave the language alone`() {
        val keyboard = controller.create().get()
        keyboard.show(sentences)
        keyboard.press(Press.Language)
        until("settings") { !keyboard.settings.keyScene }
        assertEquals(KeyLanguage.ARABIC, keyboard.state.language)
        keyboard.show(sentences)
        assertEquals(KeyLanguage.ARABIC, keyboard.state.language)
        controller.destroy()
    }

    @Test fun `it writes with capitals and full stops, and rests when hidden`() {
        val keyboard = controller.create().get()
        assertTrue(keyboard.onCreateInputView() is ComposeView)
        assertFalse(keyboard.onEvaluateFullscreenMode())
        keyboard.show(sentences)
        assertEquals(Lifecycle.State.RESUMED, keyboard.lifecycle.currentState)
        assertTrue(keyboard.state.raised)
        keyboard.type("hi hero  so")
        assertEquals("Hi hero. So", text)
        keyboard.press(Press.Delete)
        assertEquals("Hi hero. S", text)

        keyboard.onFinishInputView(true)
        assertFalse(keyboard.press(Press.Type("x")))
        assertEquals("Hi hero. S", text)
        keyboard.onWindowHidden()
        assertEquals(Lifecycle.State.CREATED, keyboard.lifecycle.currentState)
        controller.destroy()
        assertEquals(Lifecycle.State.DESTROYED, keyboard.lifecycle.currentState)
    }

    @Test fun `it comes back in the language it was left in, but not after an email address`() {
        val store = SettingsStore(app)
        val keyboard = controller.create().get()
        keyboard.show(sentences)
        keyboard.press(Press.Language)
        assertEquals(KeyLanguage.ARABIC, keyboard.state.language)
        until("saved language") { runBlocking { store.current().settings.keyLanguage } == KeyLanguage.ARABIC }

        keyboard.show(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        assertEquals(KeyLanguage.ENGLISH, keyboard.state.language)
        keyboard.press(Press.Language)
        keyboard.press(Press.Language)
        keyboard.show(sentences)
        assertEquals(KeyLanguage.ARABIC, keyboard.state.language)
        controller.destroy()

        val next = Robolectric.buildService(KeyboardService::class.java)
        next.create()
        until("same language again") { next.get().state.language == KeyLanguage.ARABIC }
        next.destroy()
    }

    @Test fun `it knows whether it is added and chosen`() {
        val phone = shadowOf(app.getSystemService(InputMethodManager::class.java))
        assertEquals(KeyboardStatus.OFF, KeyboardService.status(app))
        val me = ComponentName(app, KeyboardService::class.java)
        phone.setEnabledInputMethodInfoList(listOf(InputMethodInfo(me.packageName, me.className, "Pocket Quest keyboard", null)))
        Settings.Secure.putString(app.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD, "com.example/.Keys")
        assertEquals(KeyboardStatus.ADDED, KeyboardService.status(app))
        Settings.Secure.putString(app.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD, me.flattenToShortString())
        assertEquals(KeyboardStatus.CHOSEN, KeyboardService.status(app))
    }
}
