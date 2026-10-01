package com.finstream.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.finstream.designsystem.theme.FinStreamDimens

@Composable
fun statusBarTopPadding(): Dp =
    WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

@Composable
fun navigationBarBottomPadding(): Dp =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

@Composable
fun Modifier.phoneStatusBarsPadding(): Modifier = statusBarsPadding()

@Composable
fun Modifier.phoneNavigationBarsPadding(): Modifier = navigationBarsPadding()

@Composable
fun Modifier.phoneSystemBarsPadding(): Modifier =
    statusBarsPadding().navigationBarsPadding()

@Composable
fun lazyBottomContentPadding(extra: Dp = FinStreamDimens.ScreenPadding): PaddingValues =
    PaddingValues(bottom = navigationBarBottomPadding() + extra)
