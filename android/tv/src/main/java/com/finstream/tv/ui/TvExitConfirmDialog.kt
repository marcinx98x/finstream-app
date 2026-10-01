package com.finstream.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.finstream.ui.components.ExitConfirmDialog

@Composable
fun TvExitConfirmDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ExitConfirmDialog(
        visible = visible,
        onDismiss = onDismiss,
        modifier = modifier,
        requestFocusOnShow = true,
    )
}
