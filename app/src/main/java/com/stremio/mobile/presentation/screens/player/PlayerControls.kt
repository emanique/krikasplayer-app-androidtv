package com.stremio.mobile.presentation.screens.player

import com.stremio.mobile.core.tr
import androidx.compose.ui.focus.focusRequester
import com.stremio.mobile.presentation.components.tvIndicationOr
import com.stremio.mobile.presentation.components.tvSliderKeys
import com.stremio.mobile.presentation.components.LocalTvPlayRequester
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.automirrored.outlined.VolumeMute
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Audiotrack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.FastForward
import androidx.compose.material.icons.outlined.FastRewind
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.stremio.mobile.core.theme.AccentPurple
import com.stremio.mobile.core.theme.DarkMutedText
import com.stremio.mobile.data.model.Programme
import com.stremio.mobile.player.LiveWindow
import com.stremio.mobile.player.PlayerResizeMode
import com.stremio.mobile.presentation.components.LiquidGlassCard
import com.stremio.mobile.presentation.components.GlassLegibility
import com.stremio.mobile.presentation.components.LocalGlassLegibility
import com.stremio.mobile.presentation.components.StaticGlassCard
import kotlin.math.abs
import com.stremio.mobile.core.theme.AccentBrush
import com.stremio.mobile.core.theme.OnAccent

data class PlayerControlsState(
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    /** The message about it is in the middle of the screen. */
    val hasFailed: Boolean = false,
    val positionMs: Long,
    val durationMs: Long,
    val bufferedPositionMs: Long,
    val currentSpeed: Float,
    val resizeMode: PlayerResizeMode,
    val title: String,
    val showControls: Boolean,
    val hasInfoHash: Boolean,
    val isStatsVisible: Boolean,
    val canSelectSubtitles: Boolean,
    val canSelectAudio: Boolean,
    val isMuted: Boolean,
    val volumeFraction: Float,
    /** The series has a next episode. */
    val hasNextEpisode: Boolean = false,
    /** The next episode was asked for and its source is being found. */
    val isNextEpisodeLoading: Boolean = false,
    /** It is a series: its episodes can be listed. */
    val hasEpisodes: Boolean = false,
    /** A film or an episode, which can go back to its beginning. */
    val canRestart: Boolean = false,
    /** A television channel. */
    val isLive: Boolean = false,
    val live: LiveWindow? = null,
    val hasGuide: Boolean = false,
    /** What the channel is showing. */
    val programme: Programme? = null,
    val canPictureInPicture: Boolean = false,
) {
    val canSeek: Boolean get() = if (isLive) live?.isSeekable == true else durationMs > 0
    val seekStartMs: Long get() = live?.startMs ?: 0L
    val seekEndMs: Long get() = live?.endMs ?: durationMs
    val liveDelayMs: Long get() = live?.delayMs(positionMs) ?: 0L

    /** From 0 to 1, where [timeMs] is in the bar. */
    fun progressAt(timeMs: Long): Float {
        if (!canSeek) return if (isLive) 1f else 0f
        return ((timeMs - seekStartMs).toFloat() / (seekEndMs - seekStartMs)).coerceIn(0f, 1f)
    }

    fun timeAt(progress: Float): Long = seekStartMs + (progress * (seekEndMs - seekStartMs)).toLong()
}

class PlayerControlsActions(
    val onBack: () -> Unit,
    val onPlayPause: () -> Unit,
    val onSeekTo: (Long) -> Unit,
    val onSkipForward: () -> Unit,
    val onSkipBack: () -> Unit,
    val onShowSpeed: () -> Unit,
    val onCycleAspect: () -> Unit,
    val onToggleMute: () -> Unit,
    val onShowSubtitles: () -> Unit,
    val onShowAudio: () -> Unit,
    val onToggleStats: () -> Unit,
    val onNextEpisode: () -> Unit = {},
    val onShowEpisodes: () -> Unit = {},
    val onRestart: () -> Unit = {},
    val onGoLive: () -> Unit = {},
    val onShowGuide: () -> Unit = {},
    val onPictureInPicture: () -> Unit = {},
    /** What can be done with the stream outside the player. */
    val onShowOptions: () -> Unit = {},
)

