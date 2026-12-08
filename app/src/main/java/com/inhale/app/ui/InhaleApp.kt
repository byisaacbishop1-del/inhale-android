package com.inhale.app.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.inhale.app.AppViewModel
import com.inhale.app.Screen
import com.inhale.app.data.Categories
import com.inhale.app.engine.BreathSession
import com.inhale.app.ui.about.AboutScreen
import com.inhale.app.ui.detail.DetailScreen
import com.inhale.app.ui.intro.IntroScreen
import com.inhale.app.ui.player.PlayerScreen
import com.inhale.app.ui.theme.InhaleColors
import com.inhale.app.ui.wheel.WheelScreen
import kotlinx.coroutines.isActive

private val EaseOutSoft = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)

@Composable
fun InhaleApp(vm: AppViewModel) {
    val screen = vm.screen

    val activity = LocalContext.current as? Activity

    BackHandler(enabled = screen != Screen.WHEEL) { vm.back() }

    // Leaving the app pauses a session: nobody should be breathed at while they're away. A rotation,
    // theme or font change also stops the activity for a moment, and that must not pause anything.
    // The owner is passed in on purpose: lifecycle 2.8.2 looks up Compose UI 1.6's owner by reflection,
    // which code shrinking can break in release builds.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP, lifecycleOwner = LocalLifecycleOwner.current) {
        if (activity?.isChangingConfigurations != true) vm.onAppBackgrounded()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(InhaleColors.Ink)
    ) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = { screenTransition(vm.reduceMotion) },
            label = "screen",
        ) { target ->
            when (target) {
                Screen.INTRO -> IntroScreen(onFinished = vm::finishIntro)

                Screen.WHEEL -> WheelScreen(
                    category = vm.currentCategory,
                    categoryIndex = vm.categoryIndex,
                    categoryCount = Categories.withAll.size,
                    techniques = vm.currentList,
                    centredIndex = vm.wheelIndex,
                    onCentredIndexChange = vm::onWheelIndexChanged,
                    onStepCategory = vm::stepCategory,
                    onOpen = vm::openDetail,
                    onAbout = vm::openAbout,
                    onTick = vm::wheelTick,
                    reduceMotion = vm.reduceMotion,
                )

                Screen.ABOUT -> AboutScreen(
                    soundOn = vm.settings.soundOn,
                    hapticsOn = vm.settings.hapticsOn,
                    introOn = vm.settings.introOn,
                    onSound = vm::setSound,
                    onHaptics = vm::setHaptics,
                    onIntro = vm::setIntro,
                    onBack = { vm.back() },
                )

                Screen.DETAIL -> {
                    val technique = vm.selected
                    if (technique != null) {
                        DetailScreen(
                            technique = technique,
                            sessionMinutes = vm.settings.sessionMinutes,
                            onSessionMinutes = vm::setSessionMinutes,
                            safetyCheckVisible = vm.safetyCheckVisible,
                            onBack = { vm.back() },
                            onBegin = vm::begin,
                            onConfirmSafety = vm::confirmSafetyCheck,
                            onDismissSafety = vm::dismissSafetyCheck,
                        )
                    }
                }

                Screen.PLAYER -> {
                    val session = vm.session
                    if (session != null) PlayerHost(vm, session)
                }
            }
        }
    }
}

/**
 * Drives the session clock from the display's frames while the session runs, and keeps the screen
 * awake only while breathing: a paused or finished session lets the phone sleep as usual.
 */
@Composable
private fun PlayerHost(vm: AppViewModel, session: BreathSession) {
    // Reading the tick redraws this host whenever the session changes, so [running] is always current.
    val tick = vm.sessionTick
    val running = session.running

    val view = LocalView.current
    DisposableEffect(view, running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(session, running) {
        if (!running) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (isActive) {
            withFrameNanos { now ->
                vm.tickSession((now - last) / 1_000_000_000f)
                last = now
            }
        }
    }

    PlayerScreen(
        session = session,
        tick = tick,
        cuesOn = vm.cuesOn,
        reduceMotion = vm.reduceMotion,
        onBack = { vm.back() },
        onTogglePause = vm::togglePause,
        onRestart = vm::restartSession,
        onToggleCues = vm::toggleCues,
    )
}

private fun AnimatedContentTransitionScope<Screen>.screenTransition(reduceMotion: Boolean): ContentTransform {
    if (reduceMotion) {
        return fadeIn(tween(120)) togetherWith fadeOut(tween(120))
    }
    if (initialState == Screen.INTRO) {
        return fadeIn(tween(700, easing = EaseOutSoft)) togetherWith fadeOut(tween(500))
    }
    val forward = targetState.ordinal > initialState.ordinal
    return if (forward) {
        (fadeIn(tween(380, easing = EaseOutSoft)) +
            slideInVertically(tween(380, easing = EaseOutSoft)) { it / 28 }) togetherWith
            fadeOut(tween(200))
    } else {
        fadeIn(tween(320, delayMillis = 60)) togetherWith
            (fadeOut(tween(240)) + slideOutVertically(tween(240)) { it / 28 })
    }
}
