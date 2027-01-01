package com.stremio.mobile.presentation.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stremio.mobile.core.theme.DialogSurface
import com.stremio.mobile.core.theme.MutedText
import com.stremio.mobile.core.theme.TextPrimary
import com.stremio.mobile.core.tr
import com.stremio.mobile.data.model.CatalogItem

/** What can be done with a card of Continue Watching, the same as in the web player. */
class ContinueActions(
    val onPlay: (CatalogItem) -> Unit,
    val onDetails: (CatalogItem) -> Unit,
    val onDismiss: (CatalogItem) -> Unit,
) {
    internal fun onDismissing(onDismiss: (CatalogItem) -> Unit) = ContinueActions(onPlay, onDetails, onDismiss)

    internal fun entries(item: CatalogItem): List<Pair<String, () -> Unit>> = listOf(
        tr("Play") to { onPlay(item) },
        tr("Details") to { onDetails(item) },
        tr("Remove from Continue Watching") to { onDismiss(item) },
    )
}

/** Holding the card also opens its menu. */
@OptIn(ExperimentalFoundationApi::class)
internal fun Modifier.continueClickable(actions: ContinueActions?, menu: MutableState<Boolean>, onClick: () -> Unit): Modifier =
    if (actions == null) clickable(onClick = onClick) else combinedClickable(onLongClick = { menu.value = true }, onClick = onClick)

/** The three dots next to the name of a card, with their menu. */
@Composable
internal fun ContinueMenu(item: CatalogItem, actions: ContinueActions, menu: MutableState<Boolean>) {
    Box {
        Box(
            modifier = Modifier.tvSkipFocus().size(width = 28.dp, height = 20.dp).clip(CircleShape).clickable { menu.value = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.MoreVert, contentDescription = tr("More"), tint = MutedText, modifier = Modifier.size(20.dp))
        }
        DropdownMenu(
            expanded = menu.value,
            onDismissRequest = { menu.value = false },
            containerColor = DialogSurface,
        ) {
            actions.entries(item).forEach { (label, action) ->
                DropdownMenuItem(
                    text = { Text(label, color = TextPrimary, fontSize = 14.sp) },
                    onClick = {
                        menu.value = false
                        action()
                    },
                )
            }
        }
    }
}
