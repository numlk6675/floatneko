package com.floatneko.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.floatneko.mobile.data.PromptPreset
import com.floatneko.mobile.ui.i18n.LocalAppStrings
import com.floatneko.mobile.ui.theme.LocalAppPalette

@Composable
fun QuickPromptSheet(
    prompts: List<PromptPreset>,
    onInsert: (String) -> Unit,
    onSendDirect: (String) -> Unit,
    onAdd: (title: String, content: String) -> Unit,
    onDelete: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onOpenSystemPrompt: () -> Unit,
    hasActiveSystemPrompt: Boolean,
    onClose: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(272.dp)
            .background(palette.surface),
    ) {
        HorizontalDivider(color = palette.borderSubtle, thickness = 0.6.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.Bolt, null, tint = palette.accent, modifier = Modifier.size(17.dp))
            Text(
                text = strings.quickPrompts,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                modifier = Modifier.weight(1f),
            )
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (hasActiveSystemPrompt) palette.accent.copy(alpha = 0.22f) else palette.inputBg)
                    .border(
                        0.6.dp,
                        if (hasActiveSystemPrompt) palette.accent.copy(alpha = 0.55f) else palette.borderSubtle,
                        CircleShape,
                    )
                    .clickable(onClick = onOpenSystemPrompt)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(Icons.Rounded.Tune, null, tint = palette.accent, modifier = Modifier.size(13.dp))
                Text(
                    text = if (hasActiveSystemPrompt) strings.activeChatPresets else strings.chatPresets,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (hasActiveSystemPrompt) palette.accent else palette.textPrimary,
                )
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.16f))
                    .clickable { showAddDialog = true }
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(Icons.Rounded.Add, null, tint = palette.accent, modifier = Modifier.size(14.dp))
                Text(strings.newItem, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = palette.accent)
            }
            IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Close, strings.close, tint = palette.textSecondary, modifier = Modifier.size(17.dp))
            }
        }

        if (prompts.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(strings.noQuickPrompts, fontSize = 13.sp, color = palette.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.inputBg)
                            .clickable(onClick = onResetDefaults)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, null, tint = palette.accent, modifier = Modifier.size(14.dp))
                        Text(strings.restoreDefaultPrompts, fontSize = 12.sp, color = palette.textPrimary)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(prompts, key = { it.id }) { preset ->
                    val item = strings.localizePreset(preset)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.inputBg)
                            .border(0.6.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                            .clickable { onInsert(item.content) }
                            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.content.replace("\n", " "),
                                fontSize = 11.5.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { onSendDirect(item.content) },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = strings.sendNow,
                                tint = palette.accent,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(
                            onClick = { onDelete(item.id) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = strings.delete,
                                tint = palette.textSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddPresetDialog(
            dialogTitle = strings.newQuickPrompt,
            titlePlaceholder = strings.promptTitleExample,
            contentPlaceholder = strings.quickPromptPlaceholder,
            onConfirm = { title, content ->
                onAdd(title, content)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemPromptDialog(
    chatTitle: String,
    currentPrompt: String,
    presets: List<PromptPreset>,
    helperNote: String,
    onApply: (String?) -> Unit,
    onSavePreset: (title: String, content: String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    var draft by remember(currentPrompt) { mutableStateOf(currentPrompt) }
    var showSavePresetDialog by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(palette.surface)
                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(22.dp))
                .padding(18.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.systemPresets,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                    )
                    Text(
                        text = strings.chatTitleDescription.format(chatTitle),
                        fontSize = 12.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Close, strings.close, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                }
            }

            Text(
                text = helperNote,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = palette.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.inputBg)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
            )

            Text(strings.applyPreset, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.textSecondary)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                presets.forEach { original ->
                    val preset = strings.localizePreset(original)
                    val selected = draft.trim() == preset.content.trim() || draft.trim() == original.content.trim()
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) palette.accent.copy(alpha = 0.22f) else palette.inputBg)
                            .border(
                                0.75.dp,
                                if (selected) palette.accent else palette.borderSubtle,
                                CircleShape,
                            )
                            .clickable { draft = preset.content }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = preset.title,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) palette.accent else palette.textPrimary,
                        )
                        if (!preset.builtIn && preset.id != "sys_default") {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = strings.deletePreset,
                                tint = palette.textSecondary,
                                modifier = Modifier
                                    .size(13.dp)
                                    .clickable { onDeletePreset(preset.id) },
                            )
                        }
                    }
                }
            }

            Text(strings.customSystemPrompt, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.textSecondary)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 104.dp, max = 168.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.inputBg)
                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(12.dp))
                    .padding(12.dp),
            ) {
                if (draft.isEmpty()) {
                    Text(
                        text = strings.systemPromptPlaceholder,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = palette.textSecondary.copy(alpha = 0.72f),
                    )
                }
                BasicTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    textStyle = TextStyle(
                        color = palette.textPrimary,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                    ),
                    cursorBrush = SolidColor(palette.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.inputBg)
                        .border(0.6.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                        .clickable(enabled = draft.isNotBlank()) { showSavePresetDialog = true }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Rounded.BookmarkAdd,
                        null,
                        tint = if (draft.isNotBlank()) palette.accent else palette.textSecondary.copy(alpha = 0.45f),
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = strings.saveAsPreset,
                        fontSize = 12.sp,
                        color = if (draft.isNotBlank()) palette.textPrimary else palette.textSecondary.copy(alpha = 0.5f),
                    )
                }

                Spacer(Modifier.weight(1f))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.inputBg)
                        .clickable {
                            onApply(null)
                            onDismiss()
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(strings.restoreDefault, fontSize = 12.5.sp, color = palette.textSecondary)
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accent)
                        .clickable {
                            onApply(draft.trim().ifBlank { null })
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(strings.apply, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }

    if (showSavePresetDialog) {
        AddPresetDialog(
            dialogTitle = strings.saveSystemPreset,
            titlePlaceholder = strings.presetNamePlaceholder,
            contentPlaceholder = strings.systemPromptContent,
            initialContent = draft,
            onConfirm = { title, content ->
                onSavePreset(title, content)
                showSavePresetDialog = false
            },
            onDismiss = { showSavePresetDialog = false },
        )
    }
}

