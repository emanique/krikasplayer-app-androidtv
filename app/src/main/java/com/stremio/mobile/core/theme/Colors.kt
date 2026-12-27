package com.stremio.mobile.core.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.shape.RoundedCornerShape

/** Shared horizontal screen gutter so Home/Discover/Library/Search align to the same left edge. */
val ScreenGutter = 16.dp

/** Space reserved at the bottom of scrollable content so the last row clears the floating bottom bar. */
val BottomBarSpace = 96.dp

// Colours of the selected theme (Settings -> Interface -> Theme).
val StremioBackground: Color get() = AppThemes.current.background
val SearchBackground: Color get() = AppThemes.current.border
val CardFallback: Color get() = AppThemes.current.card
val AccentPurple: Color get() = AppThemes.current.accent
val TextPrimary: Color get() = AppThemes.current.text
val MutedText: Color get() = AppThemes.current.run { text.copy(alpha = 0.7f).compositeOver(card) }
val GlassSurface: Color get() = AppThemes.current.border.copy(alpha = 0.72f)

/** The shell of the crab: main buttons, the open section, the play circle and the progress. */
val AccentBrush: Brush
    get() {
        val accent = AccentPurple
        val isDefault = AppThemes.current.id == "krikas"
        return Brush.verticalGradient(
            0.05f to if (isDefault) Color(0xFFFFA41B) else lerp(accent, Color.White, 0.18f),
            0.55f to if (isDefault) Color(0xFFFF7A16) else accent,
            1f to if (isDefault) Color(0xFFF9571A) else lerp(accent, Color.Black, 0.14f),
        )
    }

/** The claw: two round corners, at the top left and at the bottom right, and two short ones. */
fun clawShape(round: Dp, short: Dp) =
    RoundedCornerShape(topStart = round, topEnd = short, bottomEnd = round, bottomStart = short)

val ButtonShape = clawShape(18.dp, 7.dp)
val PosterClaw = clawShape(18.dp, 6.dp)

/** Text and icons on top of [AccentPurple]. */
val OnAccent: Color get() = if (AccentPurple.luminance() > 0.3f) Color(0xFF231208) else Color.White

/** Dialogs and bottom sheets. */
val DialogSurface: Color get() = AppThemes.current.card

/** A faint layer over the background, for buttons, tracks and borders. */
fun overlayTint(alpha: Float): Color = TextPrimary.copy(alpha = alpha)

/** Switches that are on. */
val AccentGreen = Color(0xFF4CBB8A)

// The player and the login page stay dark in every theme.
val DarkBackground = Color(0xFF17121C)
val DarkMutedText = Color(0xFFCCBEBA)
val DarkGlassSurface = Color(0xB7322732)

/** The background: the second colour of the theme only glows in the top right corner. */
val StremioBackgroundBrush: Brush
    get() = Brush.linearGradient(
        colors = AppThemes.current.run { listOf(backgroundSecondary, background, background) },
        start = Offset(Float.POSITIVE_INFINITY, 0f),
        end = Offset(0f, Float.POSITIVE_INFINITY),
    )
