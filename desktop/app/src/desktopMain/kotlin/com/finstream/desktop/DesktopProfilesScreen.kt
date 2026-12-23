package com.finstream.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    Color(0xFF2F80ED),
    Color(0xFFE6B325),
    Color(0xFF3DDC84),
    Color(0xFFE85D75),
    Color(0xFF7B6CF6),
)

private val ProfileTileSize = 148.dp
private val ProfileTileCorner = RoundedCornerShape(4.dp)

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
            .background(Color.Black),
    ) {
        Text(
            text = S(Strings.StringKey.APP_NAME),
            color = FinStreamColors.Accent,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 36.dp, top = 28.dp),
        )

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = S(Strings.StringKey.WHO_IS_WATCHING),
                color = Color.White,
                fontSize = 52.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(36.dp))
            if (isLoading && profiles.isEmpty()) {
                CircularProgressIndicator(color = FinStreamColors.Accent)
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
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
            Spacer(Modifier.height(44.dp))
            Box(
                modifier = Modifier
                    .border(1.dp, Color(0xFF808080), RoundedCornerShape(2.dp))
                    .clickable { manageMode = !manageMode }
                    .padding(horizontal = 26.dp, vertical = 8.dp),
            ) {
                Text(
                    text = S(Strings.StringKey.MANAGE_PROFILES),
                    color = Color(0xFF808080),
                    fontSize = 16.sp,
                    letterSpacing = 1.2.sp,
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = S(Strings.StringKey.SIGN_OUT),
                color = FinStreamColors.TextMuted,
                fontSize = 13.sp,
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
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(ProfileTileSize)
            .hoverable(interaction)
            .clickable(enabled = enabled, interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(ProfileTileSize)
                .clip(ProfileTileCorner)
                .background(color)
                .then(
                    when {
                        manageMode -> Modifier.border(3.dp, FinStreamColors.Accent, ProfileTileCorner)
                        hovered -> Modifier.border(3.dp, Color.White, ProfileTileCorner)
                        else -> Modifier
                    },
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
                SmileFaceAvatar(modifier = Modifier.fillMaxSize())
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
            color = if (hovered) Color.White else Color(0xFF808080),
            fontSize = 16.sp,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun SmileFaceAvatar(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val eyeRadius = size.minDimension * 0.055f
        val eyeY = size.height * 0.38f
        drawCircle(Color.White, eyeRadius, Offset(size.width * 0.34f, eyeY))
        drawCircle(Color.White, eyeRadius, Offset(size.width * 0.66f, eyeY))
        val smileWidth = size.width * 0.42f
        val smileHeight = size.height * 0.22f
        drawArc(
            color = Color.White,
            startAngle = 20f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset((size.width - smileWidth) / 2f, size.height * 0.46f),
            size = Size(smileWidth, smileHeight),
            style = Stroke(width = size.minDimension * 0.045f, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun AddProfileAvatar(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(ProfileTileSize)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(ProfileTileSize),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(if (hovered) Color(0xFF4A4A4A) else Color(0xFF2A2A2A))
                    .then(
                        if (hovered) Modifier.border(2.dp, Color.White, CircleShape) else Modifier,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+",
                    color = if (hovered) Color.White else Color(0xFFB3B3B3),
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Light,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = S(Strings.StringKey.ADD_PROFILE),
            color = if (hovered) Color.White else Color(0xFF808080),
            fontSize = 16.sp,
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
