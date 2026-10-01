package com.finstream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import com.finstream.designsystem.components.HeroPillButton
import androidx.compose.ui.unit.dp
import com.finstream.designsystem.components.focusableClickable
import com.finstream.designsystem.theme.FinStreamColors
import com.finstream.designsystem.theme.FinStreamDimens
import com.finstream.shared.i18n.S
import com.finstream.shared.i18n.Strings
import com.finstream.shared.settings.AudioLeveling
import com.finstream.shared.settings.DefaultAudioLanguage
import com.finstream.shared.settings.DefaultSubtitlePreference
import com.finstream.shared.settings.MaxPlaybackResolution
import com.finstream.shared.settings.PlaybackMode
import com.finstream.shared.settings.SCREENSAVER_TIMEOUT_OPTIONS
import com.finstream.shared.settings.VideoEngine

@Composable
fun PlaybackSettingsSection(
    maxResolution: MaxPlaybackResolution,
    playbackMode: PlaybackMode,
    defaultAudioLanguage: DefaultAudioLanguage,
    defaultSubtitlePreference: DefaultSubtitlePreference,
    autoplayNextEpisode: Boolean,
    startupIntroEnabled: Boolean,
    videoEngine: VideoEngine,
    onVideoEngineChange: (VideoEngine) -> Unit,
    audioLeveling: AudioLeveling,
    onAudioLevelingChange: (AudioLeveling) -> Unit,
    decoderBlocklistCount: Int,
    onClearDecoderBlocklist: () -> Unit,
    onMaxResolutionChange: (MaxPlaybackResolution) -> Unit,
    onPlaybackModeChange: (PlaybackMode) -> Unit,
    onDefaultAudioLanguageChange: (DefaultAudioLanguage) -> Unit,
    onDefaultSubtitlePreferenceChange: (DefaultSubtitlePreference) -> Unit,
    onAutoplayNextEpisodeChange: (Boolean) -> Unit,
    onStartupIntroEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** Refresh-rate switching only makes sense on a TV output, so phones never show the row. */
    showFrameRateMatching: Boolean = false,
    matchFrameRate: Boolean = false,
    onMatchFrameRateChange: (Boolean) -> Unit = {},
    /** The in-app screensaver exists only in the TV app. */
    showScreensaver: Boolean = false,
    screensaverTimeoutMinutes: Int = 0,
    onScreensaverTimeoutChange: (Int) -> Unit = {},
    showHeader: Boolean = true,
    useTvLayout: Boolean = false,
    qualityFocusRequester: FocusRequester? = null,
    modeFocusRequester: FocusRequester? = null,
    audioLanguageFocusRequester: FocusRequester? = null,
    subtitlePrefFocusRequester: FocusRequester? = null,
    autoplayNextEpisodeFocusRequester: FocusRequester? = null,
    startupIntroFocusRequester: FocusRequester? = null,
    audioLevelingFocusRequester: FocusRequester? = null,
    frameRateFocusRequester: FocusRequester? = null,
    screensaverFocusRequester: FocusRequester? = null,
    videoEngineFocusRequester: FocusRequester? = null,
    decoderMemoryFocusRequester: FocusRequester? = null,
    /** Where the D-pad goes below the final row, whichever row that turns out to be. */
    downFocusFromLastRow: FocusRequester? = null,
    upFocusForQuality: FocusRequester? = null,
    downFocusFromQuality: FocusRequester? = null,
    upFocusForMode: FocusRequester? = null,
    downFocusFromMode: FocusRequester? = null,
    upFocusForAudioLanguage: FocusRequester? = null,
    downFocusFromAudioLanguage: FocusRequester? = null,
    upFocusForSubtitlePref: FocusRequester? = null,
    downFocusFromSubtitlePref: FocusRequester? = null,
    upFocusForAutoplayNextEpisode: FocusRequester? = null,
    downFocusFromAutoplayNextEpisode: FocusRequester? = null,
    onNavigateUpFromQuality: (() -> Boolean)? = null,
) {
    Column(modifier = modifier) {
        if (showHeader) {
            Text(
                text = S(Strings.StringKey.PLAYBACK_SETTINGS),
                style = MaterialTheme.typography.titleMedium,
                color = FinStreamColors.TextPrimary,
            )
            Text(
                text = S(Strings.StringKey.PLAYBACK_SETTINGS_HELP),
                style = MaterialTheme.typography.bodySmall,
                color = FinStreamColors.TextSecondary,
                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
            )
        } else {
            Text(
                text = S(Strings.StringKey.PLAYBACK_SETTINGS_HELP),
                style = MaterialTheme.typography.bodySmall,
                color = FinStreamColors.TextSecondary,
                modifier = Modifier.padding(bottom = FinStreamDimens.TvSettingsVerticalSpacing),
            )
        }
        SettingsOptionRow(
            label = S(Strings.StringKey.STREAMING_QUALITY),
            value = Strings.maxPlaybackResolutionLabel(maxResolution),
            useTvLayout = useTvLayout,
            focusRequester = qualityFocusRequester,
            upFocusRequester = upFocusForQuality,
            downFocusRequester = modeFocusRequester ?: downFocusFromQuality,
            onNavigateUp = onNavigateUpFromQuality,
            onClick = {
                val next = maxResolution.next()
                onMaxResolutionChange(next)
            },
        )
        SettingsOptionRow(
            label = S(Strings.StringKey.PLAYBACK_MODE),
            value = Strings.playbackModeLabel(playbackMode),
            useTvLayout = useTvLayout,
            focusRequester = modeFocusRequester,
            upFocusRequester = qualityFocusRequester ?: upFocusForMode,
            downFocusRequester = downFocusFromMode,
            onClick = {
                val next = playbackMode.next()
                onPlaybackModeChange(next)
            },
            modifier = Modifier.padding(top = FinStreamDimens.TvSettingsVerticalSpacing),
        )

        SettingsOptionRow(
            label = S(Strings.StringKey.DEFAULT_AUDIO_LANGUAGE),
            value = Strings.defaultAudioLanguageLabel(defaultAudioLanguage),
            useTvLayout = useTvLayout,
            focusRequester = audioLanguageFocusRequester,
            upFocusRequester = modeFocusRequester ?: upFocusForAudioLanguage,
            downFocusRequester = subtitlePrefFocusRequester ?: downFocusFromAudioLanguage,
            onClick = {
                onDefaultAudioLanguageChange(defaultAudioLanguage.next())
            },
            modifier = Modifier.padding(top = FinStreamDimens.TvSettingsVerticalSpacing),
        )

        SettingsOptionRow(
            label = S(Strings.StringKey.DEFAULT_SUBTITLE_PREFERENCE),
            value = Strings.defaultSubtitlePreferenceLabel(defaultSubtitlePreference),
            useTvLayout = useTvLayout,
            focusRequester = subtitlePrefFocusRequester,
            upFocusRequester = audioLanguageFocusRequester ?: upFocusForSubtitlePref,
            downFocusRequester = autoplayNextEpisodeFocusRequester ?: downFocusFromSubtitlePref,
            onClick = {
                onDefaultSubtitlePreferenceChange(defaultSubtitlePreference.next())
            },
            modifier = Modifier.padding(top = FinStreamDimens.TvSettingsVerticalSpacing),
        )

        SettingsOptionRow(
            label = S(Strings.StringKey.AUTOPLAY_NEXT_EPISODE),
            value = Strings.autoplayNextEpisodeLabel(autoplayNextEpisode),
            useTvLayout = useTvLayout,
            focusRequester = autoplayNextEpisodeFocusRequester,
            upFocusRequester = subtitlePrefFocusRequester ?: upFocusForAutoplayNextEpisode,
            downFocusRequester = startupIntroFocusRequester ?: downFocusFromAutoplayNextEpisode,
            onClick = { onAutoplayNextEpisodeChange(!autoplayNextEpisode) },
            modifier = Modifier.padding(top = FinStreamDimens.TvSettingsVerticalSpacing),
        )
        Text(
            text = S(Strings.StringKey.AUTOPLAY_NEXT_EPISODE_HELP),
            style = MaterialTheme.typography.bodySmall,
            color = FinStreamColors.TextSecondary,
            modifier = Modifier.padding(top = FinStreamDimens.TvSettingsRowPaddingVertical),
        )
        val showDecoderMemory = decoderBlocklistCount > 0
        val visibleFrameRateFocus = frameRateFocusRequester.takeIf { showFrameRateMatching }
        val visibleScreensaverFocus = screensaverFocusRequester.takeIf { showScreensaver }
        SettingsOptionRow(
            label = S(Strings.StringKey.STARTUP_INTRO),
            value = Strings.settingToggleLabel(startupIntroEnabled),
            useTvLayout = useTvLayout,
            focusRequester = startupIntroFocusRequester,
            upFocusRequester = autoplayNextEpisodeFocusRequester,
            downFocusRequester = audioLevelingFocusRequester
                ?: videoEngineFocusRequester
                ?: downFocusFromAutoplayNextEpisode,
            onClick = { onStartupIntroEnabledChange(!startupIntroEnabled) },
            modifier = Modifier.padding(top = FinStreamDimens.TvSettingsVerticalSpacing),
        )
        SettingsOptionRow(
            label = S(Strings.StringKey.AUDIO_LEVELING),
            value = Strings.audioLevelingLabel(audioLeveling),
            useTvLayout = useTvLayout,
            focusRequester = audioLevelingFocusRequester,
            upFocusRequester = startupIntroFocusRequester,
            downFocusRequester = visibleFrameRateFocus
                ?: visibleScreensaverFocus
                ?: videoEngineFocusRequester,
            onClick = { onAudioLevelingChange(audioLeveling.next()) },
            modifier = Modifier.padding(top = FinStreamDimens.TvSettingsVerticalSpacing),
        )
        Text(
            text = S(Strings.StringKey.AUDIO_LEVELING_HELP),
            style = MaterialTheme.typography.bodySmall,
            color = FinStreamColors.TextSecondary,
            modifier = Modifier.padding(top = FinStreamDimens.TvSettingsRowPaddingVertical),
        )
        if (showFrameRateMatching) {
            SettingsOptionRow(
                label = S(Strings.StringKey.FRAME_RATE_MATCHING),
                value = Strings.settingToggleLabel(matchFrameRate),
                useTvLayout = useTvLayout,
                focusRequester = frameRateFocusRequester,
                upFocusRequester = audioLevelingFocusRequester,
                downFocusRequester = visibleScreensaverFocus ?: videoEngineFocusRequester,
                onClick = { onMatchFrameRateChange(!matchFrameRate) },
                modifier = Modifier.padding(top = FinStreamDimens.TvSettingsVerticalSpacing),
            )
            Text(
                text = S(Strings.StringKey.FRAME_RATE_MATCHING_HELP),
                style = MaterialTheme.typography.bodySmall,
                color = FinStreamColors.TextSecondary,
                modifier = Modifier.padding(top = FinStreamDimens.TvSettingsRowPaddingVertical),
            )
        }
        if (showScreensaver) {
            SettingsOptionRow(
                label = S(Strings.StringKey.SCREENSAVER),
                value = Strings.screensaverTimeoutLabel(screensaverTimeoutMinutes),
                useTvLayout = useTvLayout,
                focusRequester = screensaverFocusRequester,
                upFocusRequester = visibleFrameRateFocus ?: audioLevelingFocusRequester,
                downFocusRequester = videoEngineFocusRequester,
                onClick = { onScreensaverTimeoutChange(nextScreensaverTimeout(screensaverTimeoutMinutes)) },
                modifier = Modifier.padding(top = FinStreamDimens.TvSettingsVerticalSpacing),
            )
            Text(
                text = S(Strings.StringKey.SCREENSAVER_HELP),
                style = MaterialTheme.typography.bodySmall,
                color = FinStreamColors.TextSecondary,
                modifier = Modifier.padding(top = FinStreamDimens.TvSettingsRowPaddingVertical),
            )
        }
        SettingsOptionRow(
            label = S(Strings.StringKey.VIDEO_ENGINE),
            value = Strings.videoEngineLabel(videoEngine),
            useTvLayout = useTvLayout,
            focusRequester = videoEngineFocusRequester,
            upFocusRequester = visibleScreensaverFocus
                ?: visibleFrameRateFocus
                ?: audioLevelingFocusRequester
                ?: startupIntroFocusRequester,
            // Pointing at the memory row while it is hidden would leave the requester unattached,
            // and the D-pad press resolving it throws rather than simply going nowhere.
            downFocusRequester = if (showDecoderMemory) {
                decoderMemoryFocusRequester
            } else {
                downFocusFromLastRow
            },
            onClick = { onVideoEngineChange(videoEngine.next()) },
            modifier = Modifier.padding(top = FinStreamDimens.TvSettingsVerticalSpacing),
        )
        Text(
            text = S(Strings.StringKey.VIDEO_ENGINE_HELP),
            style = MaterialTheme.typography.bodySmall,
            color = FinStreamColors.TextSecondary,
            modifier = Modifier.padding(top = FinStreamDimens.TvSettingsRowPaddingVertical),
        )
        // Hidden until something is actually remembered: with an empty list the row would be a
        // dead control, and on a device that never fails a decode it stays empty forever.
        if (showDecoderMemory) {
            SettingsOptionRow(
                label = S(Strings.StringKey.DECODER_MEMORY),
                value = S(Strings.StringKey.DECODER_MEMORY_VALUE).format(decoderBlocklistCount),
                useTvLayout = useTvLayout,
                focusRequester = decoderMemoryFocusRequester,
                upFocusRequester = videoEngineFocusRequester,
                downFocusRequester = downFocusFromLastRow,
                onClick = onClearDecoderBlocklist,
                modifier = Modifier.padding(top = FinStreamDimens.TvSettingsVerticalSpacing),
            )
            Text(
                text = S(Strings.StringKey.DECODER_MEMORY_HELP),
                style = MaterialTheme.typography.bodySmall,
                color = FinStreamColors.TextSecondary,
                modifier = Modifier.padding(top = FinStreamDimens.TvSettingsRowPaddingVertical),
            )
        }
    }
}