@Composable
private fun AddPresetDialog(
    dialogTitle: String,
    titlePlaceholder: String,
    contentPlaceholder: String,
    initialContent: String = "",
    onConfirm: (title: String, content: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf(initialContent) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(palette.surface)
                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(dialogTitle, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.inputBg)
                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                if (title.isEmpty()) {
                    Text(titlePlaceholder, fontSize = 13.sp, color = palette.textSecondary.copy(alpha = 0.7f))
                }
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    textStyle = TextStyle(color = palette.textPrimary, fontSize = 13.5.sp),
                    cursorBrush = SolidColor(palette.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 84.dp, max = 148.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.inputBg)
                    .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            ) {
                if (content.isEmpty()) {
                    Text(contentPlaceholder, fontSize = 13.sp, color = palette.textSecondary.copy(alpha = 0.7f))
                }
                BasicTextField(
                    value = content,
                    onValueChange = { content = it },
                    textStyle = TextStyle(color = palette.textPrimary, fontSize = 13.5.sp, lineHeight = 18.sp),
                    cursorBrush = SolidColor(palette.accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(strings.cancel, fontSize = 13.sp, color = palette.textSecondary)
                }
                Spacer(Modifier.width(6.dp))
                val canSave = title.isNotBlank() && content.isNotBlank()
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (canSave) palette.accent else palette.inputBg)
                        .clickable(enabled = canSave) { onConfirm(title, content) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = strings.save,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (canSave) Color.White else palette.textSecondary,
                    )
                }
            }
        }
    }
}
