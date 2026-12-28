package com.stremio.mobile.presentation.components

import com.stremio.mobile.core.tr
import com.stremio.mobile.core.theme.overlayTint
import com.stremio.mobile.core.theme.TextPrimary
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stremio.mobile.core.theme.AccentPurple
import com.stremio.mobile.core.theme.MutedText
import com.stremio.mobile.core.theme.ScreenGutter
import androidx.compose.ui.unit.TextUnit
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Alignment
import com.stremio.mobile.core.theme.OnAccent
import com.stremio.mobile.core.theme.AccentBrush
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow

@Composable
fun StremioMark(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(id = com.stremio.mobile.R.drawable.ic_stremio_mark),
        contentDescription = null,
        modifier = modifier,
    )
}

/** The app's name as in the logo: the second word is smaller, in the colour of the theme. */
@Composable
fun StremioName(fontSize: TextUnit, modifier: Modifier = Modifier, color: Color = TextPrimary) {
    Column(modifier = modifier) {
        Text(
            text = "KriKas",
            color = color,
            fontSize = fontSize,
            lineHeight = fontSize * 1.05f,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
        )
        Text(
            text = "Player",
            color = AccentPurple,
            fontSize = fontSize * 0.62f,
            lineHeight = fontSize * 0.75f,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** The mark before the title of a section. */
@Composable
fun TitleMark(height: Dp) {
    Box(
        modifier = Modifier
            .size(width = height * 0.6f, height = height * 0.72f)
            .clip(PlaySign)
            .background(AccentBrush),
    )
}

private val PlaySign = GenericShape { size, _ ->
    moveTo(0f, 0f)
    lineTo(size.width, size.height / 2)
    lineTo(0f, size.height)
    close()
}

/** The play of the logo, beside the title of a film. */
@Composable
fun PlayCircle(size: Dp) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .border(4.dp, AccentPurple.copy(alpha = 0.35f), CircleShape)
            .padding(4.dp)
            .clip(CircleShape)
            .background(AccentBrush),
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = OnAccent, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
fun SectionTitle(title: String) {
    Row(
        modifier = Modifier.padding(start = ScreenGutter, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TitleMark(20.dp)
        Text(
            text = title,
            color = TextPrimary,
            fontSize = 22.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** The label over the film in the card at the top of Home. */
@Composable
fun FeaturedLabel() {
    Text(
        text = tr("Featured"),
        color = AccentPurple,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Bold,
    )
}

/** Which film of the card is shown: one line for each. */
@Composable
fun FeaturedLines(count: Int, selected: Int, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(count) { index ->
            Box(
                modifier = Modifier
                    .size(width = 20.dp, height = 3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (index == selected) AccentPurple else Color.White.copy(alpha = 0.3f)),
            )
        }
    }
}

@Composable
fun EmptyState(message: String) {
    Text(
        text = message,
        modifier = Modifier.padding(horizontal = ScreenGutter),
        color = MutedText,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    )
}

@Composable
fun LoadingRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            color = AccentPurple,
        )
    }
}

@Composable
fun GlassPill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(overlayTint(0.24f))
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = text,
            color = TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}
