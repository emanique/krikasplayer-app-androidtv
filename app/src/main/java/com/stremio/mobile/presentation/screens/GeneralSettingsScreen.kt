package com.stremio.mobile.presentation.screens

import com.stremio.mobile.core.tr
import com.stremio.mobile.BuildConfig
import com.stremio.mobile.core.theme.TextPrimary
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stremio.mobile.core.theme.AccentPurple
import com.stremio.mobile.core.theme.GlassSurface
import com.stremio.mobile.core.theme.MutedText
import com.stremio.mobile.presentation.components.ThemedCard
import com.stremio.mobile.presentation.components.ThemedButton
import com.stremio.mobile.presentation.components.rememberGlobalHapticFeedback

@Composable
fun GeneralSettingsScreen(
    isAuthenticated: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SettingsHeader(title = tr("General Settings"), onBack = onBack)

        Text(
            text = tr("LINKS"),
            color = MutedText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp)
        )

        var showAppPrivacyDialog by remember { mutableStateOf(false) }

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SettingsLinkRow(title = tr("Licences and credits"), url = "https://github.com/${BuildConfig.RELEASES_REPO}/blob/main/THIRD-PARTY.md")
            SettingsClickRow(title = tr("App Privacy Policy"), onClick = { showAppPrivacyDialog = true })
        }

        if (showAppPrivacyDialog) {
            PrivacyPolicyDialog(onDismiss = { showAppPrivacyDialog = false })
        }
    }
}

@Composable
private fun SettingsLinkRow(
    title: String,
    url: String
) {
    val context = LocalContext.current
    val triggerHaptic = rememberGlobalHapticFeedback()
    ThemedCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    triggerHaptic()
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    context.startActivity(intent)
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = null,
                tint = MutedText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}


@Composable
fun PrivacyPolicyDialog(onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = tr("App Privacy Policy"),
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = tr("Your account, your library and your history stay on the server you chose. Please read our practices below:"),
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    
                    PrivacyBulletPoint(
                        title = tr("1. Nothing Is Collected"),
                        description = tr("This app sends no usage statistics and no crash reports.")
                    )
                    PrivacyBulletPoint(
                        title = tr("2. Add-ons"),
                        description = tr("The add-ons and the sources you install are services of other people. They get the title you open and your network address, as any site does.")
                    )
                }
        },
        confirmButton = {
            ThemedButton(
                text = tr("Dismiss"),
                onClick = onDismiss,
                containerColor = AccentPurple
            )
        },
        containerColor = GlassSurface,
        shape = RoundedCornerShape(28.dp),
        modifier = Modifier.padding(16.dp)
    )
}

@Composable
private fun PrivacyBulletPoint(title: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = description,
            color = MutedText,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
    }
}
