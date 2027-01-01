package com.stremio.mobile.presentation.components

import com.stremio.mobile.core.tr
import com.stremio.mobile.core.theme.TextPrimary
import com.stremio.mobile.core.theme.OnAccent
import com.stremio.mobile.core.theme.SearchBackground
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.stremio.mobile.core.theme.AccentPurple
import com.stremio.mobile.core.theme.CardFallback
import com.stremio.mobile.core.theme.MutedText
import com.stremio.mobile.core.theme.ScreenGutter
import com.stremio.mobile.data.model.CatalogItem
import com.stremio.mobile.data.model.CatalogShelf
import com.stremio.mobile.core.theme.DarkMutedText
import com.stremio.mobile.core.theme.DarkBackground
import com.stremio.mobile.core.theme.PosterClaw
import com.stremio.mobile.core.theme.AccentBrush

enum class ShelfMode {
    Continue,
    Movie,
    Series,
}

@Composable
fun PosterShelf(
    shelf: CatalogShelf,
    mode: ShelfMode,
    onItemClick: (CatalogItem) -> Unit,
    onSeeAllClick: (() -> Unit)? = null,
    continueActions: ContinueActions? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = ScreenGutter, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TitleMark(17.dp)
            Text(
                text = tr(shelf.title),
                modifier = Modifier.padding(start = 9.dp).weight(1f),
                color = TextPrimary,
                fontSize = 18.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (onSeeAllClick != null && shelf.seeAllRequest != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(onClick = onSeeAllClick)
                ) {
                    Text(
                        text = tr("See all"),
                        color = MutedText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MutedText,
                        modifier = Modifier
                            .padding(start = 5.dp, end = 0.dp)
                            .size(18.dp),
                    )
                }
            }
        }

        LazyRow(
            contentPadding = PaddingValues(start = ScreenGutter, end = ScreenGutter),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            when {
                shelf.isLoading -> {
                    items(5, contentType = { "skeleton" }) {
                        PosterSkeleton()
                    }
                }

                shelf.items.isEmpty() -> {
                    item(contentType = "empty") {
                        Text(
                            text = shelf.error ?: tr("No items available"),
                            color = MutedText,
                            modifier = Modifier.padding(start = 18.dp),
                        )
                    }
                }

                else -> {
                    items(shelf.items, key = { "${it.type}-${it.id}" }, contentType = { "poster" }) { item ->
                        PosterTile(
                            item = item,
                            mode = mode,
                            continueActions = continueActions,
                            onClick = { onItemClick(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PosterTile(
    item: CatalogItem,
    mode: ShelfMode,
    continueActions: ContinueActions? = null,
    onClick: () -> Unit,
) {
    if (item.isChannel) {
        ChannelTile(item, continueActions, onClick)
        return
    }
    val menu = remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.tvFocusScale().width(112.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.66f)
                .clip(PosterClaw)
                .background(CardFallback)
                .tvFocusMemory()
                .continueClickable(continueActions, menu, onClick),
        ) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(item.poster)
                    .size(224, 340)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .crossfade(true)
                    .build(),
                contentDescription = item.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.72f to Color.Transparent,
                                1.0f to Color(0xAA000000),
                            ),
                        ),
                    ),
            )

            when (mode) {
                ShelfMode.Continue -> {
                    val progress = item.progress ?: progressFor(item.id)
                    val isCompleted = item.watched

                    if (isCompleted) {
                        CircleBadge(
                            imageVector = Icons.Outlined.Check,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 8.dp, bottom = 12.dp),
                        )
                    }

                    ProgressBar(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 3.dp, vertical = 4.dp),
                        progress = progress,
                    )
                }

                ShelfMode.Movie -> {
                    if (item.inCinema) {
                        CinemaBadge(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 8.dp),
                        )
                    }
                }

                ShelfMode.Series -> Unit
            }

            if (mode == ShelfMode.Continue && item.type == "series" && item.remainingEpisodes != null && item.remainingEpisodes > 0) {
                AddBadge(
                    text = "+${item.remainingEpisodes}",
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = 10.dp),
                )
            }
        }
        Row {
            Text(
                text = item.name,
                color = TextPrimary,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Medium,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (continueActions != null) ContinueMenu(item, continueActions, menu)
        }
    }
}

@Composable
private fun PosterSkeleton() {
    Box(
        modifier = Modifier
            .width(112.dp)
            .aspectRatio(0.66f)
            .clip(PosterClaw)
            .background(
                Brush.verticalGradient(
                    colors = listOf(SearchBackground, CardFallback),
                ),
            ),
    )
}

@Composable
private fun CircleBadge(
    imageVector: ImageVector,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(17.dp)
            .clip(CircleShape)
            .background(AccentPurple),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = OnAccent,
            modifier = Modifier.size(12.dp),
        )
    }
}

@Composable
private fun TextBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(AccentPurple)
            .padding(horizontal = 5.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = OnAccent,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun AddBadge(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
    ) {
        // Bottom stacked card
        Box(
            modifier = Modifier
                .offset(x = (-2).dp, y = 2.dp)
                .height(17.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFFD9B79C)) // slightly darker/saturated card for stack effect
                .padding(horizontal = 5.dp)
        ) {
            Text(
                text = text,
                color = Color.Transparent,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        // Top foreground card
        Row(
            modifier = Modifier
                .height(17.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xEEFFF4E6))
                .padding(horizontal = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                color = DarkBackground,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun CinemaBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xCC17121C))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Movie,
            contentDescription = null,
            tint = DarkMutedText,
            modifier = Modifier.size(10.dp),
        )
        Text(
            text = tr("IN CINEMA"),
            color = Color.White,
            fontSize = 8.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

@Composable
internal fun ProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x80000000)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress)
                .height(3.dp)
                .background(AccentBrush),
        )
    }
}

private fun progressFor(id: String): Float {
    val bucket = kotlin.math.abs(id.hashCode() % 46)
    return (bucket + 28) / 100f
}
