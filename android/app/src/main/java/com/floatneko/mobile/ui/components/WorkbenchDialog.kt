package com.floatneko.mobile.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.floatneko.mobile.data.ChatUiState
import com.floatneko.mobile.data.DesktopEvent
import com.floatneko.mobile.data.TodoNote
import com.floatneko.mobile.data.WorkbenchTab
import com.floatneko.mobile.ui.i18n.LocalAppStrings
import com.floatneko.mobile.ui.theme.LocalAppPalette
import java.text.DateFormat
import java.util.Date

@Composable
fun WorkbenchDialog(
    state: ChatUiState,
    onSelectTab: (WorkbenchTab) -> Unit,
    onClearNotices: () -> Unit,
    onDeleteNotice: (String) -> Unit,
    onConvertToTodo: (DesktopEvent) -> Unit,
    onAddTodo: (String) -> Unit,
    onToggleTodo: (TodoNote) -> Unit,
    onEditTodo: (String, String) -> Unit,
    onDeleteTodo: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    var draft by rememberSaveable { mutableStateOf("") }
    var editId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCompleted by rememberSaveable { mutableStateOf(true) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().background(palette.canvas)
                .statusBarsPadding().navigationBarsPadding().imePadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().background(palette.surface)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, strings.back, tint = palette.textPrimary)
                }
                Text(
                    text = strings.workbenchTitle,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (state.workbenchTab == WorkbenchTab.NOTICES && state.desktopEvents.isNotEmpty()) {
                    TextButton(onClick = onClearNotices) {
                        Text(strings.clearAllNotices, color = palette.accent)
                    }
                }
            }
            HorizontalDivider(color = palette.borderSubtle, thickness = 0.6.dp)
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth()
                    .background(palette.surface, CircleShape).padding(4.dp).selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                WorkbenchTabPill(
                    label = strings.desktopNoticesTab,
                    count = state.desktopEvents.size,
                    selected = state.workbenchTab == WorkbenchTab.NOTICES,
                    onClick = { onSelectTab(WorkbenchTab.NOTICES) },
                    modifier = Modifier.weight(1f),
                )
                WorkbenchTabPill(
                    label = strings.todoNotesTab,
                    count = state.pendingTodoCount,
                    selected = state.workbenchTab == WorkbenchTab.TODOS,
                    onClick = { onSelectTab(WorkbenchTab.TODOS) },
                    modifier = Modifier.weight(1f),
                )
            }

            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (state.workbenchTab) {
                    WorkbenchTab.NOTICES -> if (state.desktopEvents.isEmpty()) {
                        WorkbenchEmptyState(Icons.Rounded.NotificationsNone, strings.noDesktopNotices, strings.noDesktopNoticesHint)
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.desktopEvents, key = { it.id }) { notice ->
                                DesktopNoticeCard(
                                    notice,
                                    onConvert = { onConvertToTodo(notice) },
                                    onDelete = { onDeleteNotice(notice.id) },
                                )
                            }
                        }
                    }

                    WorkbenchTab.TODOS -> TodoNotesTab(
                        notes = state.todos,
                        draft = draft,
                        onDraftChange = { draft = it },
                        onAdd = {
                            if (draft.isNotBlank()) {
                                onAddTodo(draft)
                                draft = ""
                            }
                        },
                        showCompleted = showCompleted,
                        onToggleCompleted = { showCompleted = !showCompleted },
                        onToggle = onToggleTodo,
                        onEdit = { editId = it },
                        onDelete = onDeleteTodo,
                    )
                }
            }

            AnimatedVisibility(state.toast.isNotBlank(), modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(
                    text = state.toast,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        .background(palette.surfaceElevated, CircleShape)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }

    val note = state.todos.firstOrNull { it.id == editId }
    if (note != null && state.workbenchTab == WorkbenchTab.TODOS) {
        EditTodoDialog(
            note = note,
            onDismiss = { editId = null },
            onSave = {
                onEditTodo(note.id, it)
                editId = null
            },
        )
    }
}

