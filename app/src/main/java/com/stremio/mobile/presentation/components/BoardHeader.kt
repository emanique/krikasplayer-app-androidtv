package com.stremio.mobile.presentation.components

import com.stremio.mobile.core.tr
import com.stremio.mobile.core.theme.TextPrimary
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stremio.mobile.core.theme.ScreenGutter
import com.stremio.mobile.data.repository.AccountProfile
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import com.stremio.mobile.core.theme.overlayTint
import com.stremio.mobile.core.theme.MutedText
import com.stremio.mobile.core.theme.clawShape

@Composable
fun BoardHeader(
    onOpenSearch: () -> Unit,
    profile: AccountProfile? = null,
    onSwitchProfile: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 11.dp, top = 6.dp, end = ScreenGutter),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StremioMark(
            modifier = Modifier
                .padding(start = 5.dp)
                .size(44.dp),
        )
        Row(
            modifier = Modifier
                .padding(start = 12.dp, end = if (profile != null) 8.dp else 0.dp)
                .weight(1f)
                .height(42.dp)
                .clip(clawShape(15.dp, 6.dp))
                .background(overlayTint(0.09f))
                .clickable(onClick = onOpenSearch)
                .padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MutedText,
                modifier = Modifier.size(20.dp),
            )
            Text(text = tr("Search"), color = MutedText, fontSize = 14.sp, maxLines = 1)
        }
        if (profile != null) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clickable(onClickLabel = tr("Switch profile"), onClick = onSwitchProfile),
                contentAlignment = Alignment.Center,
            ) {
                ProfileImage(profile.imageUrl, profile.name, 32.dp)
            }
        }
    }
}
