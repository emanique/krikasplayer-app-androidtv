package com.stremio.mobile.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.stremio.mobile.core.theme.TextPrimary
import com.stremio.mobile.data.model.CatalogItem

/** Width by height of the card of a channel. */
const val CHANNEL_RATIO = 1.5f

/** Neither dark nor light: logos come in black as well as in white, without a background. */
private val ChannelBackground = Brush.verticalGradient(listOf(Color(0xFF6C7089), Color(0xFF50546B)))

/** The whole logo of a channel, or a television when it has none or it does not load. */
@Composable
fun ChannelPicture(item: CatalogItem, modifier: Modifier = Modifier) {
    var hasLogo by remember(item.poster) { mutableStateOf(!item.poster.isNullOrBlank()) }
    Box(modifier = modifier.background(ChannelBackground), contentAlignment = Alignment.Center) {
        if (hasLogo) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(item.poster).size(360, 240).crossfade(true).build(),
                contentDescription = item.name,
                contentScale = ContentScale.Fit,
                onError = { hasLogo = false },
                modifier = Modifier.fillMaxSize().padding(10.dp),
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.LiveTv,
                contentDescription = item.name,
                tint = Color(0xFFE4E5F0),
                modifier = Modifier.fillMaxSize(0.5f),
            )
        }
    }
}

/** Always two lines high, so that the cards of a row are all the same. */
@Composable
fun ChannelName(name: String, fontSize: TextUnit, modifier: Modifier = Modifier) {
    Text(
        text = name,
        color = TextPrimary,
        fontSize = fontSize,
        lineHeight = fontSize * 1.25f,
        textAlign = TextAlign.Center,
        minLines = 2,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
internal fun ChannelTile(item: CatalogItem, onClick: () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .tvFocusScale()
            .width(112.dp)
            .clip(RoundedCornerShape(14.dp))
            .tvFocusMemory()
            .clickable(onClick = onClick),
    ) {
        ChannelPicture(item, Modifier.fillMaxWidth().aspectRatio(CHANNEL_RATIO).clip(RoundedCornerShape(14.dp)))
        ChannelName(item.name, fontSize = 12.sp)
    }
}
