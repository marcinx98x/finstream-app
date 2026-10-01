package com.finstream.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.focus.FocusRequester

val LocalTvUiScale = staticCompositionLocalOf { 1f }

@Composable
fun TvUiScaleProvider(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTvUiScale provides 1f, content = content)
}

enum class MainNavTab {
    Home,
    Series,
    Movies,
    MyList,
}

class TvFocusTargets(
    val contentEntry: FocusRequester = FocusRequester(),
    val navHome: FocusRequester = FocusRequester(),
    val navSeries: FocusRequester = FocusRequester(),
    val navMovies: FocusRequester = FocusRequester(),
    val navMyList: FocusRequester = FocusRequester(),
    val navSearch: FocusRequester = FocusRequester(),
    val navProfile: FocusRequester = FocusRequester(),
) {
    /**
     * Set by the visible browse screen. Puts focus back on the row the user is on after the
     * focused tile was disposed (row → split-layout swap, fast D-pad). Returns false when focus
     * must stay nowhere for now (mid release to the top nav, which focuses the tab itself).
     */
    var restoreBrowseFocus: (() -> Boolean)? = null

    /**
     * Set by the visible browse screen. Back inside content: below the top it jumps to the top of
     * the list (hero / first row); at the top it hands focus to the top nav. Returns false when
     * browse does not own focus, so the host applies the nav-level Back.
     */
    var browseBack: (() -> Boolean)? = null

    fun navFor(tab: MainNavTab): FocusRequester = when (tab) {
        MainNavTab.Home -> navHome
        MainNavTab.Series -> navSeries
        MainNavTab.Movies -> navMovies
        MainNavTab.MyList -> navMyList
    }
}
