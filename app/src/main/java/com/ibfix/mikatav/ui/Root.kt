package com.ibfix.mikatav.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.ibfix.mikatav.ui.theme.Mk
import com.ibfix.mikatav.ui.components.GlowBackground
import com.ibfix.mikatav.ui.screens.DetectionScreen
import com.ibfix.mikatav.ui.screens.HomeScreen
import com.ibfix.mikatav.ui.screens.OnboardingScreen
import com.ibfix.mikatav.ui.screens.SettingsScreen

@Composable
fun AppRoot(state: AppState) {
    GlowBackground {
        AnimatedContent(
            targetState = state.screen,
            transitionSpec = {
                val forward = targetState.ordinal > initialState.ordinal
                // RTL: moving forward slides the new screen in from the left.
                val dir = if (forward) -1 else 1
                (slideInHorizontally(tween(380)) { it / 4 * dir } + fadeIn(tween(320))) togetherWith
                    (slideOutHorizontally(tween(380)) { -it / 4 * dir } + fadeOut(tween(220)))
            },
            label = "screen",
        ) { s ->
            when (s) {
                Screen.ONBOARDING -> OnboardingScreen(state)
                Screen.HOME -> HomeScreen(state)
                Screen.SETTINGS -> SettingsScreen(state)
                Screen.DETECTION -> DetectionScreen(state)
            }
        }
        // Scrim so scrolled content doesn't collide with the status bar icons.
        Box(
            Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars)
                .background(Brush.verticalGradient(listOf(Mk.Bg.copy(alpha = 0.8f), Mk.Bg.copy(alpha = 0.45f))))
        )
    }
    BackHandler(enabled = state.screen == Screen.SETTINGS || state.screen == Screen.DETECTION) { state.screen = Screen.HOME }
}
