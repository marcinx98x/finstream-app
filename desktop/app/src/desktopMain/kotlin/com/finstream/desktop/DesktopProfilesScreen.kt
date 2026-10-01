package com.finstream.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage
import com.finstream.designsystem.components.FinStreamAccentButton
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.repository.AuthRepository
import com.finstream.shared.session.SavedProfile
import kotlinx.coroutines.launch
import org.koin.java.KoinJavaComponent.getKoin

private val ProfileColors = listOf(
    Color(0xFF1E90FF),
    Color(0xFFE5A01D),
    Color(0xFF2E8B57),
    Color(0xFFC44569),
    Color(0xFF6C5CE7),
)

@Composable
fun DesktopProfilesScreen(
    onProfileSelected: () -> Unit,
    onSignOut: () -> Unit,
) {
    val authRepository = remember { getKoin().get<AuthRepository>() }
    val scope = rememberCoroutineScope()
    var profiles by remember { mutableStateOf<List<SavedProfile>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isSwitching by remember { mutableStateOf(false) }
    var manageMode by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            isLoading = true
            runCatching { authRepository.getSavedProfilesForCurrentServer() }
                .onSuccess { profiles = it }
                .onFailure { error = it.message }
            isLoading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FinStreamColors.Background),
    ) {
        Text(
            text = S(Strings.StringKey.APP_NAME),
            color = FinStreamColors.Accent,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(28.dp),
        )

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = S(Strings.StringKey.WHO_IS_WATCHING),
                color = FinStreamColors.TextPrimary,
                style = MaterialTheme.typography.displaySmall,
            )
            Spacer(Modifier.height(40.dp))
            if (isLoading && profiles.isEmpty()) {
                CircularProgressIndicator(color = FinStreamColors.Accent)
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    profiles.forEachIndexed { index, profile ->
                        ProfileAvatar(
                            name = profile.userName,
                            imageUrl = authRepository.profileImageUrl(profile),
                            color = ProfileColors[index % ProfileColors.size],
                            manageMode = manageMode,
                            enabled = !isSwitching,
                            onClick = {
                                if (manageMode) {
                                    scope.launch {
                                        runCatching {
                                            authRepository.removeSavedProfile(profile.userId)
                                        }
                                        refresh()
                                    }
                                } else {
                                    isSwitching = true
                                    scope.launch {
                                        runCatching { authRepository.switchProfile(profile) }
                                            .onSuccess { onProfileSelected() }
                                            .onFailure { error = it.message }
                                        isSwitching = false
                                    }
                                }
                            },
                        )
                    }
                    if (profiles.size < 5) {
                        AddProfileAvatar(
                            onClick = { showAddDialog = true },
                        )
                    }
                }
            }
            error?.let {
                Spacer(Modifier.height(16.dp))
                Text(it, color = FinStreamColors.Accent)
            }
            Spacer(Modifier.height(48.dp))
            Box(
                modifier = Modifier
                    .border(1.dp, FinStreamColors.TextSecondary.copy(alpha = 0.5f), RoundedCornerShape(2.dp))
                    .clickable { manageMode = !manageMode }
                    .padding(horizontal = 28.dp, vertical = 10.dp),
            ) {
                Text(
                    text = S(Strings.StringKey.MANAGE_PROFILES),
                    color = FinStreamColors.TextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = S(Strings.StringKey.SIGN_OUT),
                color = FinStreamColors.TextSecondary,
                modifier = Modifier.clickable(onClick = onSignOut),
            )
        }
    }

    if (showAddDialog) {
        AddProfileDialog(
            onDismiss = { showAddDialog = false },
            onAdded = {
                showAddDialog = false
                refresh()
            },
        )
    }
}

@Composable
private fun ProfileAvatar(
    name: String,
    imageUrl: String?,
    color: Color,
    manageMode: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(120.dp)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(110.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(color)
                .then(
                    if (manageMode) Modifier.border(2.dp, FinStreamColors.Accent, RoundedCornerShape(6.dp))
                    else Modifier,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (imageUrl != null) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = name.take(1).uppercase(),
                    color = Color.White,
                    style = MaterialTheme.typography.headlineLarge,
                )
            }
            if (manageMode) {
                Text(
                    text = "✎",
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = name,
            color = FinStreamColors.TextPrimary,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun AddProfileAvatar(onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(120.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(110.dp)
                .clip(CircleShape)
                .background(FinStreamColors.Surface),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "+",
                color = FinStreamColors.TextSecondary,
                style = MaterialTheme.typography.displaySmall,
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = S(Strings.StringKey.ADD_PROFILE),
            color = FinStreamColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AddProfileDialog(
    onDismiss: () -> Unit,
    onAdded: () -> Unit,
) {
    val authRepository = remember { getKoin().get<AuthRepository>() }
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(360.dp)
                .background(FinStreamColors.Surface, RoundedCornerShape(8.dp))
                .padding(24.dp),
        ) {
            Text(
                S(Strings.StringKey.ADD_PROFILE),
                color = FinStreamColors.TextPrimary,
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text(S(Strings.StringKey.USERNAME)) },
                modifier = Modifier.width(312.dp),
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(S(Strings.StringKey.PASSWORD)) },
                modifier = Modifier.width(312.dp),
            )
            error?.let { Text(it, color = FinStreamColors.Accent) }
            Spacer(Modifier.height(16.dp))
            FinStreamAccentButton(
                text = S(Strings.StringKey.LOGIN),
                onClick = {
                    loading = true
                    scope.launch {
                        runCatching { authRepository.loginOnSavedServer(username, password) }
                            .onSuccess { onAdded() }
                            .onFailure { error = it.message }
                        loading = false
                    }
                },
            )
            if (loading) {
                Spacer(Modifier.height(8.dp))
                CircularProgressIndicator(color = FinStreamColors.Accent)
            }
        }
    }
}
