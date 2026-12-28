package com.stremio.mobile.presentation.screens

import com.stremio.mobile.core.tr
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stremio.mobile.core.theme.MutedText

@Composable
fun AndroidSettingsScreen(
    isAutoStartOnBoot: Boolean,
    onSetAutoStartOnBoot: (Boolean) -> Unit,
    isServerInForeground: Boolean,
    onSetServerInForeground: (Boolean) -> Unit,
    isMobileDataWarning: Boolean,
    onSetMobileDataWarning: (Boolean) -> Unit,
    isKeepScreenOn: Boolean,
    onSetKeepScreenOn: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SettingsHeader(title = tr("Android Settings"), onBack = onBack)

        Text(
            text = tr("SYSTEM & INTEGRATION"),
            color = MutedText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
        )

        SettingsToggleRow(
            title = tr("Auto-Start Server on Boot"),
            checked = isAutoStartOnBoot,
            onCheckedChange = onSetAutoStartOnBoot,
            description = tr("Start the local torrent streaming server when your phone boots")
        )

        SettingsToggleRow(
            title = tr("Server Foreground Service"),
            checked = isServerInForeground,
            onCheckedChange = onSetServerInForeground,
            description = tr("Run server as a foreground service with notification (prevents Android from killing it)")
        )

        SettingsToggleRow(
            title = tr("Keep Screen On"),
            checked = isKeepScreenOn,
            onCheckedChange = onSetKeepScreenOn,
            description = tr("Prevent the screen from turning off during video playback")
        )

        Text(
            text = tr("NETWORK & DATA USAGE"),
            color = MutedText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
        )

        SettingsToggleRow(
            title = tr("Mobile Data warning"),
            checked = isMobileDataWarning,
            onCheckedChange = onSetMobileDataWarning,
            description = tr("Warn before streaming movies or TV shows over cellular connections")
        )
    }
}
