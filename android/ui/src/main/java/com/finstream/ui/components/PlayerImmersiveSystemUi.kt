package com.finstream.ui.components

import android.app.Activity
import android.view.ViewTreeObserver
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

private val PlayerImmersiveBars =
    WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars()

fun Activity.applyPlayerImmersiveSystemUi() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    WindowInsetsControllerCompat(window, window.decorView).apply {
        hide(PlayerImmersiveBars)
        systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        isAppearanceLightStatusBars = false
        isAppearanceLightNavigationBars = false
    }
}

fun Activity.setPlayerSystemBarsVisible(statusBarVisible: Boolean) {
    WindowInsetsControllerCompat(window, window.decorView).apply {
        systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (statusBarVisible) {
            hide(WindowInsetsCompat.Type.navigationBars())
            show(WindowInsetsCompat.Type.statusBars())
        } else {
            hide(PlayerImmersiveBars)
        }
    }
}

fun Activity.restoreDefaultSystemUi() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    WindowInsetsControllerCompat(window, window.decorView).apply {
        show(WindowInsetsCompat.Type.systemBars())
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
    }
}

@Composable
fun PlayerImmersiveSystemUiEffect(statusBarVisible: Boolean) {
    val view = LocalView.current
    val activity = view.context as? Activity ?: return
    val statusBarVisibleState = rememberUpdatedState(statusBarVisible)

    DisposableEffect(activity) {
        activity.applyPlayerImmersiveSystemUi()
        val decorView = activity.window.decorView
        // After the notification shade / status bar is dismissed, re-apply hide so OEMs
        // that ignore transient auto-hide do not leave bars stuck for the session.
        val focusListener = ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            if (hasFocus && !statusBarVisibleState.value) {
                activity.setPlayerSystemBarsVisible(statusBarVisible = false)
            }
        }
        decorView.viewTreeObserver.addOnWindowFocusChangeListener(focusListener)
        onDispose {
            val observer = decorView.viewTreeObserver
            if (observer.isAlive) {
                observer.removeOnWindowFocusChangeListener(focusListener)
            }
            activity.restoreDefaultSystemUi()
        }
    }

    SideEffect {
        activity.setPlayerSystemBarsVisible(statusBarVisible)
    }
}
