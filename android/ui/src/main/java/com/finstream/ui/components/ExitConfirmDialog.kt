package com.finstream.ui.components

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finstream.designsystem.components.HeroPillButton
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings

@Composable
fun ExitConfirmDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    requestFocusOnShow: Boolean = true,
) {
    if (!visible) return

    val context = LocalContext.current
    val cancelFocusRequester = remember { FocusRequester() }
    val exitFocusRequester = remember { FocusRequester() }

    BackHandler(onBack = onDismiss)

    if (requestFocusOnShow) {
        LaunchedEffect(Unit) {
            runCatching { cancelFocusRequester.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .width(420.dp)
                .clip(RoundedCornerShape(FinStreamDimens.CornerMedium))
                .background(FinStreamColors.SurfaceElevated)
                .padding(horizontal = 32.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = S(Strings.StringKey.EXIT_APP_TITLE),
                color = FinStreamColors.TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = S(Strings.StringKey.EXIT_APP_MESSAGE),
                color = FinStreamColors.TextSecondary,
                fontSize = 16.sp,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                HeroPillButton(
                    text = S(Strings.StringKey.CANCEL),
                    onClick = onDismiss,
                    focusRequester = cancelFocusRequester,
                    onNavigateNext = {
                        runCatching { exitFocusRequester.requestFocus() }
                        true
                    },
                )
                Spacer(modifier = Modifier.width(16.dp))
                HeroPillButton(
                    text = S(Strings.StringKey.EXIT_APP_CONFIRM),
                    onClick = {
                        (context as? Activity)?.finish()
                    },
                    focusRequester = exitFocusRequester,
                    onNavigatePrevious = {
                        runCatching { cancelFocusRequester.requestFocus() }
                        true
                    },
                )
            }
        }
    }
}
