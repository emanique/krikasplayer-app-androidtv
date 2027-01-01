package com.stremio.mobile.presentation.screens

import com.stremio.mobile.core.tr
import com.stremio.mobile.core.theme.TextPrimary
import com.stremio.mobile.server.CacheSizeChoices
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stremio.mobile.core.theme.AccentPurple
import com.stremio.mobile.core.theme.GlassSurface
import com.stremio.mobile.core.theme.MutedText
import com.stremio.mobile.presentation.components.ThemedButton
import com.stremio.mobile.presentation.components.ThemedCard
import com.stremio.mobile.server.ServerSelection
import com.stremio.mobile.server.StreamingServerState
import com.stremio.mobile.server.formatServerErrorMessage

@Composable
fun StreamingSettingsScreen(
    serverState: StreamingServerState,
    serverSelection: ServerSelection,
    onUseServer: (String) -> Unit,
    onAddServer: (String) -> Boolean,
    onRemoveServer: (String) -> Unit,
    serverSettings: com.stremio.core.models.StreamingServer.Settings?,
    isSeedingEnabled: Boolean,
    minSeedsThreshold: Int,
    minDownloadSpeedBps: Long,
    preferredQuality: String,
    isAutoSwitchOnDeadStream: Boolean,
    onUpdateServerSettings: (com.stremio.core.models.StreamingServer.Settings) -> Unit,
    onSetSeedingEnabled: (Boolean) -> Unit,
    onSetMinSeedsThreshold: (Int) -> Unit,
    onSetMinDownloadSpeedBps: (Long) -> Unit,
    onSetPreferredQuality: (String) -> Unit,
    onSetAutoSwitchOnDeadStream: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SettingsHeader(title = tr("Streaming Server"), onBack = onBack)

        // Status Card
        ThemedCard(
            modifier = Modifier
                .fillMaxWidth(),
            cornerRadius = 20.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = tr("Server Status"),
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val dotColor = when (serverState) {
                        is StreamingServerState.Ready -> Color(0xFF4CAF50)
                        is StreamingServerState.Starting -> Color(0xFFFFC107)
                        is StreamingServerState.Stopped -> Color(0xFF9E9E9E)
                        is StreamingServerState.Failed -> Color(0xFFF44336)
                    }
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )

                    val statusText = when (serverState) {
                        is StreamingServerState.Ready -> tr("Running")
                        is StreamingServerState.Starting -> tr("Starting...")
                        is StreamingServerState.Stopped -> tr("Stopped")
                        is StreamingServerState.Failed -> tr("Failed: %s", formatServerErrorMessage(serverState.message))
                    }
                    Text(
                        text = tr("Status: %s", statusText),
                        color = TextPrimary,
                        fontSize = 14.sp,
                    )
                }

                if (serverState is StreamingServerState.Ready) {
                    Text(
                        text = tr("URL: %s", serverState.baseUrl),
                        color = MutedText,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        ServerSelectionCard(
            selection = serverSelection,
            onUse = onUseServer,
            onAdd = onAddServer,
            onRemove = onRemoveServer,
        )

        if (!serverSelection.isLocal) {
            Text(
                text = tr("The options of a remote server are kept on that server: Settings, Server Config."),
                color = MutedText,
                fontSize = 12.sp,
                modifier = Modifier.padding(start = 4.dp),
            )
        }

        if (serverSettings != null && serverSelection.isLocal) {
            Text(
                text = tr("SERVER OPTIONS"),
                color = MutedText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )

            val cacheSize = serverSettings.cacheSize ?: CacheSizeChoices.DEFAULT
            val cacheSizes = CacheSizeChoices.including(cacheSize)

            val torrentProfiles = listOf(
                200L to tr("Default (Balanced)"),
                80L to tr("Soft (Low Connections)"),
                500L to tr("Fast (High Connections)"),
                800L to tr("Ultra Fast (Unrestricted)")
            )

            val transcodeProfiles = listOf(
                "disabled" to tr("No Transcoding"),
                "default" to tr("Default (Balanced)"),
                "fast" to tr("Fast (Lower Quality)"),
                "slow" to tr("High Quality (High CPU)")
            )

            SettingsDropdownRow(
                title = tr("Server Cache Size"),
                selectedValue = cacheSize,
                options = cacheSizes,
                onSelect = { onUpdateServerSettings(serverSettings.copy(cacheSize = it)) },
                description = tr("The space that films may take on this device. Disabled: a film plays but is not kept, and goes on later from the position where it stopped.")
            )

            SettingsDropdownRow(
                title = tr("Torrent Connections Limit"),
                selectedValue = serverSettings.btMaxConnections,
                options = torrentProfiles,
                onSelect = { onUpdateServerSettings(serverSettings.copy(btMaxConnections = it)) },
                description = tr("Maximum peers that can connect simultaneously")
            )

            SettingsDropdownRow(
                title = tr("Transcoding Profile"),
                selectedValue = serverSettings.transcodeProfile ?: "default",
                options = transcodeProfiles,
                onSelect = { onUpdateServerSettings(serverSettings.copy(transcodeProfile = it)) },
                description = tr("Adjust CPU usage for mobile video stream transcoding")
            )

            SettingsToggleRow(
                title = tr("Proxy Video Streams"),
                checked = serverSettings.proxyStreamsEnabled,
                onCheckedChange = { onUpdateServerSettings(serverSettings.copy(proxyStreamsEnabled = it)) },
                description = tr("Force video player stream traffic through server proxy")
            )

            SettingsToggleRow(
                title = tr("Seeding Enabled"),
                checked = isSeedingEnabled,
                onCheckedChange = onSetSeedingEnabled,
                description = tr("Continue seeding torrents in background after download finishes")
            )
        }

        Text(
            text = tr("STREAM HEALTH"),
            color = MutedText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
        )

        val minSeedsOptions = listOf(0 to tr("Any"), 1 to "1", 2 to "2", 3 to "3", 5 to "5")
        val minSpeedOptions = listOf(
            0L to tr("Disabled"),
            25_000L to "25 KB/s",
            50_000L to "50 KB/s",
            100_000L to "100 KB/s",
            200_000L to "200 KB/s",
        )
        val qualityOptions = listOf(
            "Any" to tr("Any"),
            "2160p" to "4K",
            "1080p" to "1080p",
            "720p" to "720p",
            "480p" to "480p",
        )

        SettingsDropdownRow(
            title = tr("Minimum Seeds"),
            selectedValue = minSeedsThreshold,
            options = minSeedsOptions,
            onSelect = onSetMinSeedsThreshold,
            description = tr("Flag a playing stream as dead when it has fewer peers than this")
        )

        SettingsDropdownRow(
            title = tr("Minimum Download Speed"),
            selectedValue = minDownloadSpeedBps,
            options = minSpeedOptions,
            onSelect = onSetMinDownloadSpeedBps,
            description = tr("Flag a playing stream as too slow below this throughput")
        )

        SettingsDropdownRow(
            title = tr("Preferred Video Quality"),
            selectedValue = preferredQuality,
            options = qualityOptions,
            onSelect = onSetPreferredQuality,
            description = tr("Used to break ties when sorting streams or picking a fallback")
        )

        SettingsToggleRow(
            title = tr("Auto-Switch on Dead Stream"),
            checked = isAutoSwitchOnDeadStream,
            onCheckedChange = onSetAutoSwitchOnDeadStream,
            description = tr("Automatically play the next best stream instead of asking")
        )
    }
}
