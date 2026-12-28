package com.stremio.mobile.presentation.components

import com.stremio.mobile.core.tr
import com.stremio.mobile.core.theme.StremioBackground
import com.stremio.mobile.core.theme.DarkBackground
import com.stremio.mobile.core.theme.AppThemes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.stremio.mobile.data.model.CatalogItem
import com.stremio.mobile.core.theme.CardFallback
import com.stremio.mobile.core.theme.ScreenGutter
import com.stremio.mobile.core.theme.DarkMutedText
import com.stremio.mobile.core.theme.clawShape

private val FeaturedHeight = 290.dp

@Composable
fun FeaturedHero(
    item: CatalogItem?,
    onClick: (CatalogItem) -> Unit,
) {
    FeaturedHeroCard(item = item, onClick = onClick)
}

@Composable
fun FeaturedHeroPager(
    items: List<CatalogItem>,
    onClick: (CatalogItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    if (items.size == 1) {
        FeaturedHeroCard(item = items.first(), onClick = onClick, modifier = modifier)
        return
    }

    val pagerState = rememberPagerState(pageCount = { items.size })

    val isTv = LocalIsTv.current
    LaunchedEffect(key1 = items) {
        // With a remote control the page would move away from the focus.
        while (!isTv) {
            kotlinx.coroutines.delay(5000)
            if (!pagerState.isScrollInProgress) {
                val nextPage = (pagerState.currentPage + 1) % items.size
                pagerState.animateScrollToPage(nextPage)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(FeaturedHeight)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            FeaturedHeroCard(
                item = items[page],
                onClick = onClick,
            )
        }

        FeaturedLines(
            count = items.size,
            selected = pagerState.currentPage,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = ScreenGutter + 18.dp, bottom = 16.dp),
        )
    }
}

@Composable
fun FeaturedHeroCard(
    item: CatalogItem?,
    onClick: (CatalogItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (item == null) {
        return
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(FeaturedHeight)
            .padding(start = ScreenGutter, end = ScreenGutter)
            .clip(clawShape(34.dp, 10.dp))
            .background(CardFallback)
            .tvFocusMemory()
            .clickable { onClick(item) },
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(item.background ?: item.poster)
                .size(800, 460)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .crossfade(true)
                .build(),
            contentDescription = item.name,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        // The lower part is a surface of the theme, where the text is.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.36f to Color.Transparent,
                            0.74f to DarkBackground.copy(alpha = 0.92f),
                            1.0f to DarkBackground,
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 34.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PlayCircle(52.dp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    FeaturedLabel()
                    Text(
                        text = item.name,
                        color = Color.White,
                        fontSize = 24.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(item.releaseInfo?.let { tr(it) }, item.imdbRating?.let { "IMDb $it" })
                            .joinToString("  "),
                        color = DarkMutedText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