@Composable
private fun WorkbenchTabPill(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalAppPalette.current
    val background by animateColorAsState(
        if (selected) palette.accent.copy(alpha = 0.18f) else Color.Transparent,
        tween(200),
        label = "Workbench tab background",
    )
    val textColor = if (selected) palette.accent else palette.textSecondary
    Row(
        modifier = modifier.clip(CircleShape).background(background)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = textColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(
            count.toString(),
            color = textColor,
            fontSize = 11.sp,
            modifier = Modifier.background(palette.accent.copy(alpha = 0.12f), CircleShape)
                .padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}

@Composable
private fun DesktopNoticeCard(notice: DesktopEvent, onConvert: () -> Unit, onDelete: () -> Unit) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    val statusColor = when {
        notice.isError && palette.isLight -> Color(0xFFBE123C)
        notice.isError -> Color(0xFFFB7185)
        palette.isLight -> Color(0xFF047857)
        else -> Color(0xFF34D399)
    }
    Surface(shape = RoundedCornerShape(16.dp), color = palette.surfaceElevated) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 10.dp, top = 14.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (notice.isError) strings.desktopNoticeErrorBadge else strings.desktopNoticeDoneBadge,
                    color = statusColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.background(statusColor.copy(alpha = 0.14f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
                Text(
                    notice.projectName,
                    modifier = Modifier.weight(1f),
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, strings.locale)
                        .format(Date(notice.createdAt)),
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                )
            }
            Text(
                notice.summary.ifBlank { notice.title.ifBlank { strings.desktopNoticeDefaultBody } },
                color = palette.textPrimary,
                fontSize = 15.sp,
                lineHeight = 21.sp,
            )
            if (notice.summary.isNotBlank() && notice.title.isNotBlank() && notice.title != notice.summary) {
                Text(notice.title, color = palette.textSecondary, fontSize = 12.sp)
            }
            HorizontalDivider(color = palette.borderSubtle)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    onClick = onConvert,
                    shape = CircleShape,
                    color = palette.accent.copy(alpha = 0.13f),
                    contentColor = palette.accent,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.AddTask, null, modifier = Modifier.size(16.dp))
                        Text(strings.addToTodo, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Box(Modifier.weight(1f))
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, strings.delete, tint = palette.textSecondary, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun TodoNotesTab(
    notes: List<TodoNote>,
    draft: String,
    onDraftChange: (String) -> Unit,
    onAdd: () -> Unit,
    showCompleted: Boolean,
    onToggleCompleted: () -> Unit,
    onToggle: (TodoNote) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val palette = LocalAppPalette.current
    val strings = LocalAppStrings.current
    val (completed, pending) = notes.partition { it.done }
    Column(Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            shape = RoundedCornerShape(16.dp),
            color = palette.surfaceElevated,
        ) {
            Row(
                modifier = Modifier.padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = onDraftChange,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(strings.todoPlaceholder, fontSize = 14.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onAdd() }),
                    shape = RoundedCornerShape(12.dp),
                )
                Surface(
                    onClick = onAdd,
                    enabled = draft.isNotBlank(),
                    shape = CircleShape,
                    color = palette.accent.copy(alpha = if (draft.isNotBlank()) 0.22f else 0.08f),
                    contentColor = palette.accent,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, strings.addTodo)
                    }
                }
            }
        }

        if (notes.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                WorkbenchEmptyState(Icons.Rounded.Checklist, strings.noTodos, strings.noTodosHint)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(pending, key = { it.id }) { note ->
                    TodoNoteRow(note, { onToggle(note) }, { onEdit(note.id) }, { onDelete(note.id) })
                }
                if (completed.isNotEmpty()) {
                    item(contentType = "completed header") {
                        val rotation by animateFloatAsState(
                            if (showCompleted) 180f else 0f,
                            label = "Completed notes chevron",
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button, onClick = onToggleCompleted)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                strings.completedTodosSection.format(completed.size),
                                modifier = Modifier.weight(1f),
                                color = palette.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Icon(
                                Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                tint = palette.textSecondary,
                                modifier = Modifier.rotate(rotation),
                            )
                        }
                    }
                    if (showCompleted) {
                        items(completed, key = { it.id }) { note ->
                            TodoNoteRow(note, { onToggle(note) }, { onEdit(note.id) }, { onDelete(note.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodoNoteRow(note: TodoNote, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val palette = LocalAppPalette.current
    val strings = LocalAppStrings.current
    Surface(shape = RoundedCornerShape(14.dp), color = palette.surfaceElevated) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(48.dp).clip(CircleShape)
                    .toggleable(value = note.done, role = Role.Checkbox, onValueChange = { onToggle() })
                    .semantics { contentDescription = note.text },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (note.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (note.done) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = note.text,
                modifier = Modifier.weight(1f).clickable(
                    role = Role.Button,
                    onClickLabel = strings.editTodoTitle,
                    onClick = onEdit,
                ).padding(vertical = 12.dp),
                color = if (note.done) palette.textSecondary else palette.textPrimary,
                fontSize = 15.sp,
                textDecoration = if (note.done) TextDecoration.LineThrough else TextDecoration.None,
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, strings.delete, tint = palette.textSecondary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun EditTodoDialog(note: TodoNote, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    var text by rememberSaveable(note.id) { mutableStateOf(note.text) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        title = { Text(strings.editTodoTitle, color = palette.textPrimary) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 6,
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(text) }, enabled = text.isNotBlank()) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        },
    )
}

@Composable
private fun WorkbenchEmptyState(icon: ImageVector, title: String, hint: String) {
    val palette = LocalAppPalette.current
    Column(
        modifier = Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier.size(52.dp).background(palette.accent.copy(alpha = 0.13f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(26.dp))
        }
        Text(title, color = palette.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(hint, color = palette.textSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
    }
}
