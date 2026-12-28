package com.stremio.mobile.presentation.screens

import com.stremio.mobile.core.tr
import com.stremio.mobile.presentation.components.LocalIsTv
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stremio.mobile.core.theme.MutedText
import com.stremio.mobile.player.LanguageCatalog
import com.stremio.mobile.player.PlayerEngine

@Composable
fun PlayerSettingsScreen(
    settings: com.stremio.core.types.profile.Profile.Settings?,
    playerUiStyle: String,
    onSetPlayerUiStyle: (String) -> Unit,
    onUpdateSettings: (com.stremio.core.types.profile.Profile.Settings) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SettingsHeader(title = tr("Player Settings"), onBack = onBack)

        if (settings != null) {
            val context = LocalContext.current
            val languages = remember(context) { LanguageCatalog.options(context) }
            val subtitleLanguages = remember(languages) {
                listOf<Pair<String?, String>>(null to tr("None")) + languages.map { (code, label) -> code to label }
            }
            val subtitleSizes = LanguageCatalog.subtitleSizes.map { it to "$it%" }

            val seekDurations = listOf(
                5000L to tr("%s seconds", 5),
                10000L to tr("%s seconds", 10),
                15000L to tr("%s seconds", 15),
                30000L to tr("%s seconds", 30),
                60000L to tr("1 minute")
            )

            val frameRates = listOf(
                com.stremio.core.types.profile.Profile.FrameRateMatchingStrategy.DISABLED to tr("Disabled"),
                com.stremio.core.types.profile.Profile.FrameRateMatchingStrategy.FRAME_RATE_ONLY to tr("Frame Rate Only"),
                com.stremio.core.types.profile.Profile.FrameRateMatchingStrategy.FRAME_RATE_AND_RESOLUTION to tr("Frame Rate & Resolution")
            )

            val colors = listOf(
                "#FFFFFF" to tr("White"),
                "#FFFF00" to tr("Yellow"),
                "#00FFFF" to tr("Cyan"),
                "#FF00FF" to tr("Magenta"),
                "#00FF00" to tr("Green"),
                "#FF0000" to tr("Red"),
                "#000000" to tr("Black")
            )

            val nextVideoDurations = listOf(
                0L to tr("Disabled"),
                5000L to tr("%s seconds", 5),
                10000L to tr("%s seconds", 10),
                15000L to tr("%s seconds", 15),
                30000L to tr("%s seconds", 30)
            )

            val playerEngines = listOf(
                PlayerEngine.EXO.profileValue to "ExoPlayer",
                PlayerEngine.MPV.profileValue to "MPV",
            )

            val playerUiStyles = listOf(
                "global" to tr("Follow Global Theme"),
                "classic" to tr("Classic"),
                "modern" to tr("Modern (Liquid Glass)"),
            )

            SettingsDropdownRow(
                title = tr("Internal Player"),
                selectedValue = PlayerEngine.fromProfileValue(settings.playerType).profileValue,
                options = playerEngines,
                onSelect = { onUpdateSettings(settings.copy(playerType = it)) },
                description = tr("Applies to the next stream.")
            )

            if (!LocalIsTv.current) {
                SettingsDropdownRow(
                    title = tr("Player UI Style"),
                    selectedValue = playerUiStyle,
                    options = playerUiStyles,
                    onSelect = onSetPlayerUiStyle,
                    description = tr("Choose the theme style specifically for the video player")
                )
            }

            Text(
                text = tr("SUBTITLES"),
                color = MutedText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )

            SettingsToggleRow(
                title = tr("Auto-select Subtitles"),
                checked = settings.subtitlesAutoSelect,
                onCheckedChange = { onUpdateSettings(settings.copy(subtitlesAutoSelect = it)) },
                description = tr("Automatically select subtitles during playback")
            )

            SettingsDropdownRow(
                title = tr("Default Subtitle Language"),
                selectedValue = settings.subtitlesLanguage,
                options = subtitleLanguages,
                onSelect = { onUpdateSettings(settings.copy(subtitlesLanguage = it)) }
            )

            SettingsDropdownRow(
                title = tr("Subtitle Font Size"),
                selectedValue = settings.subtitlesSize,
                options = subtitleSizes,
                onSelect = { onUpdateSettings(settings.copy(subtitlesSize = it)) }
            )

            SettingsDropdownRow(
                title = tr("Subtitle Text Color"),
                selectedValue = settings.subtitlesTextColor,
                options = colors,
                onSelect = { onUpdateSettings(settings.copy(subtitlesTextColor = it)) }
            )

            SettingsDropdownRow(
                title = tr("Subtitle Background Color"),
                selectedValue = settings.subtitlesBackgroundColor,
                options = colors,
                onSelect = { onUpdateSettings(settings.copy(subtitlesBackgroundColor = it)) }
            )

            SettingsDropdownRow(
                title = tr("Subtitle Outline Color"),
                selectedValue = settings.subtitlesOutlineColor,
                options = colors,
                onSelect = { onUpdateSettings(settings.copy(subtitlesOutlineColor = it)) }
            )

            SettingsToggleRow(
                title = tr("ASS subtitles styling"),
                checked = settings.assSubtitlesStyling,
                onCheckedChange = { onUpdateSettings(settings.copy(assSubtitlesStyling = it)) },
                description = tr("Use subtitle-provided ASS styling when available")
            )

            Text(
                text = tr("AUDIO"),
                color = MutedText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )

            SettingsDropdownRow(
                title = tr("Default Audio Language"),
                selectedValue = settings.audioLanguage ?: "eng",
                options = languages,
                onSelect = { onUpdateSettings(settings.copy(audioLanguage = it)) }
            )

            SettingsToggleRow(
                title = tr("Audio Passthrough"),
                checked = settings.audioPassthrough,
                onCheckedChange = { onUpdateSettings(settings.copy(audioPassthrough = it)) },
                description = tr("Passthrough raw audio stream (AC3/DTS) directly to receiver")
            )

            SettingsToggleRow(
                title = tr("Surround Sound Support"),
                checked = settings.surroundSound,
                onCheckedChange = { onUpdateSettings(settings.copy(surroundSound = it)) },
                description = tr("Enable multi-channel output for 5.1/7.1 home audio systems")
            )

            Text(
                text = tr("PLAYBACK CONTROLS"),
                color = MutedText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )

            SettingsToggleRow(
                title = tr("Play in Background"),
                checked = settings.playInBackground,
                onCheckedChange = { onUpdateSettings(settings.copy(playInBackground = it)) },
                description = tr("Continue playing audio when app is minimized")
            )

            SettingsToggleRow(
                title = tr("Hardware Decoding"),
                checked = settings.hardwareDecoding,
                onCheckedChange = { onUpdateSettings(settings.copy(hardwareDecoding = it)) },
                description = tr("Use hardware acceleration for video decoding (ExoPlayer)")
            )

            SettingsDropdownRow(
                title = tr("Frame Rate Matching"),
                selectedValue = settings.frameRateMatchingStrategy,
                options = frameRates,
                onSelect = { onUpdateSettings(settings.copy(frameRateMatchingStrategy = it)) },
                description = tr("Matches refresh rate of TV with video frame rate (for TV setups)")
            )

            SettingsDropdownRow(
                title = tr("Seek Duration"),
                selectedValue = settings.seekTimeDuration,
                options = seekDurations,
                onSelect = { onUpdateSettings(settings.copy(seekTimeDuration = it)) },
                description = tr("Time to seek forward/backward on skip buttons")
            )

            SettingsToggleRow(
                title = tr("Auto Play Next Episode"),
                checked = settings.bingeWatching,
                onCheckedChange = { onUpdateSettings(settings.copy(bingeWatching = it)) }
            )

            SettingsDropdownRow(
                title = tr("Next Video Notification"),
                selectedValue = settings.nextVideoNotificationDuration,
                options = nextVideoDurations,
                onSelect = { onUpdateSettings(settings.copy(nextVideoNotificationDuration = it)) },
                description = tr("Overlay duration prompting you to play next episode")
            )

        }
    }
}
