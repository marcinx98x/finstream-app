package com.finstream.tv.ui



import androidx.compose.foundation.background

import androidx.compose.foundation.border

import androidx.compose.foundation.interaction.MutableInteractionSource

import androidx.compose.foundation.interaction.collectIsFocusedAsState

import androidx.compose.foundation.layout.Box

import androidx.compose.foundation.layout.Column

import androidx.compose.foundation.layout.Row

import androidx.compose.foundation.layout.fillMaxWidth

import androidx.compose.foundation.layout.height

import androidx.compose.foundation.layout.size

import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.automirrored.filled.Backspace

import androidx.compose.material.icons.filled.SpaceBar

import androidx.compose.material3.Icon

import androidx.compose.material3.Text

import androidx.compose.runtime.Composable

import androidx.compose.runtime.getValue

import androidx.compose.runtime.remember

import androidx.compose.ui.Alignment

import androidx.compose.ui.Modifier

import androidx.compose.ui.focus.FocusRequester

import androidx.compose.ui.focus.focusProperties

import androidx.compose.ui.focus.focusRequester

import androidx.compose.ui.graphics.Color

import androidx.compose.ui.input.key.Key

import androidx.compose.ui.input.key.KeyEventType

import androidx.compose.ui.input.key.key

import androidx.compose.ui.input.key.onPreviewKeyEvent

import androidx.compose.ui.input.key.type

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.unit.dp

import androidx.compose.ui.unit.sp

import com.finstream.designsystem.components.focusableClickable

import com.finstream.designsystem.theme.FinStreamColors


private val SearchKeyHeight = 24.dp

private val SearchKeyIconSize = 12.dp

private val SearchKeyFontSize = 14.sp

private val SearchGridBorderWidth = 0.5.dp



sealed interface SearchKeyboardKey {

    data object Space : SearchKeyboardKey

    data object Backspace : SearchKeyboardKey

    data class Character(val value: Char) : SearchKeyboardKey

}



private val searchKeyboardRows: List<List<SearchKeyboardKey>> = listOf(

    listOf(

        SearchKeyboardKey.Space,

        SearchKeyboardKey.Backspace,

    ),

    ('a'..'f').map { SearchKeyboardKey.Character(it) },

    ('g'..'l').map { SearchKeyboardKey.Character(it) },

    ('m'..'r').map { SearchKeyboardKey.Character(it) },

    ('s'..'x').map { SearchKeyboardKey.Character(it) },

    listOf('y', 'z', '1', '2', '3', '4').map { SearchKeyboardKey.Character(it) },

    listOf('5', '6', '7', '8', '9', '0').map { SearchKeyboardKey.Character(it) },

)



@Composable

fun FinStreamTvSearchKeyboard(

    onKeyPress: (SearchKeyboardKey) -> Unit,

    modifier: Modifier = Modifier,

    firstKeyFocusRequester: FocusRequester,

    keyboardBottomFocusRequester: FocusRequester,

    navFocusRequester: FocusRequester? = null,

    firstSidebarFocusRequester: FocusRequester? = null,

    firstResultFocusRequester: FocusRequester? = null,

    hasResults: Boolean = false,

    onEnterResultsFromRight: (() -> Unit)? = null,

    onClaimTopNav: () -> Unit = {},

) {

    val gridBorderColor = FinStreamColors.TextSecondary.copy(alpha = 0.35f)



    Column(

        modifier = modifier

            .fillMaxWidth()

            .border(SearchGridBorderWidth, gridBorderColor)

            .background(FinStreamColors.SurfaceElevated),

    ) {

        searchKeyboardRows.forEachIndexed { rowIndex, row ->

            if (rowIndex == 0) {

                SearchKeyboardWideRow(

                    keys = row,

                    onKeyPress = onKeyPress,

                    gridBorderColor = gridBorderColor,

                    spaceFocusRequester = firstKeyFocusRequester,

                    navFocusRequester = navFocusRequester,

                    onClaimTopNav = onClaimTopNav,

                )

            } else {

                val isBottomRow = rowIndex == searchKeyboardRows.lastIndex

                SearchKeyboardCharacterRow(

                    keys = row,

                    onKeyPress = onKeyPress,

                    gridBorderColor = gridBorderColor,

                    navFocusRequester = navFocusRequester,

                    bottomRowFocusRequester = if (isBottomRow) keyboardBottomFocusRequester else null,

                    bottomRowDownTarget = if (isBottomRow) firstSidebarFocusRequester else null,

                    enterResultsOnRight = isBottomRow && hasResults,

                    onEnterResultsFromRight = onEnterResultsFromRight,

                    firstResultFocusRequester = firstResultFocusRequester,

                )

            }

        }

    }

}



@Composable

