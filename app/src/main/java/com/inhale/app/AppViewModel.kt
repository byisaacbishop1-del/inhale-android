package com.inhale.app

import android.app.Application
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.inhale.app.audio.CueSoundEngine
import com.inhale.app.data.Categories
import com.inhale.app.data.Category
import com.inhale.app.data.Technique
import com.inhale.app.data.TechniqueLibrary
import com.inhale.app.engine.BreathSession
import com.inhale.app.engine.Cue
import com.inhale.app.haptics.HapticEngine
import com.inhale.app.settings.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Screens, in "depth" order: a higher ordinal is further into the app. */
enum class Screen { INTRO, WHEEL, ABOUT, DETAIL, PLAYER }

/**
 * Single source of truth for the app. Survives configuration changes, so a running
 * session never resets if the system theme, font size or window changes.
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {

    val settings = SettingsStore(app)

    /** True when the person has turned animations off in Android's accessibility settings. */
    val reduceMotion: Boolean = try {
        Settings.Global.getFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    } catch (_: Exception) {
        false
    }

    private val sound = CueSoundEngine(app)
    private val haptics = HapticEngine(app)

    var screen by mutableStateOf(if (settings.introOn && !reduceMotion) Screen.INTRO else Screen.WHEEL)
        private set

    /**
     * When the screen last changed. For a moment after that, taps that would act on the new screen are
     * ignored: a double tap meant for the old screen must not land on whatever slides in underneath it
     * (BEGIN and the player's CUES switch sit in the same corner, for example).
     */
    private var navigatedAt = 0L

    /** When the "before you begin" check appeared. It can't be confirmed by the second tap of a double tap. */
    private var safetyShownAt = 0L

    private fun navigate(to: Screen) {
        screen = to
        navigatedAt = SystemClock.uptimeMillis()
    }

    private fun arriving(): Boolean = SystemClock.uptimeMillis() - navigatedAt < NAV_GUARD_MS

    // ---- Wheel -------------------------------------------------------------------------------

    /** Index into [Categories.withAll]; 0 is ALL. */
    var categoryIndex by mutableIntStateOf(0)
        private set

    /** Each category remembers where its wheel was left. */
    private val wheelPositions = IntArray(Categories.withAll.size)

    /** Index of the centred technique in [currentList]. */
    var wheelIndex by mutableIntStateOf(0)
        private set

    val currentCategory: Category get() = Categories.withAll[categoryIndex]

    /** One stable list per wheel category, built once. */
    private val lists: List<List<Technique>> = Categories.withAll.map { TechniqueLibrary.forCategory(it.id) }

    val currentList: List<Technique> get() = lists[categoryIndex]

    // ---- Detail / session --------------------------------------------------------------------

    var selected by mutableStateOf<Technique?>(null)
        private set

    var safetyCheckVisible by mutableStateOf(false)
        private set

    var session by mutableStateOf<BreathSession?>(null)
        private set

    /** Bumped every time the session changes, so Compose redraws the player. */
    var sessionTick by mutableLongStateOf(0L)
        private set

    /** True if either sound or vibration cues are on. */
    val cuesOn: Boolean get() = settings.soundOn || settings.hapticsOn

    init {
        // Render the cue sounds off the main thread so the first tap is instant.
        viewModelScope.launch(Dispatchers.Default) { sound.prepare() }
    }

    fun finishIntro() {
        if (screen == Screen.INTRO) navigate(Screen.WHEEL)
    }

    fun stepCategory(delta: Int) {
        val n = Categories.withAll.size
        setCategory(((categoryIndex + delta) % n + n) % n)
    }

    fun setCategory(index: Int) {
        if (index == categoryIndex || index !in Categories.withAll.indices) return
        wheelPositions[categoryIndex] = wheelIndex
        categoryIndex = index
        wheelIndex = wheelPositions[index].coerceIn(0, (currentList.size - 1).coerceAtLeast(0))
    }

    fun onWheelIndexChanged(index: Int) {
        wheelIndex = index.coerceIn(0, (currentList.size - 1).coerceAtLeast(0))
    }

    /** Light tick as a name clicks into the centre of the wheel. */
    fun wheelTick() {
        if (settings.hapticsOn) haptics.tick()
    }

    fun openDetail(technique: Technique) {
        if (screen != Screen.WHEEL || arriving()) return
        selected = technique
        safetyCheckVisible = false
        navigate(Screen.DETAIL)
    }

    fun openAbout() {
        if (screen != Screen.WHEEL || arriving()) return
        navigate(Screen.ABOUT)
    }

    fun setSessionMinutes(minutes: Int) {
        if (screen != Screen.DETAIL || safetyCheckVisible || arriving()) return
        if (minutes != settings.sessionMinutes && settings.hapticsOn) haptics.click()
        settings.updateSessionMinutes(minutes)
    }

    /** BEGIN on the detail page: strong practices get the safety check first. */
    fun begin() {
        if (screen != Screen.DETAIL || safetyCheckVisible || arriving()) return
        val t = selected ?: return
        if (t.needsSafetyCheck) {
            safetyCheckVisible = true
            safetyShownAt = SystemClock.uptimeMillis()
        } else {
            startSession()
        }
    }

    fun dismissSafetyCheck() {
        safetyCheckVisible = false
    }

    fun confirmSafetyCheck() {
        if (screen != Screen.DETAIL || !safetyCheckVisible ||
            SystemClock.uptimeMillis() - safetyShownAt < SAFETY_GUARD_MS
        ) return
        safetyCheckVisible = false
        startSession()
    }

    private fun startSession() {
        val t = selected ?: return
        session = BreathSession(t, settings.sessionMinutes)
        sessionTick++
        navigate(Screen.PLAYER)
    }

    /** Called once per display frame while the player is on screen. */
    fun tickSession(dtSeconds: Float) {
        val s = session ?: return
        if (screen != Screen.PLAYER || !s.running) return // paused or finished: nothing moves
        val cue = s.advance(dtSeconds)
        if (cue != null) fireCue(cue)
        sessionTick++
    }

    fun togglePause() {
        if (screen != Screen.PLAYER || arriving()) return
        val s = session ?: return
        stopCues()
        s.togglePause()
        if (settings.hapticsOn) haptics.click()
        sessionTick++
    }

    fun restartSession() {
        if (screen != Screen.PLAYER || arriving()) return
        val s = session ?: return
        stopCues()
        s.restart()
        if (settings.hapticsOn) haptics.click()
        sessionTick++
    }

    /** One switch in the player for both sound and vibration. */
    fun toggleCues() {
        if (screen != Screen.PLAYER || arriving()) return
        val on = !cuesOn
        settings.updateSound(on)
        settings.updateHaptics(on)
        if (on) haptics.click() else stopCues()
    }

    fun setSound(on: Boolean) {
        settings.updateSound(on)
        if (on) sound.play(Cue.HOLD) else sound.stop()
    }

    fun setHaptics(on: Boolean) {
        settings.updateHaptics(on)
        if (on) haptics.click() else haptics.cancel()
    }

    fun setIntro(on: Boolean) {
        settings.updateIntro(on)
        if (settings.hapticsOn) haptics.click()
    }

    /** The app went to the background: never keep breathing at someone who has left. */
    fun onAppBackgrounded() {
        val s = session
        if (s != null && screen == Screen.PLAYER) {
            s.pause()
            sessionTick++
        }
        stopCues()
    }

    /** System back. Returns true if it was handled inside the app. */
    fun back(): Boolean = when (screen) {
        Screen.PLAYER -> {
            session?.pause()
            stopCues()
            sessionTick++
            navigate(Screen.DETAIL)
            true
        }
        Screen.DETAIL -> {
            if (safetyCheckVisible) safetyCheckVisible = false else navigate(Screen.WHEEL)
            true
        }
        Screen.ABOUT -> {
            navigate(Screen.WHEEL)
            true
        }
        Screen.INTRO -> {
            navigate(Screen.WHEEL)
            true
        }
        Screen.WHEEL -> false
    }

    private fun stopCues() {
        sound.stop()
        haptics.cancel()
    }

    private fun fireCue(cue: Cue) {
        if (settings.soundOn) sound.play(cue)
        if (settings.hapticsOn) haptics.play(cue)
    }

    override fun onCleared() {
        haptics.cancel()
        sound.release()
    }

    private companion object {
        /** A little longer than the slowest screen transition (380 ms). */
        const val NAV_GUARD_MS = 450L

        /** Long enough that only a deliberate tap confirms the safety check. */
        const val SAFETY_GUARD_MS = 600L
    }
}
