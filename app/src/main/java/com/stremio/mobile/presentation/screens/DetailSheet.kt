package com.stremio.mobile.presentation.screens

import com.stremio.mobile.core.tr
import com.stremio.mobile.presentation.components.ChannelPicture
import com.stremio.mobile.presentation.components.tvInitialFocus
import com.stremio.mobile.presentation.components.tvIndicationOr
import com.stremio.mobile.presentation.components.tvSkipFocus
import com.stremio.mobile.core.theme.TextPrimary
import com.stremio.mobile.core.theme.DialogSurface
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.stremio.mobile.core.theme.AccentGreen
import com.stremio.mobile.core.theme.AccentPurple
import com.stremio.mobile.core.theme.CardFallback
import com.stremio.mobile.core.theme.GlassSurface
import com.stremio.mobile.core.theme.MutedText
import com.stremio.mobile.data.model.MetaDetails
import com.stremio.mobile.presentation.components.LocalGlobalUiTheme
import com.stremio.mobile.presentation.components.drawBackdropSafe
import com.stremio.mobile.presentation.components.rememberGlobalHapticFeedback
import com.stremio.mobile.core.theme.ButtonShape
import com.stremio.mobile.core.theme.AccentBrush
import com.stremio.mobile.core.theme.OnAccent
import com.stremio.mobile.core.theme.overlayTint

@Composable
fun DetailSheet(
    details: MetaDetails,
    inLibrary: Boolean,
    onBack: () -> Unit,
    onToggleLibrary: () -> Unit,
    onOpenStreams: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val configuration = LocalConfiguration.current
    val maxSheetHeight = (configuration.screenHeightDp.dp * 0.82f).coerceAtMost(720.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 420.dp, max = maxSheetHeight)
            .clip(RoundedCornerShape(topStart = 34.dp, topEnd = 10.dp))
            .background(DialogSurface)
            .pointerInput(Unit) {
                var dragAccumulator = 0f
                var hasTriggered = false
                detectVerticalDragGestures(
                    onDragStart = {
                        dragAccumulator = 0f
                        hasTriggered = false
                    },
                    onVerticalDrag = { change, dragAmount ->
                        if (!hasTriggered) {
                            dragAccumulator += dragAmount
                            if (dragAccumulator < -40f) {
                                hasTriggered = true
                                onOpenStreams()
                            }
                        }
                    }
                )
            }
            .navigationBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(CardFallback),
        ) {
            if (details.item.isChannel && details.item.background == null) {
                ChannelPicture(details.item, Modifier.fillMaxSize())
            } else {
                AsyncImage(
                    model = details.item.background ?: details.item.poster,
                    contentDescription = details.item.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, DialogSurface),
                        ),
                    ),
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = tr("Back"),
                tint = Color.White,
                modifier = Modifier
                    .padding(14.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0x66000000))
                    .tvSkipFocus()
                    .clickable(onClick = onBack)
                    .padding(10.dp),
            )
        }

        Column(
            modifier = Modifier
                .padding(horizontal = 18.dp, vertical = 14.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = details.item.name,
                color = TextPrimary,
                fontSize = 22.sp,
                lineHeight = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = listOfNotNull(details.year?.let { tr(it) }, details.runtime, details.item.imdbRating?.let { "IMDb $it" })
                    .joinToString("  "),
                color = MutedText,
                fontSize = 13.sp,
            )
            if (details.isLoading) {
                CircularProgressIndicator(color = AccentPurple, modifier = Modifier.size(24.dp))
            } else if (details.error != null) {
                Text(text = details.error, color = Color(0xFFFFC66D), fontSize = 13.sp)
            } else {
                Text(
                    text = details.description ?: tr("No summary available."),
                    color = TextPrimary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = (details.genres + details.cast.take(3)).joinToString("  "),
                    color = MutedText,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            ) {
                DetailLiquidActionButton(
                    label = if (inLibrary) tr("In Library") else tr("Add"),
                    imageVector = if (inLibrary) Icons.Outlined.Check else Icons.Outlined.Add,
                    onClick = onToggleLibrary,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    tint = AccentPurple,
                    surface = true,
                )
                DetailLiquidActionButton(
                    label = tr("Play"),
                    imageVector = Icons.Outlined.PlayArrow,
                    onClick = onOpenStreams,
                    modifier = Modifier
                        .tvInitialFocus(ready = !details.isLoading)
                        .weight(1f)
                        .height(52.dp),
                    enabled = !details.isLoading,
                    tint = AccentPurple,
                )
            }
        }
    }
}

@Composable
private fun DetailLiquidActionButton(
    label: String,
    imageVector: ImageVector,
    onClick: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backdrop: LayerBackdrop? = null,
    surface: Boolean = false,
) {
    val triggerHaptic = rememberGlobalHapticFeedback()
    val theme = LocalGlobalUiTheme.current
    val tuning = theme.liquidGlassTuning.clamped()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.62f, stiffness = 430f),
        label = "detailLiquidButtonScale",
    )
    val shape = ButtonShape
    val contentColor = (if (surface) TextPrimary else OnAccent).copy(alpha = if (enabled) 1f else 0.42f)
    val realGlass = enabled && backdrop != null && theme.style == "modern" && theme.glassEffectsMode != "static"

    Box(
        modifier = modifier
            .scale(scale)
            .then(
                if (realGlass) {
                    Modifier.drawBackdropSafe(
                        backdrop = backdrop,
                        shape = { shape },
                        effects = {
                            vibrancy()
                            blur(4f.dp.toPx())
                            lens(
                                refractionHeight = 16f.dp.toPx(),
                                refractionAmount = 32f.dp.toPx(),
                                depthEffect = true,
                                chromaticAberration = tuning.chromaticAberration,
                            )
                        },
                        highlight = {
                            Highlight.Ambient.copy(
                                width = Highlight.Ambient.width / 1.4f,
                                blurRadius = Highlight.Ambient.blurRadius / 1.4f,
                                alpha = 0.72f,
                            )
                        },
                        shadow = {
                            Shadow(
                                radius = 18.dp,
                                offset = androidx.compose.ui.unit.DpOffset(0.dp, 4.dp),
                                color = Color.Black.copy(alpha = 0.18f),
                            )
                        },
                        onDrawSurface = {
                            if (surface) {
                                drawRoundRect(Color.White.copy(alpha = 0.62f))
                            } else {
                                drawRoundRect(tint, blendMode = BlendMode.Hue)
                                drawRoundRect(tint.copy(alpha = 0.72f))
                            }
                        },
                    )
                } else {
                    Modifier
                        .clip(shape)
                        .then(
                            when {
                                surface -> Modifier.background(overlayTint(0.12f))
                                enabled -> Modifier.background(AccentBrush)
                                else -> Modifier.background(tint.copy(alpha = 0.12f))
                            },
                        )
                }
            )
            .border(
                width = 0.8.dp,
                color = overlayTint(if (surface) 0.16f else 0f),
                shape = shape,
            )
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = tvIndicationOr(null),
                enabled = enabled,
            ) {
                triggerHaptic()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (enabled) 0.28f else 0.04f),
                            Color.Transparent,
                            Color.White.copy(alpha = if (surface) 0.08f else 0.04f),
                        ),
                    ),
                ),
        )
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 18.dp),
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
