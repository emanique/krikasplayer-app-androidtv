package com.stremio.mobile.presentation.screens.player

import com.stremio.mobile.core.tr
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.stremio.mobile.core.theme.AccentPurple
import com.stremio.mobile.core.theme.DarkMutedText
import com.stremio.mobile.data.model.ChannelGuide
import com.stremio.mobile.data.model.Programme
import com.stremio.mobile.presentation.components.LocalIsTv
import com.stremio.mobile.presentation.components.requestTvFocus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * The schedule of the channel being watched, over the right side of the video, which goes on: the
 * chosen programme at the top and the list, from the one that is on, below.
 */
@Composable
fun PlayerGuide(guide: ChannelGuide?, isLoading: Boolean, onDismiss: () -> Unit) {
    val now by rememberNow()
    var chosen by remember { mutableStateOf<Programme?>(null) }
    val programmes = guide?.fromNow(now).orEmpty()
    val shown = chosen?.takeIf { it in programmes } ?: guide?.current(now) ?: programmes.firstOrNull()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            contentAlignment = Alignment.CenterEnd,
            modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } },
        ) {
            Column(
                modifier = Modifier
                    .width(380.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp))
                    .background(Color(0xF2141422))
                    // A touch between the programmes does not close the guide.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when {
                    shown != null -> {
                        ShownProgramme(guide, shown, now)
                        Programmes(programmes, shown, now) { chosen = it }
                    }
                    isLoading -> Centered { CircularProgressIndicator(color = AccentPurple) }
                    else -> Centered { Text(text = tr("No schedule"), color = DarkMutedText, fontSize = 14.sp) }
                }
            }
        }
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) { content() }
}

@Composable
private fun ShownProgramme(guide: ChannelGuide?, programme: Programme, now: Long) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (guide?.logo != null) {
            AsyncImage(
                model = guide.logo,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(width = 56.dp, height = 36.dp),
            )
        }
        Text(
            text = guide?.name.orEmpty(),
            color = DarkMutedText,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (programme.isOn(now)) LiveBadge(isAtEdge = true)
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = programme.title,
            color = Color.White,
            fontSize = 17.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val left = ((programme.endMs - now + 59_999) / 60_000).takeIf { programme.isOn(now) }
        Text(
            text = listOfNotNull(dayLabel(programme.startMs, now), hours(programme), left?.let { tr("%s min left", it) })
                .joinToString(" • "),
            color = DarkMutedText,
            fontSize = 12.sp,
        )
        if (programme.isOn(now)) ProgrammeProgress(programme, now)
        if (programme.description != null) {
            Text(
                text = programme.description,
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 13.sp,
                lineHeight = 17.sp,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Programmes(programmes: List<Programme>, shown: Programme, now: Long, onSelect: (Programme) -> Unit) {
    val isTv = LocalIsTv.current
    val firstRow = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (isTv) {
            delay(80)
            requestTvFocus(firstRow)
        }
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        itemsIndexed(programmes, key = { _, programme -> programme.startMs to programme.title }) { index, programme ->
            Column {
                val day = dayLabel(programme.startMs, now)
                if (index == 0 || dayLabel(programmes[index - 1].startMs, now) != day) {
                    Text(
                        text = day,
                        color = AccentPurple,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 4.dp),
                    )
                }
                ListRow(
                    background = if (programme == shown) AccentPurple.copy(alpha = 0.3f) else Color.Transparent,
                    onClick = { onSelect(programme) },
                    modifier = if (index == 0) Modifier.focusRequester(firstRow) else Modifier,
                ) { color ->
                    Text(
                        text = timeOfDay(programme.startMs),
                        color = color.copy(alpha = 0.75f),
                        fontSize = 13.sp,
                        modifier = Modifier.width(62.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = programme.title,
                            color = color,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = if (programme.isOn(now)) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (programme.isOn(now)) ProgrammeProgress(programme, now)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgrammeProgress(programme: Programme, now: Long) {
    LinearProgressIndicator(
        progress = { programme.progress(now) },
        color = AccentPurple,
        trackColor = Color(0x33FFFFFF),
        modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
    )
}

/** Filled while what is seen is what is being broadcast. */
@Composable
internal fun LiveBadge(isAtEdge: Boolean) {
    Text(
        text = tr("LIVE"),
        color = Color.White,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(if (isAtEdge) Color(0xFFD92D20) else Color(0x33FFFFFF))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** The time now, kept up to date while it is on screen. */
@Composable
internal fun rememberNow() = produceState(System.currentTimeMillis()) {
    while (true) {
        delay(10_000)
        value = System.currentTimeMillis()
    }
}

@Composable
internal fun timeOfDay(timeMs: Long): String = DateFormat.getTimeFormat(LocalContext.current).format(Date(timeMs))

@Composable
private fun hours(programme: Programme) = "${timeOfDay(programme.startMs)} - ${timeOfDay(programme.endMs)}"

private fun dayLabel(timeMs: Long, now: Long): String {
    fun dayOf(time: Long) = Calendar.getInstance().apply {
        timeInMillis = time
        set(Calendar.HOUR_OF_DAY, 12)
        set(Calendar.MINUTE, 0)
    }.timeInMillis / DAY_MS
    return when (dayOf(timeMs) - dayOf(now)) {
        0L -> tr("Today")
        1L -> tr("Tomorrow")
        -1L -> tr("Yesterday")
        else -> SimpleDateFormat("EEEE, d MMMM", com.stremio.mobile.core.AppLanguage.locale).format(Date(timeMs))
    }
}

private const val DAY_MS = 86_400_000L