private fun SearchKeyboardWideRow(

    keys: List<SearchKeyboardKey>,

    onKeyPress: (SearchKeyboardKey) -> Unit,

    gridBorderColor: Color,

    spaceFocusRequester: FocusRequester,

    navFocusRequester: FocusRequester? = null,

    onClaimTopNav: () -> Unit = {},

) {

    Row(modifier = Modifier.fillMaxWidth()) {

        keys.forEachIndexed { index, key ->

            SearchKeyboardKeyCell(

                key = key,

                onClick = { onKeyPress(key) },

                modifier = Modifier.weight(1f),

                gridBorderColor = gridBorderColor,

                focusRequester = if (index == 0) spaceFocusRequester else null,

                navFocusRequester = navFocusRequester,

                interceptUpToNav = true,

                onClaimTopNav = onClaimTopNav,

            )

        }

    }

}



@Composable

private fun SearchKeyboardCharacterRow(

    keys: List<SearchKeyboardKey>,

    onKeyPress: (SearchKeyboardKey) -> Unit,

    gridBorderColor: Color,

    navFocusRequester: FocusRequester? = null,

    bottomRowFocusRequester: FocusRequester? = null,

    bottomRowDownTarget: FocusRequester? = null,

    enterResultsOnRight: Boolean = false,

    onEnterResultsFromRight: (() -> Unit)? = null,

    firstResultFocusRequester: FocusRequester? = null,

) {

    Row(modifier = Modifier.fillMaxWidth()) {

        keys.forEachIndexed { index, key ->

            val isBottomAnchor = bottomRowFocusRequester != null && index == 0

            val isLastKey = index == keys.lastIndex

            SearchKeyboardKeyCell(

                key = key,

                onClick = { onKeyPress(key) },

                modifier = Modifier.weight(1f),

                gridBorderColor = gridBorderColor,

                focusRequester = if (isBottomAnchor) bottomRowFocusRequester else null,

                navFocusRequester = navFocusRequester,

                enterResultsOnRight = isLastKey && enterResultsOnRight,

                onEnterResultsFromRight = onEnterResultsFromRight,

                firstResultFocusRequester = firstResultFocusRequester,

                focusPropertiesBlock = if (bottomRowDownTarget != null) {

                    { down = bottomRowDownTarget }

                } else {

                    null

                },

            )

        }

    }

}



@Composable

private fun SearchKeyboardKeyCell(

    key: SearchKeyboardKey,

    onClick: () -> Unit,

    gridBorderColor: Color,

    modifier: Modifier = Modifier,

    focusRequester: FocusRequester? = null,

    navFocusRequester: FocusRequester? = null,

    interceptUpToNav: Boolean = false,

    enterResultsOnRight: Boolean = false,

    onEnterResultsFromRight: (() -> Unit)? = null,

    firstResultFocusRequester: FocusRequester? = null,

    focusPropertiesBlock: (androidx.compose.ui.focus.FocusProperties.() -> Unit)? = null,

    onClaimTopNav: () -> Unit = {},

) {

    val interactionSource = remember { MutableInteractionSource() }

    val isFocused by interactionSource.collectIsFocusedAsState()

    val backgroundColor = if (isFocused) Color.White else Color.Transparent

    val contentColor = if (isFocused) Color.Black else FinStreamColors.TextPrimary



    Box(

        modifier = modifier

            .height(SearchKeyHeight)

            .border(SearchGridBorderWidth, gridBorderColor)

            .background(backgroundColor)

            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)

            .then(

                if (focusPropertiesBlock != null) {

                    Modifier.focusProperties(focusPropertiesBlock)

                } else {

                    Modifier

                },

            )

            .then(

                if (interceptUpToNav && navFocusRequester != null) {

                    Modifier.focusProperties {

                        up = navFocusRequester

                    }

                } else {

                    Modifier

                },

            )

            .onPreviewKeyEvent { event ->

                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false

                when (event.key) {

                    Key.DirectionUp -> {

                        if (!interceptUpToNav || navFocusRequester == null) return@onPreviewKeyEvent false

                        onClaimTopNav()
                        runCatching { navFocusRequester.requestFocus() }

                        true

                    }

                    Key.DirectionRight -> {

                        if (enterResultsOnRight && firstResultFocusRequester != null) {

                            onEnterResultsFromRight?.invoke()

                            runCatching { firstResultFocusRequester.requestFocus() }

                            true

                        } else {

                            false

                        }

                    }

                    else -> false

                }

            }

            .focusableClickable(onClick = onClick, interactionSource = interactionSource),

        contentAlignment = Alignment.Center,

    ) {

        when (key) {

            SearchKeyboardKey.Space -> Icon(

                imageVector = Icons.Default.SpaceBar,

                contentDescription = null,

                tint = contentColor,

                modifier = Modifier.size(SearchKeyIconSize),

            )

            SearchKeyboardKey.Backspace -> Icon(

                imageVector = Icons.AutoMirrored.Filled.Backspace,

                contentDescription = null,

                tint = contentColor,

                modifier = Modifier.size(SearchKeyIconSize),

            )

            is SearchKeyboardKey.Character -> Text(

                text = key.value.toString(),

                color = contentColor,

                fontSize = SearchKeyFontSize,

                fontWeight = FontWeight.Medium,

            )

        }

    }

}


