package com.floatneko.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.floatneko.mobile.data.Sticker
import com.floatneko.mobile.ui.i18n.LocalAppStrings
import com.floatneko.mobile.ui.theme.LocalAppPalette

@Composable
fun StickerSheet(
    stickers: List<Sticker>,
    resolveUrl: (String) -> String,
    onSelect: (Sticker) -> Unit,
    onClose: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    val hasExtra = remember(stickers) { stickers.any { it.group != "classic" } }
    var activeGroup by remember { mutableStateOf("all") }
    var query by remember { mutableStateOf("") }

    val filtered = remember(stickers, activeGroup, query) {
        val q = query.trim().lowercase()
        when {
            q.isNotEmpty() -> stickers.filter { it.name.lowercase().contains(q) }
            activeGroup == "all" -> stickers
            else -> stickers.filter { it.group == activeGroup }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(292.dp)
            .background(palette.surface),
    ) {
        HorizontalDivider(color = palette.borderSubtle, thickness = 0.75.dp)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (hasExtra) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.inputBg)
                        .padding(3.dp),
                ) {
                    TabChip(
                        label = strings.allStickers,
                        selected = activeGroup == "all" && query.isBlank(),
                        onClick = {
                            activeGroup = "all"
                            query = ""
                        },
                    )
                    TabChip(
                        label = strings.classicStickers,
                        selected = activeGroup == "classic" && query.isBlank(),
                        onClick = {
                            activeGroup = "classic"
                            query = ""
                        },
                    )
                    TabChip(
                        label = strings.extraStickers,
                        selected = activeGroup == "extra" && query.isBlank(),
                        onClick = {
                            activeGroup = "extra"
                            query = ""
                        },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(palette.inputBg)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = null,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(15.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(strings.searchStickers, fontSize = 12.5.sp, color = palette.textSecondary)
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = palette.textPrimary, fontSize = 12.5.sp),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = strings.closeStickers,
                    tint = palette.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(filtered, key = { it.id }) { sticker ->
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(sticker) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AsyncImage(
                        model = resolveUrl(sticker.url),
                        contentDescription = sticker.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(56.dp),
                    )
                    Text(
                        text = sticker.name,
                        fontSize = 10.5.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) palette.accent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp),
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) Color.White else palette.textSecondary,
        )
    }
}