@Composable
private fun SettingsOptionRow(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    useTvLayout: Boolean = false,
    focusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    onNavigateUp: (() -> Boolean)? = null,
) {
    if (useTvLayout) {
        val interactionSource = remember { MutableInteractionSource() }
        val isFocused by interactionSource.collectIsFocusedAsState()
        val shape = RoundedCornerShape(FinStreamDimens.TileCorner)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier
                .fillMaxWidth(FinStreamDimens.TvSettingsContentWidthFraction)
                .clip(shape)
                .background(
                    if (isFocused) FinStreamColors.SurfaceElevated else Color.Transparent,
                )
                .border(
                    width = 2.dp,
                    color = if (isFocused) FinStreamColors.TextPrimary else Color.Transparent,
                    shape = shape,
                )
                .then(
                    if (focusRequester != null) {
                        Modifier
                            .focusRequester(focusRequester)
                            .focusProperties {
                                upFocusRequester?.let { up = it }
                                downFocusRequester?.let { down = it }
                            }
                            .onKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                                when (event.key) {
                                    Key.DirectionUp -> onNavigateUp?.invoke() ?: false
                                    else -> false
                                }
                            }
                            .focusableClickable(
                                onClick = onClick,
                                interactionSource = interactionSource,
                            )
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    color = if (isFocused) FinStreamColors.TextPrimary else FinStreamColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = value,
                    color = FinStreamColors.TextPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                text = "OK",
                color = if (isFocused) FinStreamColors.TextPrimary else FinStreamColors.TextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = label, color = FinStreamColors.TextSecondary, style = MaterialTheme.typography.bodySmall)
                Text(text = value, color = FinStreamColors.TextPrimary, style = MaterialTheme.typography.bodyLarge)
            }
            HeroPillButton(text = S(Strings.StringKey.OK), onClick = onClick)
        }
    }
}

