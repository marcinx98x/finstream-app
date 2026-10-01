package com.finstream.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.finstream.android.core.viewmodel.ServerConnectionTestResult
import com.finstream.designsystem.components.FinStreamAccentButton
import com.finstream.designsystem.components.HeroPillButton
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings

@Composable
fun ServerConnectionTestRow(
    testResult: ServerConnectionTestResult,
    onTest: () -> Unit,
    modifier: Modifier = Modifier,
    useTvLayout: Boolean = false,
    testFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
) {
    val isTesting = testResult == ServerConnectionTestResult.Testing
    val onTestClick = {
        if (!isTesting) onTest()
    }

    Row(
        modifier = modifier.padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (useTvLayout) {
            HeroPillButton(
                text = S(Strings.StringKey.TEST_CONNECTION),
                onClick = onTestClick,
                focusRequester = testFocusRequester,
                focusPropertiesBlock = {
                    upFocusRequester?.let { up = it }
                    downFocusRequester?.let { down = it }
                },
            )
        } else {
            FinStreamAccentButton(
                text = S(Strings.StringKey.TEST_CONNECTION),
                onClick = onTestClick,
            )
        }

        when (testResult) {
            ServerConnectionTestResult.Idle -> Unit
            ServerConnectionTestResult.Testing -> {
                CircularProgressIndicator(
                    color = FinStreamColors.Accent,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            ServerConnectionTestResult.Success -> {
                Text(
                    text = S(Strings.StringKey.CONNECTION_WORKS),
                    color = FinStreamColors.Success,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            ServerConnectionTestResult.Failed -> {
                Text(
                    text = S(Strings.StringKey.CONNECTION_FAILED),
                    color = FinStreamColors.Error,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}
