package com.stremio.mobile.presentation.screens.player

import com.stremio.mobile.core.tr
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.stremio.mobile.core.theme.AccentPurple
import com.stremio.mobile.player.StreamLinks
import com.stremio.mobile.player.copyLink
import com.stremio.mobile.player.downloadFile
import com.stremio.mobile.player.openInOtherPlayer
import com.stremio.mobile.presentation.components.LocalIsTv
import com.stremio.mobile.presentation.components.requestTvFocus
import com.stremio.mobile.server.ServerStreamUrls
import kotlin.math.abs
import kotlinx.coroutines.delay

class PlayerMenuItem(
    val label: String,
    val icon: ImageVector? = null,
    val isSelected: Boolean = false,
    val onClick: () -> Unit,
)

/** A short list over the video, the same with a finger and with a remote control. */
@Composable
fun PlayerMenu(title: String, items: List<PlayerMenuItem>, onDismiss: () -> Unit) {
    val isTv = LocalIsTv.current
    val start = maxOf(items.indexOfFirst { it.isSelected }, 0)
    val startRow = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (isTv) {
            delay(80)
            requestTvFocus(startRow)
        }
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(300.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xF2141422))
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(16.dp))
                .padding(start = 12.dp, end = 12.dp, top = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            LazyColumn(contentPadding = PaddingValues(bottom = 12.dp), modifier = Modifier.heightIn(max = 320.dp)) {
                itemsIndexed(items) { index, item ->
                    ListRow(
                        background = if (item.isSelected) AccentPurple.copy(alpha = 0.35f) else Color.Transparent,
                        onClick = {
                            onDismiss()
                            item.onClick()
                        },
                        modifier = if (index == start) Modifier.focusRequester(startRow) else Modifier,
                    ) { color ->
                        if (item.icon != null) {
                            Icon(item.icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                        }
                        Text(
                            text = item.label,
                            color = color,
                            fontSize = 15.sp,
                            modifier = Modifier.weight(1f).padding(vertical = 5.dp),
                        )
                        if (item.isSelected) {
                            Icon(Icons.Outlined.Check, contentDescription = tr("Selected"), tint = color, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpeedMenu(speed: Float, onSelect: (Float) -> Unit, onDismiss: () -> Unit) {
    PlayerMenu(
        title = tr("Playback speed"),
        items = PLAYBACK_SPEEDS.map { option ->
            PlayerMenuItem(speedLabel(option), isSelected = abs(option - speed) < 0.01f) { onSelect(option) }
        },
        onDismiss = onDismiss,
    )
}

/** What can be done with the stream outside the player. */
@Composable
fun StreamOptionsMenu(links: StreamLinks?, subtitleUrl: String?, onLeavingPlayer: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    fun copy(value: String) {
        context.copyLink(tr("Stream"), value)
        say(tr("Copied"))
    }
    fun download(url: String, fileName: String) {
        val hasStarted = runCatching { context.downloadFile(url, fileName) }.isSuccess
        say(if (hasStarted) tr("Downloading %s", fileName) else tr("This device could not start the download."))
    }
    val items = buildList {
        if (links == null) return@buildList
        add(PlayerMenuItem(tr("Copy stream link"), Icons.Outlined.Link) { copy(links.url) })
        links.magnet?.let { magnet ->
            add(PlayerMenuItem(tr("Copy magnet link"), Icons.Outlined.Link) { copy(magnet) })
        }
        if (links.canDownload) {
            add(PlayerMenuItem(tr("Download video"), Icons.Outlined.Download) { download(links.url, links.fileName) })
        }
        if (subtitleUrl?.startsWith("http") == true) {
            add(
                PlayerMenuItem(tr("Download subtitles"), Icons.Outlined.Subtitles) {
                    val name = links.fileName.substringBeforeLast('.')
                    download(ServerStreamUrls.forOtherApps(subtitleUrl), StreamLinks.fileName(name, subtitleUrl, "srt"))
                },
            )
        }
        add(
            PlayerMenuItem(tr("Play in another app"), Icons.AutoMirrored.Outlined.OpenInNew) {
                onLeavingPlayer()
                if (!context.openInOtherPlayer(links.url, links.fileName)) say(tr("No other video player on this device."))
            },
        )
    }
    PlayerMenu(title = tr("Stream options"), items = items, onDismiss = onDismiss)
}

internal fun speedLabel(speed: Float): String = "${speed.toString().removeSuffix(".0")}x"

private val PLAYBACK_SPEEDS = listOf(4f, 2f, 1.75f, 1.5f, 1.25f, 1f, 0.5f)