private fun MaxPlaybackResolution.next(): MaxPlaybackResolution {
    val values = MaxPlaybackResolution.entries
    return values[(ordinal + 1) % values.size]
}

private fun PlaybackMode.next(): PlaybackMode {
    val values = PlaybackMode.entries
    return values[(ordinal + 1) % values.size]
}

private fun AudioLeveling.next(): AudioLeveling {
    val values = AudioLeveling.entries
    return values[(ordinal + 1) % values.size]
}

private fun nextScreensaverTimeout(current: Int): Int {
    val options = SCREENSAVER_TIMEOUT_OPTIONS
    val index = options.indexOf(current)
    return options[(index + 1).mod(options.size)]
}

private fun VideoEngine.next(): VideoEngine {
    val values = VideoEngine.entries
    return values[(ordinal + 1) % values.size]
}

private fun DefaultAudioLanguage.next(): DefaultAudioLanguage =
    when (this) {
        DefaultAudioLanguage.POLISH -> DefaultAudioLanguage.ENGLISH
        DefaultAudioLanguage.ENGLISH -> DefaultAudioLanguage.POLISH
    }

private fun DefaultSubtitlePreference.next(): DefaultSubtitlePreference =
    when (this) {
        DefaultSubtitlePreference.OFF -> DefaultSubtitlePreference.POLISH
        DefaultSubtitlePreference.POLISH -> DefaultSubtitlePreference.ENGLISH
        DefaultSubtitlePreference.ENGLISH -> DefaultSubtitlePreference.OFF
    }
