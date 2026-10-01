package com.finstream.designsystem.components



import androidx.compose.foundation.clickable

import androidx.compose.foundation.focusable

import androidx.compose.foundation.interaction.MutableInteractionSource

import androidx.compose.runtime.Composable

import androidx.compose.runtime.getValue

import androidx.compose.runtime.mutableStateOf

import androidx.compose.runtime.remember

import androidx.compose.runtime.setValue

import androidx.compose.ui.Modifier

import androidx.compose.ui.composed

import androidx.compose.ui.focus.FocusRequester

import androidx.compose.ui.focus.onFocusChanged

import androidx.compose.ui.input.key.Key

import androidx.compose.ui.input.key.KeyEventType

import androidx.compose.ui.input.key.key

import androidx.compose.ui.input.key.onKeyEvent

import androidx.compose.ui.input.key.type



fun Modifier.dpadActivate(onClick: () -> Unit): Modifier = composed {

    onKeyEvent { event ->

        if (event.type == KeyEventType.KeyUp &&

            (event.key == Key.Enter || event.key == Key.DirectionCenter || event.key == Key.NumPadEnter)

        ) {

            onClick()

            true

        } else {

            false

        }

    }

}



fun Modifier.focusableClickable(

    onClick: () -> Unit,

    interactionSource: MutableInteractionSource? = null,

    onFocusChanged: ((Boolean) -> Unit)? = null,

): Modifier = composed {

    val source = interactionSource ?: remember { MutableInteractionSource() }

    var activatedByKey by remember { mutableStateOf(false) }

    this

        .onFocusChanged { focusState ->

            onFocusChanged?.invoke(focusState.isFocused)

        }

        .focusable(interactionSource = source)

        .onKeyEvent { event ->

            if (event.type == KeyEventType.KeyUp &&

                (event.key == Key.Enter || event.key == Key.DirectionCenter || event.key == Key.NumPadEnter)

            ) {

                activatedByKey = true

                onClick()

                true

            } else {

                false

            }

        }

        .clickable(

            interactionSource = source,

            indication = null,

            onClick = {

                if (!activatedByKey) {

                    onClick()

                }

                activatedByKey = false

            },

        )

}



fun Modifier.focusableSelectThenOpenClickable(

    onClick: () -> Unit,

    interactionSource: MutableInteractionSource? = null,

    onFocusChanged: ((Boolean) -> Unit)? = null,

    useTouchSelectThenOpen: Boolean = false,

    focusRequester: FocusRequester? = null,

): Modifier = composed {

    val source = interactionSource ?: remember { MutableInteractionSource() }

    var activatedByKey by remember { mutableStateOf(false) }

    var touchPendingOpen by remember { mutableStateOf(false) }

    this

        .onFocusChanged { focusState ->

            onFocusChanged?.invoke(focusState.isFocused)

            if (!focusState.isFocused) {

                touchPendingOpen = false

            }

        }

        .focusable(interactionSource = source)

        .onKeyEvent { event ->

            if (event.type == KeyEventType.KeyUp &&

                (event.key == Key.Enter || event.key == Key.DirectionCenter || event.key == Key.NumPadEnter)

            ) {

                activatedByKey = true

                onClick()

                true

            } else {

                false

            }

        }

        .clickable(

            interactionSource = source,

            indication = null,

            onClick = {

                if (activatedByKey) {

                    activatedByKey = false

                    return@clickable

                }

                if (useTouchSelectThenOpen) {

                    if (touchPendingOpen) {

                        onClick()

                        touchPendingOpen = false

                    } else {

                        touchPendingOpen = true

                        focusRequester?.let { runCatching { it.requestFocus() } }

                    }

                } else {

                    onClick()

                }

            },

        )

}



class TvFocusState internal constructor() {

    var isFocused by mutableStateOf(false)

    val interactionSource = MutableInteractionSource()

}



@Composable

fun rememberTvFocusState(): TvFocusState = remember { TvFocusState() }