@Composable
fun ClassicPlayerControls(
    state: PlayerControlsState,
    actions: PlayerControlsActions,
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
) {
    if (state.showControls) {
        Box(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xE6050510), Color.Transparent)
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color(0xE6050510))
                        )
                    )
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = actions.onBack,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color(0x33000000))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = tr("Back"),
                        tint = Color.White
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                PlayerTitle(state, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Clock()
            }

            if (!state.isBuffering && !state.hasFailed) {
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    IconButton(
                        onClick = actions.onSkipBack,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0x33000000))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FastRewind,
                            contentDescription = tr("Rewind 10s"),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = actions.onPlayPause,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(AccentBrush)
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (state.isPlaying) tr("Pause") else tr("Play"),
                            tint = OnAccent,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    IconButton(
                        onClick = actions.onSkipForward,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(0x33000000))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FastForward,
                            contentDescription = tr("Forward 10s"),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 18.dp, vertical = 18.dp)
            ) {
                PlayerTimeline(
                    state = state,
                    actions = actions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = actions.onPlayPause,
                            modifier = Modifier
                                .tvPlayTarget()
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(AccentBrush)
                        ) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (state.isPlaying) tr("Pause") else tr("Play"),
                                tint = OnAccent,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        if (state.canRestart) {
                            PlayerIconButton(
                                imageVector = Icons.Outlined.Replay,
                                contentDescription = tr("Watch from the beginning"),
                                enabled = true,
                                onClick = actions.onRestart,
                            )
                        }

                        if (state.hasNextEpisode) {
                            IconButton(
                                onClick = actions.onNextEpisode,
                                enabled = !state.isNextEpisodeLoading,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SkipNext,
                                    contentDescription = tr("Next episode"),
                                    tint = if (state.isNextEpisodeLoading) DarkMutedText else Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        if (state.hasEpisodes) {
                            TextButton(
                                onClick = actions.onShowEpisodes,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VideoLibrary,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tr("Episodes"),
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (state.hasGuide) {
                            TextButton(
                                onClick = actions.onShowGuide,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                modifier = Modifier.height(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CalendarMonth,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tr("Guide"),
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        IconButton(
                            onClick = actions.onToggleMute,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                        ) {
                            Icon(
                                imageVector = volumeIcon(state),
                                contentDescription = tr("Mute Toggle"),
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (state.hasInfoHash) {
                            IconButton(
                                onClick = actions.onToggleStats,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (state.isStatsVisible) AccentPurple else Color.Transparent)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = tr("Torrent Stats"),
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        TextButton(
                            onClick = actions.onShowSpeed,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Speed,
                                contentDescription = tr("Playback Speed"),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = speedLabel(state.currentSpeed),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        PlayerIconButton(
                            imageVector = Icons.Outlined.Subtitles,
                            contentDescription = tr("Subtitles"),
                            enabled = state.canSelectSubtitles,
                            onClick = actions.onShowSubtitles,
                        )

                        PlayerIconButton(
                            imageVector = Icons.Outlined.Audiotrack,
                            contentDescription = tr("Audio Tracks"),
                            enabled = state.canSelectAudio,
                            onClick = actions.onShowAudio,
                        )

                        TextButton(
                            onClick = actions.onCycleAspect,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AspectRatio,
                                contentDescription = tr("Aspect Ratio"),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = resizeLabel(state.resizeMode),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (state.canPictureInPicture) {
                            PlayerIconButton(
                                imageVector = Icons.Outlined.PictureInPictureAlt,
                                contentDescription = tr("Picture in picture"),
                                enabled = true,
                                onClick = actions.onPictureInPicture,
                            )
                        }

                        PlayerIconButton(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = tr("More"),
                            enabled = true,
                            onClick = actions.onShowOptions,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ModernPlayerControls(
    state: PlayerControlsState,
    actions: PlayerControlsActions,
    backdrop: LayerBackdrop?,
    glassEffectsMode: String,
    hapticsEnabled: Boolean = true,
    hapticsIntensity: String = "Medium",
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current

    if (state.showControls) {
        CompositionLocalProvider(LocalGlassLegibility provides GlassLegibility.mediaOverlay()) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xE60A0A14), Color.Transparent, Color(0xE60A0A14))
                        )
                    )
            ) {
                ModernTopPill(
                    state = state,
                    actions = actions,
                    backdrop = backdrop,
                    glassEffectsMode = glassEffectsMode,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                )

                if (!state.isBuffering && !state.hasFailed) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.canRestart) {
                            SpringGlassIconButton(
                                imageVector = Icons.Outlined.Replay,
                                contentDescription = tr("Watch from the beginning"),
                                backdrop = backdrop,
                                glassEffectsMode = glassEffectsMode,
                                size = 38,
                                onClick = actions.onRestart,
                            )
                        }

                        SpringGlassIconButton(
                            imageVector = Icons.Outlined.FastRewind,
                            contentDescription = tr("Rewind 10s"),
                            backdrop = backdrop,
                            glassEffectsMode = glassEffectsMode,
                            size = 38,
                            onClick = {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(
                                        if (hapticsIntensity == "Light") HapticFeedbackType.TextHandleMove
                                        else HapticFeedbackType.LongPress
                                    )
                                }
                                actions.onSkipBack()
                            },
                        )

                    val glowColor = if (state.isPlaying) Color(0x338B5CF6) else Color(0x3310B981)
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .drawBehind {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(glowColor, Color.Transparent),
                                        center = center,
                                        radius = size.width / 2
                                    ),
                                    radius = size.width / 2
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        PlayerGlassCard(
                            backdrop = backdrop,
                            glassEffectsMode = glassEffectsMode,
                            cornerRadius = 999.dp,
                            modifier = Modifier.size(58.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clip(CircleShape)
                                    .background(AccentBrush)
                                    .tvPlayTarget()
                                    .clickable(onClick = {
                                        if (hapticsEnabled) {
                                            haptic.performHapticFeedback(
                                                if (hapticsIntensity == "Light") HapticFeedbackType.TextHandleMove
                                                else HapticFeedbackType.LongPress
                                            )
                                        }
                                        actions.onPlayPause()
                                    }),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (state.isPlaying) tr("Pause") else tr("Play"),
                                    tint = OnAccent,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    }

                    SpringGlassIconButton(
                        imageVector = Icons.Outlined.FastForward,
                        contentDescription = tr("Forward 10s"),
                        backdrop = backdrop,
                        glassEffectsMode = glassEffectsMode,
                        size = 38,
                        onClick = {
                            if (hapticsEnabled) {
                                haptic.performHapticFeedback(
                                    if (hapticsIntensity == "Light") HapticFeedbackType.TextHandleMove
                                    else HapticFeedbackType.LongPress
                                )
                            }
                            actions.onSkipForward()
                        },
                    )

                    if (state.hasNextEpisode) {
                        SpringGlassIconButton(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = tr("Next episode"),
                            backdrop = backdrop,
                            glassEffectsMode = glassEffectsMode,
                            size = 38,
                            onClick = {
                                if (hapticsEnabled) {
                                    haptic.performHapticFeedback(
                                        if (hapticsIntensity == "Light") HapticFeedbackType.TextHandleMove
                                        else HapticFeedbackType.LongPress
                                    )
                                }
                                actions.onNextEpisode()
                            },
                        )
                    }
                    }
                }
    
                PlayerGlassCard(
                    backdrop = backdrop,
                    glassEffectsMode = glassEffectsMode,
                    cornerRadius = 30.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                        .fillMaxWidth()
                        .heightIn(min = 64.dp),
                ) {
                    // Just the scrubber here — keeping this card short so it can't creep down
                    // into the video's own subtitle row. Everything else (including Subtitles
                    // and Audio) lives in the top pill's overflow menu.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        ModernTimeline(
                            state = state,
                            actions = actions,
                            hapticsEnabled = hapticsEnabled,
                            hapticsIntensity = hapticsIntensity,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModernTopPill(
    state: PlayerControlsState,
    actions: PlayerControlsActions,
    backdrop: LayerBackdrop?,
    glassEffectsMode: String,
    modifier: Modifier = Modifier,
) {
    // iOS 27 Liquid Glass favors a quiet, content-led chrome: back + title + a single
    // overflow affordance. No clock/battery chip (the system status bar already owns that
    // when revealed) and no duplicate controls — every action lives in exactly one place.
    var moreExpanded by remember { mutableStateOf(false) }

    PlayerGlassCard(
        backdrop = backdrop,
        glassEffectsMode = glassEffectsMode,
        cornerRadius = 999.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 6.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = actions.onBack, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = tr("Back"),
                    tint = Color.White,
                )
            }
            PlayerTitle(
                state,
                fontSize = 14.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
            )
            Clock()

            Box {
                IconButton(onClick = { moreExpanded = true }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = tr("More"),
                        tint = Color.White,
                    )
                }
                DropdownMenu(
                    expanded = moreExpanded,
                    onDismissRequest = { moreExpanded = false },
                    modifier = Modifier.background(Color(0xEE141422)),
                ) {
                    if (state.hasGuide) {
                        DropdownMenuItem(
                            text = { Text(tr("Guide"), color = Color.White) },
                            leadingIcon = {
                                Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = Color.White)
                            },
                            onClick = {
                                moreExpanded = false
                                actions.onShowGuide()
                            },
                        )
                    }
                    if (state.hasEpisodes) {
                        DropdownMenuItem(
                            text = { Text(tr("Episodes"), color = Color.White) },
                            leadingIcon = {
                                Icon(Icons.Outlined.VideoLibrary, contentDescription = null, tint = Color.White)
                            },
                            onClick = {
                                moreExpanded = false
                                actions.onShowEpisodes()
                            },
                        )
                    }
                    if (state.canSelectSubtitles) {
                        DropdownMenuItem(
                            text = { Text(tr("Subtitles"), color = Color.White) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Subtitles, contentDescription = null, tint = Color.White)
                            },
                            onClick = {
                                moreExpanded = false
                                actions.onShowSubtitles()
                            },
                        )
                    }
                    if (state.canSelectAudio) {
                        DropdownMenuItem(
                            text = { Text(tr("Audio Tracks"), color = Color.White) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Audiotrack, contentDescription = null, tint = Color.White)
                            },
                            onClick = {
                                moreExpanded = false
                                actions.onShowAudio()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(tr("Speed: %s", speedLabel(state.currentSpeed)), color = Color.White) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Speed, contentDescription = null, tint = Color.White)
                        },
                        onClick = {
                            moreExpanded = false
                            actions.onShowSpeed()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(tr("Aspect: %s", resizeLabel(state.resizeMode)), color = Color.White) },
                        leadingIcon = {
                            Icon(Icons.Outlined.AspectRatio, contentDescription = null, tint = Color.White)
                        },
                        onClick = {
                            moreExpanded = false
                            actions.onCycleAspect()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(if (state.isMuted) tr("Unmute") else tr("Mute"), color = Color.White) },
                        leadingIcon = {
                            Icon(volumeIcon(state), contentDescription = null, tint = Color.White)
                        },
                        onClick = {
                            moreExpanded = false
                            actions.onToggleMute()
                        },
                    )
                    if (state.canPictureInPicture) {
                        DropdownMenuItem(
                            text = { Text(tr("Picture in picture"), color = Color.White) },
                            leadingIcon = {
                                Icon(Icons.Outlined.PictureInPictureAlt, contentDescription = null, tint = Color.White)
                            },
                            onClick = {
                                moreExpanded = false
                                actions.onPictureInPicture()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(tr("Stream options"), color = Color.White) },
                        leadingIcon = {
                            Icon(Icons.Outlined.Link, contentDescription = null, tint = Color.White)
                        },
                        onClick = {
                            moreExpanded = false
                            actions.onShowOptions()
                        },
                    )
                    if (state.hasInfoHash) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (state.isStatsVisible) tr("Hide statistics") else tr("Show statistics"),
                                    color = Color.White,
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Outlined.Info, contentDescription = null, tint = Color.White)
                            },
                            onClick = {
                                moreExpanded = false
                                actions.onToggleStats()
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerTimeline(
    state: PlayerControlsState,
    actions: PlayerControlsActions,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.isLive) {
            LiveLabel(state, state.liveDelayMs)
        } else {
            Text(
                text = formatTime(state.positionMs),
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.width(58.dp),
                textAlign = TextAlign.Center,
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(26.dp),
            contentAlignment = Alignment.Center,
        ) {
            TimelineTrack(
                bufferedProgress = if (state.isLive) 0f else state.progressAt(state.bufferedPositionMs),
                modifier = Modifier.fillMaxWidth(),
            )
            Slider(
                value = if (state.liveDelayMs == 0L && state.isLive) 1f else state.progressAt(state.positionMs),
                enabled = state.canSeek,
                onValueChange = { actions.onSeekTo(state.timeAt(it)) },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = AccentPurple,
                    inactiveTrackColor = Color.Transparent,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                    disabledThumbColor = Color.Transparent,
                    disabledActiveTrackColor = AccentPurple,
                    disabledInactiveTrackColor = Color.Transparent,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .tvSliderKeys(onLeft = actions.onSkipBack, onRight = actions.onSkipForward),
            )
        }

        if (state.isLive) {
            GoLiveButton(state, actions)
        } else {
            TimeLabel(state.positionMs, state, modifier = Modifier.padding(horizontal = 8.dp))
        }
    }
}

@Composable
private fun ModernTimeline(
    state: PlayerControlsState,
    actions: PlayerControlsActions,
    hapticsEnabled: Boolean = true,
    hapticsIntensity: String = "Medium",
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val duration = (state.seekEndMs - state.seekStartMs).coerceAtLeast(1L)
    val liveProgress = if (state.isLive && state.liveDelayMs == 0L) 1f else state.progressAt(state.positionMs)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(liveProgress) }
    val displayProgress = if (isScrubbing) scrubProgress else liveProgress
    val displayPosition = state.timeAt(displayProgress)

    val step = remember(duration) {
        when {
            duration < 5 * 60 * 1000L -> 5000L // 5 seconds
            duration < 30 * 60 * 1000L -> 15000L // 15 seconds
            duration < 120 * 60 * 1000L -> 60000L // 1 minute
            else -> 120000L // 2 minutes
        }
    }
    var lastTriggeredStep by remember { mutableStateOf(-1L) }

    LaunchedEffect(liveProgress, isScrubbing) {
        if (!isScrubbing) {
            lastTriggeredStep = displayPosition / step
        }
    }

    Column(modifier = modifier) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                contentAlignment = Alignment.Center,
            ) {
                TimelineTrack(
                    progress = displayProgress,
                    bufferedProgress = if (state.isLive) 0f else state.progressAt(state.bufferedPositionMs),
                    showThumb = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Slider(
                    value = displayProgress,
                    enabled = state.canSeek,
                    onValueChange = {
                        isScrubbing = true
                        scrubProgress = it
                        actions.onSeekTo(state.timeAt(it))

                        val currentStep = state.timeAt(it) / step
                        if (currentStep != lastTriggeredStep) {
                            lastTriggeredStep = currentStep
                            if (hapticsEnabled && hapticsIntensity != "Light") {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                        }
                    },
                    onValueChangeFinished = {
                        isScrubbing = false
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.Transparent,
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent,
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent,
                        disabledThumbColor = Color.Transparent,
                        disabledActiveTrackColor = Color.Transparent,
                        disabledInactiveTrackColor = Color.Transparent,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvSliderKeys(onLeft = actions.onSkipBack, onRight = actions.onSkipForward),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (state.isLive) {
                LiveLabel(state, state.live?.delayMs(displayPosition) ?: 0L)
                GoLiveButton(state, actions)
            } else {
                Text(
                    text = formatTime(displayPosition),
                    color = Color.White.copy(alpha = 0.76f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                TimeLabel(displayPosition, state)
            }
        }
    }
}

/** For a channel, the programme that is on comes first. */
@Composable
private fun PlayerTitle(state: PlayerControlsState, fontSize: TextUnit, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = state.programme?.title ?: state.title,
            color = Color.White,
            fontSize = fontSize,
            lineHeight = fontSize * 1.2f,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (state.programme != null) {
            Text(
                text = "${state.title} • ${timeOfDay(state.programme.startMs)} - ${timeOfDay(state.programme.endMs)}",
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 11.sp,
                lineHeight = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Clock() {
    val now by rememberNow()
    Text(
        text = timeOfDay(now),
        color = Color.White.copy(alpha = 0.85f),
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(horizontal = 8.dp),
    )
}

/** Says that it is live, or how far behind it is. */
@Composable
private fun LiveLabel(state: PlayerControlsState, delayMs: Long) {
    if (delayMs > 0L) {
        Text(
            text = "-" + formatShortTime(delayMs),
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    } else {
        Box(modifier = Modifier.padding(horizontal = 8.dp)) {
            LiveBadge(isAtEdge = state.isPlaying)
        }
    }
}

@Composable
private fun GoLiveButton(state: PlayerControlsState, actions: PlayerControlsActions) {
    if (!state.canSeek || (state.liveDelayMs == 0L && (state.isPlaying || state.isBuffering))) return
    TextButton(
        onClick = actions.onGoLive,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        modifier = Modifier.height(30.dp),
    ) {
        Text(text = tr("Go live"), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

private enum class TimeLabelMode { DURATION, REMAINING, ENDS_AT }

/** A touch goes from the duration to what is left, and to the time at which it ends. */
@Composable
private fun TimeLabel(positionMs: Long, state: PlayerControlsState, modifier: Modifier = Modifier) {
    var mode by rememberSaveable { mutableStateOf(TimeLabelMode.DURATION) }
    val remainingMs = (state.durationMs - positionMs).coerceAtLeast(0L)
    Text(
        text = when (mode) {
            TimeLabelMode.DURATION -> formatTime(state.durationMs)
            TimeLabelMode.REMAINING -> "-" + formatTime(remainingMs)
            TimeLabelMode.ENDS_AT -> {
                val now by rememberNow()
                tr("Ends at %s", timeOfDay(now + (remainingMs / state.currentSpeed.coerceAtLeast(0.1f)).toLong()))
            }
        },
        color = Color.White.copy(alpha = 0.8f),
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable { mode = TimeLabelMode.entries[(mode.ordinal + 1) % TimeLabelMode.entries.size] }
            .padding(horizontal = 4.dp, vertical = 2.dp),
    )
}

@Composable
private fun TimelineTrack(
    bufferedProgress: Float,
    modifier: Modifier = Modifier,
    progress: Float = 0f,
    showThumb: Boolean = false,
) {
    Canvas(
        modifier = modifier
            .height(12.dp),
    ) {
        val trackHeight = 4.dp.toPx()
        val glowHeight = 8.dp.toPx()
        val thumbRadius = 10.dp.toPx()
        val startX = thumbRadius
        val trackWidth = size.width - (thumbRadius * 2)
        val centerY = size.height / 2
        // Modern "wave" gradient: a richer multi-stop sweep instead of a flat two-tone fill.
        val gradient = Brush.horizontalGradient(
            colors = listOf(Color(0xFFFFA41B), Color(0xFFFF7A16), Color(0xFFF9571A))
        )
        
        // Background track
        drawRoundRect(
            color = Color(0x26FFFFFF),
            topLeft = Offset(startX, centerY - trackHeight / 2),
            size = Size(trackWidth, trackHeight),
            cornerRadius = CornerRadius(trackHeight / 2),
        )
        
        // Buffer track
        drawRoundRect(
            color = Color(0x4DFFFFFF),
            topLeft = Offset(startX, centerY - trackHeight / 2),
            size = Size(trackWidth * bufferedProgress, trackHeight),
            cornerRadius = CornerRadius(trackHeight / 2),
        )

        if (progress > 0f) {
            // Glow track underlay (15% opacity, taller height)
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFFFFA41B).copy(alpha = 0.15f),
                        Color(0xFFFF7A16).copy(alpha = 0.15f),
                        Color(0xFFF9571A).copy(alpha = 0.15f),
                    )
                ),
                topLeft = Offset(startX, centerY - glowHeight / 2),
                size = Size(trackWidth * progress, glowHeight),
                cornerRadius = CornerRadius(glowHeight / 2),
            )

            // Active progress track
            drawRoundRect(
                brush = gradient,
                topLeft = Offset(startX, centerY - trackHeight / 2),
                size = Size(trackWidth * progress, trackHeight),
                cornerRadius = CornerRadius(trackHeight / 2),
            )
        }

        if (showThumb) {
            val handleWidth = 18.dp.toPx()
            val handleHeight = 8.dp.toPx()
            val handleX = (startX + trackWidth * progress - handleWidth / 2)
                .coerceIn(startX - handleWidth / 2, startX + trackWidth - handleWidth / 2)

            drawRoundRect(
                color = Color.White.copy(alpha = 0.96f),
                topLeft = Offset(handleX, centerY - handleHeight / 2),
                size = Size(handleWidth, handleHeight),
                cornerRadius = CornerRadius(handleHeight / 2),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.55f),
                topLeft = Offset(handleX + handleWidth * 0.18f, centerY - handleHeight * 0.42f),
                size = Size(handleWidth * 0.64f, handleHeight * 0.18f),
                cornerRadius = CornerRadius(handleHeight * 0.09f),
            )
        }
    }
}

@Composable
private fun PlayerIconButton(
    imageVector: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp)),
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = if (enabled) Color.White else DarkMutedText,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Focused by the remote control when the controls appear. */
@Composable
private fun Modifier.tvPlayTarget(): Modifier =
    LocalTvPlayRequester.current?.let { focusRequester(it) } ?: this

@Composable
private fun SpringGlassIconButton(
    imageVector: ImageVector,
    contentDescription: String,
    backdrop: LayerBackdrop?,
    glassEffectsMode: String,
    size: Int,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 650f),
        label = "glassIconScale",
    )
    PlayerGlassCard(
        backdrop = backdrop,
        glassEffectsMode = glassEffectsMode,
        cornerRadius = 999.dp,
        modifier = Modifier
            .size(size.dp)
            .scale(scale),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(CircleShape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = tvIndicationOr(null),
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                tint = Color.White,
                modifier = Modifier.size((size * 0.52f).dp),
            )
        }
    }
}

@Composable
private fun PlayerGlassCard(
    backdrop: LayerBackdrop?,
    glassEffectsMode: String,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    if (backdrop != null && glassEffectsMode != "static") {
        LiquidGlassCard(
            backdrop = backdrop,
            modifier = modifier,
            cornerRadius = cornerRadius,
            content = content,
        )
    } else {
        StaticGlassCard(
            modifier = modifier,
            cornerRadius = cornerRadius,
            content = content,
        )
    }
}


private fun volumeIcon(state: PlayerControlsState): ImageVector {
    return if (state.isMuted || state.volumeFraction == 0f) {
        Icons.AutoMirrored.Outlined.VolumeMute
    } else if (state.volumeFraction < 0.5f) {
        Icons.AutoMirrored.Outlined.VolumeDown
    } else {
        Icons.AutoMirrored.Outlined.VolumeUp
    }
}

private fun resizeLabel(mode: PlayerResizeMode): String = when (mode) {
    PlayerResizeMode.FIT -> tr("Fit")
    PlayerResizeMode.STRETCH -> tr("Stretch")
    PlayerResizeMode.ZOOM -> tr("Zoom")
}

private fun formatTime(ms: Long): String {
    val totalSecs = ms / 1000
    val hours = totalSecs / 3600
    val mins = (totalSecs % 3600) / 60
    val secs = totalSecs % 60
    return if (hours > 0) {
        String.format("%02d:%02d:%02d", hours, mins, secs)
    } else {
        String.format("%02d:%02d", mins, secs)
    }
}

/** Without the zeros at the front: 0:20, 1:05. */
private fun formatShortTime(ms: Long): String {
    val seconds = (ms + 500) / 1000
    return String.format("%d:%02d", seconds / 60, seconds % 60)
}
