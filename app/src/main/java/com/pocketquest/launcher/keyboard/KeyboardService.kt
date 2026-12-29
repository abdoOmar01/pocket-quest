package com.pocketquest.launcher.keyboard

import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.provider.Settings as AndroidSettings
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.pocketquest.launcher.audio.Buzzer
import com.pocketquest.launcher.audio.ChipSynth
import com.pocketquest.launcher.audio.Sfx
import com.pocketquest.launcher.data.SettingsStore
import com.pocketquest.launcher.model.KeyLanguage
import com.pocketquest.launcher.model.KeyboardStatus
import com.pocketquest.launcher.model.Settings
import com.pocketquest.launcher.model.Weather
import com.pocketquest.launcher.ui.components.minuteNow
import com.pocketquest.launcher.wallpaper.viewNow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The 16-bit keyboard, for every app once the player has picked it in Android's settings. What is typed goes
 * straight to the app with the text field: it is not kept, not logged and never sent anywhere.
 */
class KeyboardService : InputMethodService(), LifecycleOwner, SavedStateRegistryOwner, KeyTaps {
    private val registry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    private val typist = Typist { currentInputConnection }
    private val store by lazy { SettingsStore(applicationContext) }
    private val synth = ChipSynth()
    private val buzzer by lazy { Buzzer(this) }

    internal var state by mutableStateOf(KeyboardState())
        private set
    internal var settings by mutableStateOf(Settings())
        private set

    /** What ordinary fields are written in. Only the keyboard changes it, so it is read once. */
    private var language: KeyLanguage? = null

    /** The last report the launcher saved. The keyboard never asks for one. */
    private var weather by mutableStateOf<Weather?>(null)
    private var minute by mutableIntStateOf(minuteNow())

    /** Android tells only whether something was copied; what it is stays unread. */
    private val clipboard by lazy { getSystemService(ClipboardManager::class.java) }
    private val copying = ClipboardManager.OnPrimaryClipChangedListener { lookForCopied() }

    /** A field is open. A finger still down when it closes types nothing into the next one. */
    private var open = false

    override fun onCreate() {
        savedState.performRestore(null)
        super.onCreate()
        registry.currentState = Lifecycle.State.CREATED
        lifecycleScope.launch {
            store.snapshots.collect { saved ->
                // This may come after a field was opened, and even after a tap on the globe, which then wins.
                if (language == null) {
                    language = saved.settings.keyLanguage
                    if (!state.field.latin) state = state.copy(language = saved.settings.keyLanguage)
                }
                settings = saved.settings
                weather = saved.weather
            }
        }
        lifecycleScope.launch {
            while (true) {
                delay(MINUTE_CHECK_MILLIS)
                minute = minuteNow()
            }
        }
    }

    override fun onCreateInputView(): View {
        window?.window?.decorView?.let {
            it.setViewTreeLifecycleOwner(this)
            it.setViewTreeSavedStateRegistryOwner(this)
        }
        return ComposeView(this).apply {
            setContent {
                // Only what the scenery depends on: painting it anew for every setting would take long.
                val view = settings.let { s ->
                    remember(s.keyScene, s.land, s.sky, s.weather, weather, minute) { if (s.keyScene) viewNow(s, weather) else null }
                }
                KeyboardBoard(state, settings.palette, view, this@KeyboardService, pixelEmoji = settings.pixelIcons)
            }
        }
    }

    /** Android's own full-screen text box would hide the app on a phone on its side. */
    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onStartInputView(info: EditorInfo, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val field = Field.of(info.inputType, info.imeOptions, info.actionId.takeIf { info.actionLabel != null })
        typist.reset()
        state = state.open(field, language ?: settings.keyLanguage, restarting).auto(typist.wantsCapital(field))
        minute = minuteNow()
        lookForCopied()
        if (!open) clipboard.addPrimaryClipChangedListener(copying)
        open = true
        registry.currentState = Lifecycle.State.RESUMED
    }

    override fun onUpdateSelection(oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int, candidatesStart: Int, candidatesEnd: Int) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        if (open) state = state.auto(typist.wantsCapital(state.field))
    }

    private fun lookForCopied() {
        state = state.copy(copied = clipboard.hasPrimaryClip())
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        open = false
        clipboard.removePrimaryClipChangedListener(copying)
        super.onFinishInputView(finishingInput)
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        // Nothing is drawn while it can't be seen.
        registry.currentState = Lifecycle.State.CREATED
    }

    override fun onDestroy() {
        registry.currentState = Lifecycle.State.DESTROYED
        clipboard.removePrimaryClipChangedListener(copying)
        synth.release()
        super.onDestroy()
    }

    // ---- Keys ---------------------------------------------------------------------------------

    override fun touched(key: Key) {
        if (settings.keySound) {
            synth.play(
                when (key.press) {
                    Press.Space -> Sfx.KEY_SPACE
                    Press.Delete -> Sfx.KEY_DELETE
                    Press.Enter -> Sfx.KEY_ENTER
                    else -> Sfx.KEY
                },
            )
        }
        if (settings.keyBuzz) buzzer.tick()
    }

    override fun press(press: Press): Boolean {
        if (!open) return false
        val now = SystemClock.uptimeMillis()
        val field = state.field
        when (press) {
            Press.Shift -> state = state.tapShift(now)
            is Press.Turn -> state = state.turnTo(press.page)
            is Press.Sheet -> state = state.turnTo(press)
            Press.Language -> {
                state = state.nextLanguage()
                // A field that wants Latin letters says nothing about the next one.
                if (!field.latin) saveLanguage()
            }
            is Press.Type -> typist.type(if (state.raised) Choice(press.text).raised().text else press.text)
            Press.Space -> typist.space(field, now)
            Press.Delete -> typist.delete(field)
            Press.Enter -> typist.enter(field)
            Press.Paste -> typist.paste()
        }
        if (press is Press.Type || press == Press.Space || press == Press.Delete || press == Press.Enter || press == Press.Paste) {
            state = state.typed().auto(typist.wantsCapital(field))
        }
        return true
    }

    private fun saveLanguage() {
        val picked = state.language
        language = picked
        lifecycleScope.launch { store.update { it.copy(keyLanguage = picked) } }
    }

    override fun pickKeyboard() {
        getSystemService(InputMethodManager::class.java).showInputMethodPicker()
    }

    companion object {
        private const val MINUTE_CHECK_MILLIS = 20_000L

        /** Whether the player has added this keyboard in Android's settings, and chosen it. */
        fun status(context: Context): KeyboardStatus {
            val me = ComponentName(context, KeyboardService::class.java)
            val inUse = context.getSystemService(InputMethodManager::class.java).enabledInputMethodList
            if (inUse.none { it.component == me }) return KeyboardStatus.OFF
            val chosen = AndroidSettings.Secure.getString(context.contentResolver, AndroidSettings.Secure.DEFAULT_INPUT_METHOD)
            return if (chosen != null && ComponentName.unflattenFromString(chosen) == me) KeyboardStatus.CHOSEN else KeyboardStatus.ADDED
        }
    }
}
