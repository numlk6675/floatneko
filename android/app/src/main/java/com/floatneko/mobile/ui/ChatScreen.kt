package com.floatneko.mobile.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.floatneko.mobile.BuildConfig
import com.floatneko.mobile.R
import com.floatneko.mobile.data.AppTheme
import com.floatneko.mobile.data.ChatMessage
import com.floatneko.mobile.data.ChatState
import com.floatneko.mobile.data.ChatThread
import com.floatneko.mobile.data.ChatUiState
import com.floatneko.mobile.data.ChatViewModel
import com.floatneko.mobile.data.ConnectionMode
import com.floatneko.mobile.data.DesktopEvent
import com.floatneko.mobile.data.DiscoveredMode
import com.floatneko.mobile.data.MAX_CHAT_TITLE_LENGTH
import com.floatneko.mobile.data.PermissionRequest
import com.floatneko.mobile.data.StreamingBubble
import com.floatneko.mobile.data.WorkbenchTab
import com.floatneko.mobile.data.formatFileSize
import com.floatneko.mobile.service.FileDownloader
import com.floatneko.mobile.service.TextPreviewResult
import com.floatneko.mobile.ui.components.FormattedMessageBody
import com.floatneko.mobile.ui.components.MessageBubbleItem
import com.floatneko.mobile.ui.components.PairingDialog
import com.floatneko.mobile.ui.components.QuickPromptSheet
import com.floatneko.mobile.ui.components.SettingsDialog
import com.floatneko.mobile.ui.components.StickerSheet
import com.floatneko.mobile.ui.components.SystemPromptDialog
import com.floatneko.mobile.ui.components.WorkbenchDialog
import com.floatneko.mobile.ui.components.copyToClipboard
import com.floatneko.mobile.ui.components.formatClock
import com.floatneko.mobile.ui.i18n.AppStrings
import com.floatneko.mobile.ui.i18n.LocalAppStrings
import com.floatneko.mobile.ui.i18n.resolveAppStrings
import com.floatneko.mobile.ui.theme.LocalAppPalette
import com.floatneko.mobile.ui.theme.TelegramWallpaper
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private fun dayKey(ts: Long): Int {
    val c = Calendar.getInstance().apply { timeInMillis = ts }
    return c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)
}

private fun formatDayDivider(ts: Long, strings: AppStrings): String {
    val now = LocalDate.now()
    val date = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDate()
    val chinese = strings.locale.language == "zh"
    return when {
        date == now -> strings.today
        date == now.minusDays(1) -> strings.yesterday
        date.year == now.year -> SimpleDateFormat(if (chinese) "M月d日" else "MMM d", strings.locale).format(Date(ts))
        else -> SimpleDateFormat(if (chinese) "yyyy年M月d日" else "MMM d, yyyy", strings.locale).format(Date(ts))
    }
}

private val fallbackModes = listOf("default", "accept-edits", "auto", "plan").map { DiscoveredMode(it, it) }

private data class ImageMedia(val url: String, val name: String, val mime: String?)

private data class FileMedia(val url: String, val name: String, val mime: String?, val sizeBytes: Long?)

@Composable
fun ChatScreen(viewModel: ChatViewModel) {
    val state by viewModel.uiState.collectAsState()
    val configuration = LocalConfiguration.current
    val strings = remember(state.language, configuration) { resolveAppStrings(state.language) }
    CompositionLocalProvider(LocalAppStrings provides strings) {
        ChatScreenContent(viewModel, state)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatScreenContent(viewModel: ChatViewModel, state: ChatUiState) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    var stickerOpen by remember { mutableStateOf(false) }
    var quickPromptOpen by remember { mutableStateOf(false) }
    var showSystemPromptDialog by remember { mutableStateOf(false) }
    var pendingInsert by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }
    var chatToDelete by rememberSaveable { mutableStateOf<String?>(null) }
    var chatToRename by rememberSaveable { mutableStateOf<String?>(null) }
    var showModePicker by rememberSaveable { mutableStateOf(false) }
    var lightboxMedia by remember { mutableStateOf<ImageMedia?>(null) }
    var imageActions by remember { mutableStateOf<Pair<ImageMedia, ChatMessage>?>(null) }
    var selectedFile by remember { mutableStateOf<FileMedia?>(null) }
    var previewingFile by remember { mutableStateOf<FileMedia?>(null) }
    val modes = state.meta?.modes.orEmpty().ifEmpty { fallbackModes }
    val modeId = state.activeChat?.mode ?: state.meta?.defaultMode ?: "default"
    val modeName = strings.modeLabel(modeId, modes.firstOrNull { it.id == modeId }?.name)
    val saveImage: (ImageMedia) -> Unit = { media ->
        viewModel.downloadAttachment(context, media.url, media.name, media.mime, saveToGallery = true, openAfter = false)
    }
    val legacySave = state.legacyAttachmentSaves.firstOrNull()
    var launchedSavePath by rememberSaveable { mutableStateOf<String?>(null) }
    val legacySaveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        viewModel.finishLegacyAttachmentSave(context, result.data?.data?.takeIf { result.resultCode == Activity.RESULT_OK })
    }
    LaunchedEffect(legacySave) {
        val save = legacySave ?: return@LaunchedEffect
        val file = save.attachment.cacheFile
        if (launchedSavePath == file.absolutePath) return@LaunchedEffect
        launchedSavePath = file.absolutePath
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = save.attachment.mimeType
            putExtra(Intent.EXTRA_TITLE, file.name)
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri(
                "com.android.externalstorage.documents", "primary:${save.initialDirectory}",
            ))
        }
        try {
            legacySaveLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            viewModel.finishLegacyAttachmentSave(context, null)
            viewModel.showToast(strings.saveFailed)
        }
    }

    val playedEntranceIds = remember { mutableSetOf<String>() }

    val dismissIme: () -> Unit = {
        focusManager.clearFocus()
        keyboard?.hide()
    }

    LaunchedEffect(drawerState) {
        var minOffset = Float.NaN
        var dismissed = false
        snapshotFlow {
            Triple(drawerState.currentValue, drawerState.targetValue, drawerState.currentOffset)
        }.collect { (current, target, offset) ->
            if (!offset.isNaN() && (minOffset.isNaN() || offset < minOffset)) {
                minOffset = offset
            }
            val draggingOpen = !offset.isNaN() && !minOffset.isNaN() && offset > minOffset + 12f
            val opening = current == DrawerValue.Open || target == DrawerValue.Open || draggingOpen
            if (opening && !dismissed) {
                dismissed = true
                focusManager.clearFocus()
                keyboard?.hide()
                stickerOpen = false
                quickPromptOpen = false
            } else if (!opening && current == DrawerValue.Closed && target == DrawerValue.Closed) {
                dismissed = false
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.uploadSelectedAttachment(uri)
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.uploadSelectedAttachment(uri)
    }

    val messages = state.activeMessages
    val reversedMessages = remember(messages) { messages.asReversed() }
    val streaming = state.activeStreaming
    val messageMap = remember(messages) { messages.associateBy { it.id } }
    val botDisplayName = state.meta?.botName?.takeIf { it.isNotBlank() } ?: "FloatNeko"
    val avatarVersion = state.meta?.avatarVersion.orEmpty()
    val avatarUrl = remember(state.config.serverUrl, avatarVersion) {
        if (state.config.serverUrl.isNotBlank()) {
            val suffix = if (avatarVersion.isNotBlank()) "?v=${java.net.URLEncoder.encode(avatarVersion, "UTF-8")}" else ""
            viewModel.resolveAssetUrl("/api/avatar$suffix", false)
        } else {
            ""
        }
    }
    val hasStickers = state.stickers.isNotEmpty()

    // With reverseLayout = true, index 0 is the bottom-most (newest) item.
    val showScrollBottom by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 1 }
    }

    // Keep anchored to bottom when sending a message if already near the bottom
    val lastMsgId = messages.lastOrNull()?.id
    LaunchedEffect(lastMsgId) {
        if (lastMsgId != null && listState.firstVisibleItemIndex <= 3) {
            listState.animateScrollToItem(0)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            NavigationDrawerContent(
                state = state,
                botDisplayName = botDisplayName,
                avatarUrl = avatarUrl,
                onSelectChat = { id ->
                    viewModel.selectChat(id)
                    scope.launch { drawerState.close() }
                },
                onCreateChat = {
                    viewModel.createChat()
                    scope.launch { drawerState.close() }
                },
                onDeleteChat = { chatToDelete = it },
                onRenameChat = { chatToRename = it },
                onOpenWorkbench = {
                    scope.launch { drawerState.close() }
                    dismissIme()
                    viewModel.openWorkbench(
                        true,
                        if (state.unreadDesktopCount > 0) WorkbenchTab.NOTICES else state.workbenchTab,
                    )
                },
                onOpenSettings = {
                    scope.launch { drawerState.close() }
                    viewModel.openSettings(true)
                },
                onQuickUpdate = {
                    scope.launch { drawerState.close() }
                    viewModel.openSettings(true)
                    viewModel.downloadAndInstallUpdate(context)
                },
            )
        },
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Static full-screen cached wallpaper OUTSIDE the IME-resizing container:
            // Zero relayout or redraw during 120Hz keyboard slide animation!
            TelegramWallpaper()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
            ) {
                // Top Bar
                Surface(
                    color = palette.surface,
                    shadowElevation = if (palette.isLight) 2.dp else 0.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 6.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box {
                                IconButton(
                                    onClick = {
                                        dismissIme()
                                        stickerOpen = false
                                        scope.launch { drawerState.open() }
                                    },
                                ) {
                                    Icon(
                                        Icons.Rounded.Menu,
                                        contentDescription = strings.menu,
                                        tint = palette.textSecondary,
                                    )
                                }
                                if (state.hasNewVersion) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 10.dp, end = 10.dp)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFF43F5E)),
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable {
                                        dismissIme()
                                        stickerOpen = false
                                        scope.launch { drawerState.open() }
                                    },
                            ) {
                                AsyncImage(
                                    model = avatarUrl.ifBlank { R.drawable.app_avatar },
                                    placeholder = painterResource(R.drawable.app_avatar),
                                    error = painterResource(R.drawable.app_avatar),
                                    fallback = painterResource(R.drawable.app_avatar),
                                    contentDescription = botDisplayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .border(1.dp, palette.borderSubtle, CircleShape),
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(11.dp)
                                        .clip(CircleShape)
                                        .background(palette.surface)
                                        .padding(1.5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (state.wsConnected) Color(0xFF34D399) else Color(0xFFFBBF24),
                                        ),
                                )
                            }

                            Spacer(Modifier.width(10.dp))

                            val effectiveModelId = state.activeChat?.model ?: state.meta?.defaultModel
                            val effectiveModelName = state.meta?.models?.firstOrNull { it.id == effectiveModelId }?.name
                                ?: effectiveModelId
                                ?: strings.defaultLabel
                            val shortModel = remember(effectiveModelName) {
                                effectiveModelName
                                    .replace("Gemini ", "G")
                                    .replace("Orchestrator ", "Orch ")
                                    .replace("Claude ", "")
                            }
                            val effectiveThinking = state.activeChat?.thinkingLevel ?: state.meta?.defaultThinkingLevel
                            val thinkingShort = when (effectiveThinking?.lowercase()) {
                                "low" -> "Low"
                                "medium" -> "Med"
                                "high" -> "High"
                                "xhigh" -> "Extra"
                                else -> effectiveThinking ?: ""
                            }
                            val modelSummary = if (state.meta != null) {
                                if (thinkingShort.isNotEmpty()) "$shortModel · $thinkingShort" else shortModel
                            } else {
                                null
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 4.dp),
                            ) {
                                Text(
                                    text = state.activeChat?.title ?: state.meta?.botName ?: "FloatNeko",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(1.5.dp))
                                HeaderStatusSubtitle(
                                    connected = state.wsConnected,
                                    chatState = state.activeState,
                                    modeId = modeId,
                                    modeName = modeName,
                                    modelSummary = modelSummary,
                                    onOpenModelPicker = {
                                        dismissIme()
                                        showModelPicker = true
                                    },
                                )
                            }

                            IconButton(
                                onClick = {
                                    dismissIme()
                                    viewModel.openWorkbench(
                                        true,
                                        if (state.unreadDesktopCount > 0) WorkbenchTab.NOTICES else state.workbenchTab,
                                    )
                                },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Box {
                                    Icon(
                                        Icons.Rounded.NotificationsNone,
                                        contentDescription = strings.workbenchShort,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    if (state.unreadDesktopCount > 0) {
                                        Box(
                                            Modifier.align(Alignment.TopEnd)
                                                .offset(x = 1.dp)
                                                .size(7.dp)
                                                .background(Color(0xFFFB7185), CircleShape),
                                        )
                                    }
                                }
                            }

                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.MoreVert,
                                        contentDescription = strings.more,
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                    containerColor = palette.surfaceElevated,
                                ) {
                                    if (state.meta != null) {
                                        DropdownMenuItem(
                                            text = { Text(strings.modelAndThinking, color = palette.textPrimary) },
                                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, tint = palette.accent) },
                                            onClick = {
                                                menuExpanded = false
                                                dismissIme()
                                                showModelPicker = true
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text(strings.permissionMode, color = palette.textPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.Shield, null, tint = palette.textSecondary) },
                                        trailingIcon = {
                                            Text(modeName, color = palette.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 104.dp), fontSize = 12.sp)
                                        },
                                        enabled = state.activeChat != null,
                                        onClick = {
                                            menuExpanded = false
                                            showModePicker = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.renameChat, color = palette.textPrimary) },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = palette.textSecondary) },
                                        enabled = state.activeChat != null,
                                        onClick = {
                                            menuExpanded = false
                                            chatToRename = state.activeChat?.id
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (state.hasNewVersion) strings.updateSettings else strings.settings,
                                                color = palette.textPrimary,
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Settings, null, tint = palette.accent)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            dismissIme()
                                            viewModel.openSettings(true)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            val hasSys = !state.activeChat?.systemPrompt.isNullOrBlank()
                                            Text(
                                                if (hasSys) strings.activeSystemPresets else strings.systemPresets,
                                                color = if (hasSys) palette.accent else palette.textPrimary,
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Tune, null, tint = palette.accent)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            dismissIme()
                                            stickerOpen = false
                                            quickPromptOpen = false
                                            showSystemPromptDialog = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.resetContext, color = palette.textPrimary) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Refresh, null, tint = palette.textSecondary)
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            viewModel.resetChat(false)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(strings.clearHistory, color = Color(0xFFF87171)) },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.DeleteOutline, null, tint = Color(0xFFF87171))
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            viewModel.resetChat(true)
                                        },
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = palette.borderSubtle, thickness = 0.6.dp)
                    }
                }

                // Non-blocking Offline Reconnect Banner (never crashes or traps the user!)
                AnimatedVisibility(visible = !state.wsConnected && state.offlineReason.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0x2EFBBF24))
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.WifiOff,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = state.offlineReason,
                            fontSize = 12.sp,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (state.bootstrapping) strings.reconnecting else strings.retry,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.surfaceElevated)
                                .clickable(enabled = !state.bootstrapping) { viewModel.retryNow() }
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                        Text(
                            text = strings.settings,
                            fontSize = 12.sp,
                            color = palette.textSecondary,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.surface)
                                .clickable { viewModel.openPairing(true) }
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                }

                // Chat Canvas: let ModalNavigationDrawer's native 120Hz anchoredDraggable track right-swipes 1:1 from anywhere without fighting!
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    val activeChatLoaded = state.messagesByChat.containsKey(state.activeChatId)
                    if (activeChatLoaded && messages.isEmpty() && streaming == null && !state.bootstrapping) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AsyncImage(
                                model = avatarUrl.ifBlank { R.drawable.app_avatar },
                                placeholder = painterResource(R.drawable.app_avatar),
                                error = painterResource(R.drawable.app_avatar),
                                fallback = painterResource(R.drawable.app_avatar),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, palette.accent.copy(alpha = 0.55f), CircleShape),
                            )
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = if (state.wsConnected) strings.botOnline.format(botDisplayName) else strings.waitingForGateway,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = strings.emptyChatHint,
                                fontSize = 13.sp,
                                color = palette.textSecondary,
                            )
                        }
                    }

                    LazyColumn(
                        state = listState,
                        reverseLayout = true,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        // The thinking bubble sits at the bottom of the reversed list.
                        if (state.activeState == ChatState.THINKING && (streaming == null || streaming.text.isEmpty())) {
                            item(key = "thinking-indicator", contentType = "thinking") {
                                Box(
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(140),
                                        placementSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                        fadeOutSpec = null,
                                    ),
                                ) {
                                    ThinkingBubble()
                                }
                            }
                        }

                        // Next (right above thinking, or bottom-most): Live streaming bubble
                        if (streaming != null && streaming.text.isNotEmpty()) {
                            val lastMsg = messages.lastOrNull()
                            val streamingIsFirst = lastMsg == null ||
                                dayKey(lastMsg.createdAt) != dayKey(streaming.createdAt) ||
                                lastMsg.role != "assistant" ||
                                (streaming.createdAt - lastMsg.createdAt) > 180_000L
                            item(key = "streaming-${streaming.messageId}", contentType = "streaming") {
                                Box(
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(120),
                                        placementSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                                        fadeOutSpec = null,
                                    ),
                                ) {
                                    StreamingAssistantBubble(
                                        bubble = streaming,
                                        isFirstInGroup = streamingIsFirst,
                                        onCopied = { viewModel.showToast(it) },
                                    )
                                }
                            }
                        }

                        // Messages in reverse chronological order (bottom = newest, top = oldest)
                        itemsIndexed(
                            items = reversedMessages,
                            key = { _, msg -> msg.id },
                            contentType = { _, msg -> msg.role },
                        ) { revIdx, msg ->
                            val origIdx = messages.lastIndex - revIdx
                            val prev = if (origIdx > 0) messages[origIdx - 1] else null
                            val next = if (origIdx < messages.lastIndex) messages[origIdx + 1] else null
                            val showDay = prev == null || dayKey(prev.createdAt) != dayKey(msg.createdAt)
                            val isFirst = showDay || prev.role != msg.role ||
                                (msg.createdAt - prev.createdAt) > 180_000L
                            val isLast = next == null || next.role != msg.role ||
                                (next.createdAt - msg.createdAt) > 180_000L ||
                                dayKey(next.createdAt) != dayKey(msg.createdAt)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateItem(
                                        fadeInSpec = null,
                                        placementSpec = spring(
                                            dampingRatio = 0.84f,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                        fadeOutSpec = null,
                                    ),
                            ) {
                                if (showDay) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = formatDayDivider(msg.createdAt, strings),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = palette.textSecondary,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(palette.pillBg)
                                                .padding(horizontal = 12.dp, vertical = 3.dp),
                                        )
                                    }
                                }

                                val shouldAnimateEntrance = remember(msg.id) {
                                    (msg.id in state.animatedMessageIds) && playedEntranceIds.add(msg.id)
                                }
                                MessageBubbleItem(
                                    message = msg,
                                    repliedMessage = msg.replyToId?.let { messageMap[it] },
                                    stickerByName = state.stickerByName,
                                    resolveUrl = { url, withToken -> viewModel.resolveAssetUrl(url, withToken) },
                                    isFirstInGroup = isFirst,
                                    isLastInGroup = isLast,
                                    animateEntrance = shouldAnimateEntrance,
                                    onReply = { viewModel.setReplyTo(it) },
                                    onRetry = { viewModel.retryFailedMessage(it) },
                                    onImageClick = { url, name, mime -> lightboxMedia = ImageMedia(url, name, mime) },
                                    onImageLongClick = { url, name, mime -> imageActions = ImageMedia(url, name, mime) to msg },
                                    onFileClick = { url, name, mime, sizeBytes ->
                                        selectedFile = FileMedia(url, name, mime, sizeBytes)
                                    },
                                    onCopied = { viewModel.showToast(it) },
                                )
                            }
                        }
                    }

                    if (!state.showWorkbench) {
                        DesktopCompletionBanner(
                            event = state.activeDesktopBanner,
                            stackedCount = state.desktopBannerCount,
                            onOpen = {
                                viewModel.openWorkbench(true, WorkbenchTab.NOTICES)
                                dismissIme()
                            },
                            onDismiss = viewModel::dismissDesktopBanner,
                            modifier = Modifier.align(Alignment.TopCenter),
                        )
                    }

                    // Scroll-to-bottom FAB
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showScrollBottom,
                        enter = fadeIn() + scaleIn(initialScale = 0.8f),
                        exit = fadeOut() + scaleOut(targetScale = 0.8f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceElevated)
                                .border(0.75.dp, palette.borderSubtle, CircleShape)
                                .clickable {
                                    scope.launch { listState.animateScrollToItem(0) }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.KeyboardArrowDown,
                                contentDescription = strings.scrollToBottom,
                                tint = palette.textPrimary,
                            )
                        }
                    }
                }

                // Reply quote bar
                AnimatedVisibility(visible = state.replyTo != null) {
                    val reply = state.replyTo
                    if (reply != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.surface)
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.replyTo.format(if (reply.role == "user") strings.yourself else "FloatNeko"),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accent,
                                )
                                val replyPreview = when {
                                    reply.text.isNotBlank() -> reply.text
                                    reply.isGifAttachment -> "[GIF]"
                                    reply.hasAttachment && !reply.isImageAttachment -> strings.fileQuote.format(reply.attachmentNameOrNull ?: strings.attachment)
                                    else -> strings.imageQuote
                                }
                                Text(
                                    text = replyPreview,
                                    fontSize = 12.sp,
                                    color = palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { viewModel.setReplyTo(null) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(Icons.Rounded.Close, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Pending image / GIF / file bar
                AnimatedVisibility(visible = state.pendingImage != null || state.uploadingImage) {
                    val att = state.pendingImage
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surface)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.uploadingImage && att == null) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.AttachFile, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                            }
                            Text(
                                text = strings.uploadingAttachment,
                                fontSize = 12.5.sp,
                                color = palette.textSecondary,
                                modifier = Modifier.weight(1f),
                            )
                        } else if (att != null) {
                            if (att.isImage) {
                                AsyncImage(
                                    model = att.localUri,
                                    contentDescription = att.filename,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.InsertDriveFile,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = att.filename,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val sizeStr = formatFileSize(att.sizeBytes)
                                val kindStr = when {
                                    att.mimeType.equals("image/gif", true) -> strings.animatedGif
                                    att.isImage -> strings.image
                                    else -> strings.file
                                }
                                Text(
                                    text = if (sizeStr.isNotEmpty()) "$kindStr · $sizeStr" else kindStr,
                                    fontSize = 11.sp,
                                    color = palette.textSecondary,
                                )
                            }
                            IconButton(
                                onClick = { viewModel.clearPendingImage() },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(Icons.Rounded.Close, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                val perm = state.permissionRequest
                if (perm != null && perm.chatId == state.activeChatId) {
                    PendingAuthorizationCard(perm, onRespond = viewModel::respondPermission)
                }

                // Isolated Composer Bar: typing NEVER recomposes ChatScreen or LazyColumn!
                ChatComposerBar(
                    hasStickers = hasStickers,
                    stickerOpen = stickerOpen && hasStickers,
                    quickPromptOpen = quickPromptOpen,
                    hasActiveSystemPrompt = !state.activeChat?.systemPrompt.isNullOrBlank(),
                    insertEvent = pendingInsert,
                    uploadingImage = state.uploadingImage,
                    hasPendingImage = state.pendingImage != null,
                    isBusy = state.activeState != ChatState.IDLE,
                    onToggleSticker = {
                        if (hasStickers) {
                            quickPromptOpen = false
                            stickerOpen = !stickerOpen
                        }
                    },
                    onToggleQuickPrompt = {
                        stickerOpen = false
                        quickPromptOpen = !quickPromptOpen
                    },
                    onCloseSheets = {
                        if (stickerOpen) stickerOpen = false
                        if (quickPromptOpen) quickPromptOpen = false
                    },
                    onPickImage = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onPickFile = {
                        filePicker.launch(arrayOf("*/*"))
                    },
                    onSend = { text -> viewModel.sendMessage(text) },
                    onCancel = { viewModel.cancelActive() },
                )

                // Native GPU-animated Quick Prompt Sheet
                AnimatedVisibility(
                    visible = quickPromptOpen,
                    enter = expandVertically(tween(200)) + fadeIn(tween(160)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
                ) {
                    QuickPromptSheet(
                        prompts = state.quickPrompts,
                        onInsert = { text ->
                            pendingInsert = System.nanoTime() to text
                            quickPromptOpen = false
                        },
                        onSendDirect = { text ->
                            viewModel.sendMessage(text)
                            quickPromptOpen = false
                        },
                        onAdd = { title, content -> viewModel.addQuickPrompt(title, content) },
                        onDelete = { id -> viewModel.deleteQuickPrompt(id) },
                        onResetDefaults = { viewModel.resetQuickPrompts() },
                        onOpenSystemPrompt = {
                            quickPromptOpen = false
                            showSystemPromptDialog = true
                        },
                        hasActiveSystemPrompt = !state.activeChat?.systemPrompt.isNullOrBlank(),
                        onClose = { quickPromptOpen = false },
                    )
                }

                // Native GPU-animated Sticker Sheet (only when server provides stickers)
                AnimatedVisibility(
                    visible = stickerOpen && hasStickers,
                    enter = expandVertically(tween(200)) + fadeIn(tween(160)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
                ) {
                    StickerSheet(
                        stickers = state.stickers,
                        resolveUrl = { viewModel.resolveAssetUrl(it, false) },
                        onSelect = { sticker ->
                            viewModel.sendSticker(sticker)
                            stickerOpen = false
                        },
                        onClose = { stickerOpen = false },
                    )
                }
            }

            // Floating Toast Pill
            AnimatedVisibility(
                visible = !state.showWorkbench && state.toast.isNotBlank(),
                enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.92f),
                exit = fadeOut(tween(160)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 64.dp),
            ) {
                Text(
                    text = state.toast,
                    fontSize = 12.5.sp,
                    color = palette.textPrimary,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.surfaceElevated)
                        .border(0.75.dp, palette.borderSubtle, CircleShape)
                        .padding(horizontal = 16.dp, vertical = 7.dp),
                )
            }
        }
    }

    chatToDelete?.let { chatId ->
        AlertDialog(
            onDismissRequest = { chatToDelete = null },
            containerColor = palette.surfaceElevated,
            title = { Text(strings.deleteChatTitle, color = palette.textPrimary) },
            text = { Text(strings.deleteChatDescription, color = palette.textSecondary) },
            dismissButton = {
                TextButton(onClick = { chatToDelete = null }) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    chatToDelete = null
                    viewModel.deleteChat(chatId)
                }) {
                    Text(strings.delete, color = if (palette.isLight) Color(0xFFB91C1C) else Color(0xFFFCA5A5))
                }
            },
        )
    }

    if (showModelPicker && state.meta != null) {
        ModelThinkingPickerDialog(
            state = state,
            onSelectModel = {
                viewModel.setModel(it)
            },
            onSelectThinking = {
                viewModel.setThinkingLevel(it)
            },
            onDismiss = { showModelPicker = false },
        )
    }

    if (showSystemPromptDialog) {
        SystemPromptDialog(
            chatTitle = state.activeChat?.title ?: strings.currentChat,
            currentPrompt = state.activeChat?.systemPrompt.orEmpty(),
            presets = state.systemPresets,
            helperNote = strings.systemPromptHelp,
            onApply = { prompt -> viewModel.setChatSystemPrompt(prompt) },
            onSavePreset = { title, content -> viewModel.addSystemPreset(title, content) },
            onDeletePreset = { id -> viewModel.deleteSystemPreset(id) },
            onDismiss = { showSystemPromptDialog = false },
        )
    }

    if (state.showWorkbench) {
        WorkbenchDialog(
            state = state,
            onSelectTab = viewModel::selectWorkbenchTab,
            onClearNotices = viewModel::clearDesktopEvents,
            onDeleteNotice = viewModel::deleteDesktopEvent,
            onConvertToTodo = { notice ->
                val text = notice.summary.ifBlank { notice.title.ifBlank { strings.desktopNoticeDefaultBody } }
                viewModel.addTodo(text, notice.id)
            },
            onAddTodo = { viewModel.addTodo(it) },
            onToggleTodo = viewModel::toggleTodo,
            onEditTodo = viewModel::editTodo,
            onDeleteTodo = viewModel::deleteTodo,
            onDismiss = { viewModel.openWorkbench(false) },
        )
    }

    if (state.showSettings) {
        SettingsDialog(
            state = state,
            onSelectTheme = { viewModel.selectTheme(it) },
            onSelectLanguage = viewModel::selectLanguage,
            onToggleSound = { viewModel.toggleSound() },
            onToggleNotifications = { viewModel.toggleNotifications() },
            onToggleSegmented = { viewModel.toggleSegmentedChat() },
            onSwitchConnectionMode = viewModel::switchConnectionMode,
            onQrScanned = { raw -> viewModel.applyQrPairing(raw) },
            onOpenManualPairing = {
                viewModel.openSettings(false)
                viewModel.openPairing(true)
            },
            onCheckUpdate = { viewModel.checkForUpdate() },
            onDownloadInstallUpdate = { viewModel.downloadAndInstallUpdate(context) },
            onDismiss = { viewModel.openSettings(false) },
        )
    }

    if (state.showPairing) {
        PairingDialog(
            initialConfig = state.config,
            testing = state.pairingTesting,
            error = state.pairingError,
            dismissible = state.config.token.isNotBlank(),
            onSave = viewModel::saveAndConnect,
            onDismiss = { viewModel.openPairing(false) },
            onInvalidQr = viewModel::reportInvalidPairingQr,
            tailscaleUrl = state.tailscaleUrl,
            lanUrl = state.lanUrl,
            activeMode = state.connectionMode,
            initialMode = state.preferredPairingMode ?: state.connectionMode,
        )
    }

    if (showModePicker && state.activeChat != null) {
        ModePickerDialog(
            modes = modes,
            activeMode = modeId,
            onSelect = { id ->
                showModePicker = false
                if (id != modeId) viewModel.setChatMode(id)
            },
            onDismiss = { showModePicker = false },
        )
    }

    state.chats.firstOrNull { it.id == chatToRename }?.let { chat ->
        RenameChatDialog(
            chat = chat,
            onSave = { title ->
                chatToRename = null
                viewModel.renameChat(chat.id, title)
            },
            onDismiss = { chatToRename = null },
        )
    }

    imageActions?.let { (media, message) ->
        ImageActionDialog(
            media = media,
            onDismiss = { imageActions = null },
            onSave = {
                imageActions = null
                saveImage(media)
            },
            onViewFullscreen = {
                imageActions = null
                lightboxMedia = media
            },
            onReply = {
                imageActions = null
                viewModel.setReplyTo(message)
            },
        )
    }

    fun downloadFile(file: FileMedia, openAfter: Boolean) {
        viewModel.downloadAttachment(context, file.url, file.name, file.mime, saveToGallery = false, openAfter = openAfter)
    }

    selectedFile?.let { file ->
        FileActionDialog(
            file = file,
            onPreview = {
                selectedFile = null
                if (FileDownloader.isPreviewableTextFile(file.name, file.mime)) {
                    previewingFile = file
                } else {
                    downloadFile(file, openAfter = true)
                }
            },
            onSave = {
                selectedFile = null
                downloadFile(file, openAfter = false)
            },
            onOpenExternal = {
                selectedFile = null
                downloadFile(file, openAfter = true)
            },
            onDismiss = { selectedFile = null },
        )
    }

    previewingFile?.let { file ->
        FileTextPreviewDialog(
            file = file,
            viewModel = viewModel,
            feedback = state.toast,
            onSave = { downloadFile(file, openAfter = false) },
            onOpenExternal = { downloadFile(file, openAfter = true) },
            onDismiss = { previewingFile = null },
        )
    }

    lightboxMedia?.let { media ->
        ImageLightbox(
            media = media,
            feedback = state.toast,
            onSave = { saveImage(media) },
            onDismiss = { lightboxMedia = null },
        )
    }
}

@Composable
private fun ModePickerDialog(
    modes: List<DiscoveredMode>,
    activeMode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        title = { Text(strings.permissionMode, color = palette.textPrimary) },
        text = {
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()).selectableGroup()) {
                modes.forEach { mode ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .selectable(selected = mode.id == activeMode, role = Role.RadioButton, onClick = { onSelect(mode.id) })
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = mode.id == activeMode, onClick = null)
                        Column(Modifier.weight(1f)) {
                            Text(strings.modeLabel(mode.id, mode.name), color = palette.textPrimary)
                            strings.modeDescription(mode)?.takeIf { it.isNotBlank() }?.let {
                                Text(it, color = palette.textSecondary, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(strings.close) } },
    )
}

@Composable
private fun RenameChatDialog(chat: ChatThread, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    var title by rememberSaveable(chat.id) { mutableStateOf(chat.title.trim().take(MAX_CHAT_TITLE_LENGTH)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        title = { Text(strings.renameChat, color = palette.textPrimary) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(MAX_CHAT_TITLE_LENGTH) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings.chatName) },
                singleLine = true,
                isError = title.isBlank(),
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
        confirmButton = {
            TextButton(onClick = { onSave(title.trim()) }, enabled = title.isNotBlank()) { Text(strings.save) }
        },
    )
}

@Composable
private fun ImageActionDialog(
    media: ImageMedia,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    onViewFullscreen: (() -> Unit)? = null,
    onReply: (() -> Unit)? = null,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        title = { Text(media.name, maxLines = 2, overflow = TextOverflow.Ellipsis, color = palette.textPrimary) },
        text = {
            Column {
                TextButton(onClick = onSave) { Text(strings.saveToGallery) }
                onViewFullscreen?.let { TextButton(onClick = it) { Text(strings.viewFullscreen) } }
                onReply?.let { TextButton(onClick = it) { Text(strings.replyToMessage) } }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
    )
}

@Composable
private fun FileActionDialog(
    file: FileMedia,
    onPreview: () -> Unit,
    onSave: () -> Unit,
    onOpenExternal: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    val metadata = listOf(file.name.substringAfterLast('.', "").uppercase(), formatFileSize(file.sizeBytes))
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surfaceElevated,
        title = { Text(file.name, maxLines = 2, overflow = TextOverflow.Ellipsis, color = palette.textPrimary) },
        text = {
            Column {
                if (metadata.isNotEmpty()) {
                    Text(metadata, color = palette.textSecondary, modifier = Modifier.padding(bottom = 4.dp))
                }
                TextButton(onClick = onPreview) { Text(strings.previewFile) }
                TextButton(onClick = onSave) { Text(strings.saveToPhone) }
                TextButton(onClick = onOpenExternal) { Text(strings.openWithApp) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } },
    )
}

@Composable
private fun FileTextPreviewDialog(
    file: FileMedia,
    viewModel: ChatViewModel,
    feedback: String,
    onSave: () -> Unit,
    onOpenExternal: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    var preview by remember(file) { mutableStateOf<TextPreviewResult?>(null) }
    var error by remember(file) { mutableStateOf<String?>(null) }

    LaunchedEffect(file) {
        try {
            preview = viewModel.loadTextPreview(file.url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().fillMaxHeight(0.9f),
            shape = RoundedCornerShape(20.dp),
            color = palette.surfaceElevated,
            contentColor = palette.textPrimary,
        ) {
            Column {
                val result = preview
                val errorMessage = error
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = file.name,
                        modifier = Modifier.weight(1f),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(
                        enabled = result != null && result.text.isNotEmpty(),
                        onClick = {
                            result?.let {
                                copyToClipboard(context, it.text)
                                viewModel.showToast(strings.copiedToClipboard)
                            }
                        },
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copy)
                    }
                    IconButton(onClick = onSave) {
                        Icon(Icons.Rounded.Download, contentDescription = strings.saveToPhone)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close)
                    }
                }
                HorizontalDivider(color = palette.borderSubtle)

                if (result?.truncated == true) {
                    Text(
                        text = strings.previewTruncated,
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth()
                            .background(palette.accent.copy(alpha = 0.09f))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    when {
                        errorMessage != null -> Text(
                            strings.previewFailed.format(errorMessage),
                            modifier = Modifier.padding(16.dp),
                            color = palette.textSecondary,
                        )
                        result == null -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp), color = palette.accent)
                            Text(strings.loadingPreview, color = palette.textSecondary)
                        }
                        result.text.isEmpty() -> Text(strings.previewEmpty, color = palette.textSecondary)
                        else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                            SelectionContainer {
                                Text(result.text, fontFamily = FontFamily.Monospace, fontSize = 12.5.sp, lineHeight = 18.sp)
                            }
                        }
                    }
                }
                HorizontalDivider(color = palette.borderSubtle)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (feedback.isNotBlank()) {
                        Text(
                            text = feedback,
                            modifier = Modifier.weight(1f),
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    TextButton(onClick = onOpenExternal) { Text(strings.openWithApp) }
                }
            }
        }
    }
}

@Composable
private fun ImageLightbox(media: ImageMedia, feedback: String, onSave: () -> Unit, onDismiss: () -> Unit) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val dismiss by rememberUpdatedState(onDismiss)
    var viewport by remember(media) { mutableStateOf(IntSize.Zero) }
    var imageSize by remember(media) { mutableStateOf(IntSize.Zero) }
    var scale by remember(media) { mutableStateOf(1f) }
    var offset by remember(media) { mutableStateOf(Offset.Zero) }
    var zoomJob by remember(media) { mutableStateOf<Job?>(null) }
    var showActions by remember(media) { mutableStateOf(false) }

    fun clampPan(pan: Offset, zoom: Float): Offset {
        if (viewport.width == 0 || viewport.height == 0) return Offset.Zero
        val image = imageSize.takeIf { it.width > 0 && it.height > 0 } ?: viewport
        val fit = minOf(viewport.width.toFloat() / image.width, viewport.height.toFloat() / image.height)
        val maxX = ((image.width * fit * zoom - viewport.width) / 2).coerceAtLeast(0f)
        val maxY = ((image.height * fit * zoom - viewport.height) / 2).coerceAtLeast(0f)
        return Offset(pan.x.coerceIn(-maxX, maxX), pan.y.coerceIn(-maxY, maxY))
    }

    fun zoomTo(target: Float, focalPoint: Offset = Offset.Zero) {
        zoomJob?.cancel()
        val startScale = scale
        val startOffset = offset
        val targetOffset = clampPan(focalPoint + (offset - focalPoint) * (target / scale), target)
        zoomJob = scope.launch {
            Animatable(0f).animateTo(1f, tween(220, easing = FastOutSlowInEasing)) {
                scale = startScale + (target - startScale) * value
                offset = clampPan(startOffset + (targetOffset - startOffset) * value, scale)
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.94f)).clipToBounds()) {
            Box(
                Modifier.fillMaxSize()
                    .onSizeChanged {
                        viewport = it
                        offset = clampPan(offset, scale)
                    }
                    .pointerInput(media) {
                        detectTapGestures(
                            onTap = { if (scale <= 1.05f) dismiss() },
                            onDoubleTap = { tap ->
                                val center = Offset(size.width / 2f, size.height / 2f)
                                zoomTo(if (scale > 1.05f) 1f else 2.5f, tap - center)
                            },
                            onLongPress = { showActions = true },
                        )
                    }
                    .pointerInput(media) {
                        detectTransformGestures { centroid, pan, zoom, _ ->
                            zoomJob?.cancel()
                            val nextScale = (scale * zoom).coerceIn(1f, 5f)
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val focalPoint = centroid - center
                            offset = clampPan(focalPoint + (offset - focalPoint) * (nextScale / scale) + pan, nextScale)
                            scale = nextScale
                        }
                    },
            ) {
                AsyncImage(
                    model = media.url,
                    contentDescription = media.name,
                    contentScale = ContentScale.Fit,
                    onSuccess = { success ->
                        val image = success.result.image
                        imageSize = IntSize(image.width, image.height)
                        offset = clampPan(offset, scale)
                    },
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
                )
            }

            Row(
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onSave, modifier = Modifier.background(Color.Black.copy(alpha = 0.65f), CircleShape)) {
                    Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(strings.save, color = Color.White)
                }
                if (scale > 1.05f) {
                    TextButton(
                        onClick = { zoomTo(1f) },
                        modifier = Modifier.background(Color.Black.copy(alpha = 0.65f), CircleShape)
                            .semantics { contentDescription = strings.resetZoom },
                    ) {
                        Text("%.1fx".format(strings.locale, scale), color = Color.White)
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.65f), CircleShape),
                ) {
                    Icon(Icons.Rounded.Close, strings.close, tint = Color.White)
                }
            }
            if (feedback.isNotBlank()) {
                Text(
                    feedback,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.75f), CircleShape).padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
    if (showActions) {
        ImageActionDialog(
            media = media,
            onSave = {
                showActions = false
                onSave()
            },
            onDismiss = { showActions = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PendingAuthorizationCard(perm: PermissionRequest, onRespond: (String) -> Unit) {
    val palette = LocalAppPalette.current
    val shape = RoundedCornerShape(16.dp)
    val amber = Color(0xFFFBBF24)
    val strings = LocalAppStrings.current
    val kind = perm.kind?.trim()?.lowercase()
    val tool = perm.toolName?.trim()?.lowercase()?.substringAfterLast("__")
    val operation = when {
        tool in setOf("delete_file", "remove", "remove_file") || kind == "delete" -> strings.deleteFile
        tool in setOf("run_command", "shell", "bash", "terminal") || kind == "execute" -> strings.runCommand
        tool in setOf("fetch", "web", "http") || kind == "fetch" -> strings.networkRequest
        tool == "write_file" -> strings.writeFile
        tool in setOf("edit_file", "multi_edit", "replace_file_content") -> strings.editFile
        kind == "edit" || kind == "write" -> strings.fileChange
        else -> strings.actionApproval
    }
    val detail = (perm.detail.orEmpty().lineSequence() + perm.locations.asSequence())
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.trim('"', '\'').replace('\\', '/') }
        .joinToString("\n")
    val title = if (perm.title.startsWith("File ") && "../" in perm.title) {
        perm.locations.firstOrNull { it.isNotBlank() }?.trim()?.trimEnd('/', '\\')
            ?.substringAfterLast('/')?.substringAfterLast('\\')
            ?: perm.title.substringAfterLast('/').trim()
    } else {
        perm.title
    }
    val detailLabel = when (operation) {
        strings.runCommand -> strings.command
        strings.writeFile, strings.editFile, strings.deleteFile, strings.fileChange -> strings.targetPath
        else -> if (perm.locations.isNotEmpty()) strings.targetPath else strings.details
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .background(palette.surfaceElevated, shape)
            .border(1.dp, Color(0x99FBBF24), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(Icons.Rounded.Shield, null, tint = amber, modifier = Modifier.size(18.dp).align(Alignment.CenterVertically))
            Text(strings.awaitingApproval, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary,
                modifier = Modifier.align(Alignment.CenterVertically))
            Text(
                text = operation,
                modifier = Modifier.align(Alignment.CenterVertically)
                    .background(amber.copy(alpha = 0.14f), CircleShape)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                color = if (palette.isLight) Color(0xFF92400E) else amber,
                fontSize = 11.sp,
            )
            Text(
                strings.approvalTimeout.format((perm.timeoutMs ?: 120_000L) / 1000),
                fontSize = 11.sp,
                color = palette.textSecondary,
                modifier = Modifier.align(Alignment.CenterVertically),
            )
        }
        Text(
            text = title,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (detail.isNotBlank()) {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(palette.inputBg, RoundedCornerShape(10.dp))
                    .padding(horizontal = 9.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(detailLabel, color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Text(
                    text = detail,
                    color = palette.textPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    modifier = Modifier.heightIn(max = 120.dp).verticalScroll(rememberScrollState()),
                )
            }
        }
        if (perm.options.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                perm.options.forEach { option ->
                    val kind = when (val explicit = option.kind?.trim()?.lowercase()) {
                        "allow_once", "allow_always", "reject_once", "reject_always" -> explicit
                        else -> when (option.name.trim().lowercase()) {
                            "allow", "allow once" -> "allow_once"
                            "allow always", "always allow" -> "allow_always"
                            "deny", "deny once", "reject", "reject once" -> "reject_once"
                            "reject always", "deny always", "always reject", "always deny" -> "reject_always"
                            else -> null
                        }
                    }
                    val label = when (kind) {
                        "allow_once" -> strings.allowOnce
                        "allow_always" -> strings.alwaysAllow
                        "reject_once" -> strings.deny
                        "reject_always" -> strings.alwaysDeny
                        else -> option.name
                    }
                    val isReject = kind?.startsWith("reject") == true
                    val isAllow = kind?.startsWith("allow") == true
                    val rejectColor = if (palette.isLight) Color(0xFFB91C1C) else Color(0xFFFCA5A5)
                    val background = if (isAllow) palette.accent else palette.inputBg
                    val borderColor = when {
                        isAllow -> palette.accent
                        isReject -> rejectColor.copy(alpha = 0.45f)
                        else -> palette.borderSubtle
                    }
                    val textColor = when {
                        isAllow -> if (palette.isLight) Color.White else palette.canvas
                        isReject -> rejectColor
                        else -> palette.textPrimary
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(CircleShape)
                            .background(background)
                            .border(1.dp, borderColor, CircleShape)
                            .clickable(role = Role.Button) { onRespond(option.optionId) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            fontWeight = if (kind == "allow_always") FontWeight.Bold else FontWeight.Medium,
                            color = textColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatComposerBar(
    hasStickers: Boolean,
    stickerOpen: Boolean,
    quickPromptOpen: Boolean,
    hasActiveSystemPrompt: Boolean,
    insertEvent: Pair<Long, String>?,
    uploadingImage: Boolean,
    hasPendingImage: Boolean,
    isBusy: Boolean,
    onToggleSticker: () -> Unit,
    onToggleQuickPrompt: () -> Unit,
    onCloseSheets: () -> Unit,
    onPickImage: () -> Unit,
    onPickFile: () -> Unit,
    onSend: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var inputText by remember { mutableStateOf("") }

    LaunchedEffect(insertEvent?.first) {
        val text = insertEvent?.second ?: return@LaunchedEffect
        inputText = if (inputText.isBlank()) text else "$inputText\n$text"
    }

    Surface(
        color = palette.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            HorizontalDivider(color = palette.borderSubtle, thickness = 0.6.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (hasStickers) {
                    IconButton(
                        onClick = {
                            if (!stickerOpen) {
                                focusManager.clearFocus()
                                keyboard?.hide()
                            }
                            onToggleSticker()
                        },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            Icons.Rounded.SentimentSatisfiedAlt,
                            contentDescription = strings.stickers,
                            tint = if (stickerOpen) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = {
                            if (!quickPromptOpen) {
                                focusManager.clearFocus()
                                keyboard?.hide()
                            }
                            onToggleQuickPrompt()
                        },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Bolt,
                            contentDescription = strings.promptsAndPresets,
                            tint = if (quickPromptOpen || hasActiveSystemPrompt) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    if (hasActiveSystemPrompt) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 5.dp, end = 5.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(palette.accent),
                        )
                    }
                }

                IconButton(
                    enabled = !uploadingImage,
                    onClick = onPickImage,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.Rounded.Image,
                        contentDescription = strings.sendImage,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(
                    enabled = !uploadingImage,
                    onClick = onPickFile,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        Icons.Rounded.AttachFile,
                        contentDescription = strings.sendFile,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(palette.inputBg)
                        .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(22.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = strings.messagePlaceholder,
                            fontSize = 15.sp,
                            color = palette.textSecondary,
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        maxLines = 5,
                        textStyle = TextStyle(
                            color = palette.textPrimary,
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                        ),
                        cursorBrush = SolidColor(palette.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focusState ->
                                if (focusState.isFocused) onCloseSheets()
                            },
                    )
                }

                val canSend = inputText.isNotBlank() || hasPendingImage
                val showStopOnly = isBusy && !canSend
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                showStopOnly -> Color(0xFFE11D48)
                                canSend -> palette.accent
                                else -> palette.inputBg
                            },
                        )
                        .clickable(enabled = showStopOnly || canSend) {
                            if (showStopOnly) {
                                onCancel()
                            } else {
                                // Supports instant barge-in send even while AI is thinking/streaming!
                                onSend(inputText)
                                inputText = ""
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (showStopOnly) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                        contentDescription = if (showStopOnly) strings.stop else if (isBusy) strings.interruptAndSend else strings.send,
                        tint = if (showStopOnly || canSend) Color.White else palette.textSecondary,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderStatusSubtitle(
    connected: Boolean,
    chatState: ChatState,
    modeId: String,
    modeName: String,
    modelSummary: String?,
    onOpenModelPicker: () -> Unit,
) {
    val palette = LocalAppPalette.current
    val strings = LocalAppStrings.current
    val busy = connected && chatState != ChatState.IDLE
    val statusColor = when {
        !connected -> if (palette.isLight) Color(0xFF92400E) else Color(0xFFFBBF24)
        busy -> palette.accent
        else -> palette.textSecondary
    }
    val status = when {
        !connected -> strings.connecting
        chatState == ChatState.THINKING -> strings.thinking
        chatState == ChatState.STREAMING -> strings.replying
        else -> strings.online
    }
    val modeIcon = when (modeId) {
        "accept-edits" -> Icons.Rounded.EditNote
        "auto" -> Icons.Rounded.Bolt
        "plan" -> Icons.Rounded.Checklist
        else -> Icons.Rounded.Shield
    }
    val modeTint = when (modeId) {
        "accept-edits", "plan" -> palette.accent.copy(alpha = 0.85f)
        "auto" -> if (palette.isLight) Color(0xFF92400E) else Color(0xFFFBBF24).copy(alpha = 0.85f)
        else -> palette.textSecondary
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(modeIcon, "${strings.permissionMode} · $modeName", tint = modeTint, modifier = Modifier.size(11.5.dp))
        if (!connected) Icon(Icons.Rounded.WifiOff, null, tint = statusColor, modifier = Modifier.size(11.5.dp))
        Text(
            text = status,
            fontSize = 11.5.sp,
            color = statusColor,
            maxLines = 1,
            softWrap = false,
        )
        if (busy) {
            BouncingDots(color = statusColor, dotSize = 4f)
        } else if (connected && !modelSummary.isNullOrBlank()) {
            Text(
                text = "·",
                fontSize = 11.5.sp,
                color = palette.textSecondary.copy(alpha = 0.6f),
            )
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onOpenModelPicker)
                    .padding(horizontal = 3.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = strings.modelAndThinking,
                    tint = palette.accent.copy(alpha = 0.88f),
                    modifier = Modifier.size(11.dp),
                )
                Text(
                    text = modelSummary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ThinkingBubble() {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp, 20.dp, 20.dp, 5.dp))
                .background(palette.bubbleIn)
                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(20.dp, 20.dp, 20.dp, 5.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(strings.thinkingBubble, fontSize = 13.sp, color = palette.textSecondary)
            BouncingDots(color = palette.accent, dotSize = 5.5f)
        }
    }
}

@Composable
private fun StreamingAssistantBubble(
    bubble: StreamingBubble,
    isFirstInGroup: Boolean,
    onCopied: (String) -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    val shape = remember(isFirstInGroup) {
        RoundedCornerShape(
            topStart = if (isFirstInGroup) 20.dp else 8.dp,
            topEnd = 20.dp,
            bottomEnd = 20.dp,
            bottomStart = 5.dp,
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isFirstInGroup) 8.dp else 2.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = 56.dp, max = 310.dp)
                .clip(shape)
                .background(palette.bubbleIn)
                .border(0.75.dp, palette.borderSubtle, shape)
                .padding(horizontal = 13.dp, vertical = 8.dp),
        ) {
            Column {
                FormattedMessageBody(
                    text = bubble.text,
                    textColor = palette.textPrimary,
                    isUser = false,
                    onCopyCode = {
                        copyToClipboard(context, it)
                        onCopied(strings.codeCopied)
                    },
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(top = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = formatClock(bubble.createdAt),
                        fontSize = 10.5.sp,
                        lineHeight = 11.sp,
                        color = palette.textSecondary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModelThinkingPickerDialog(
    state: ChatUiState,
    onSelectModel: (String?) -> Unit,
    onSelectThinking: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    val meta = state.meta ?: return
    val effectiveModel = state.activeChat?.model ?: meta.defaultModel
    val effectiveThinking = state.activeChat?.thinkingLevel ?: meta.defaultThinkingLevel

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(palette.surface)
                .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(22.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                    Text(strings.chatModelAndThinking, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, strings.close, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                }
            }

            if (meta.models.isNotEmpty()) {
                Text(strings.availableModels, fontSize = 12.sp, color = palette.textSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    meta.models.forEach { m ->
                        val active = effectiveModel == m.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (active) palette.accent else palette.inputBg)
                                .border(
                                    0.75.dp,
                                    if (active) palette.accent else palette.borderSubtle,
                                    RoundedCornerShape(11.dp),
                                )
                                .clickable { onSelectModel(m.id) }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = m.name,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) Color.White else palette.textPrimary,
                            )
                        }
                    }
                }
            }

            if (meta.thinkingLevels.isNotEmpty()) {
                HorizontalDivider(color = palette.borderSubtle)
                Text(strings.thinkingLevel, fontSize = 12.sp, color = palette.textSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    meta.thinkingLevels.forEach { lv ->
                        val active = effectiveThinking == lv
                        val label = strings.thinkingLabel(lv)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(if (active) palette.accent else palette.inputBg)
                                .border(
                                    0.75.dp,
                                    if (active) palette.accent else palette.borderSubtle,
                                    RoundedCornerShape(11.dp),
                                )
                                .clickable { onSelectThinking(lv) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) Color.White else palette.textPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BouncingDots(color: Color, dotSize: Float) {
    val transition = rememberInfiniteTransition(label = "dots")
    val a1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, 0, FastOutSlowInEasing), RepeatMode.Reverse),
        label = "d1",
    )
    val a2 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, 170, FastOutSlowInEasing), RepeatMode.Reverse),
        label = "d2",
    )
    val a3 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, 340, FastOutSlowInEasing), RepeatMode.Reverse),
        label = "d3",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(3.5.dp), verticalAlignment = Alignment.CenterVertically) {
        listOf(a1, a2, a3).forEach { alpha ->
            Box(
                modifier = Modifier
                    .size(dotSize.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun DesktopCompletionBanner(
    event: DesktopEvent?,
    stackedCount: Int,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    AnimatedVisibility(
        visible = event != null,
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        ) + fadeIn(tween(180)),
        exit = slideOutVertically(targetOffsetY = { -it }, animationSpec = tween(220)) + fadeOut(tween(180)),
        modifier = modifier,
    ) {
        val current = event?.let { it to stackedCount }
        var lastContent by remember { mutableStateOf(current) }
        if (current != null) SideEffect { lastContent = current }
        val target = current ?: lastContent ?: return@AnimatedVisibility
        val (notice, count) = target
        val accent = if (notice.isError) Color(0xFFFB7185) else Color(0xFF34D399)
        val pulseScale = remember { Animatable(1f) }
        val borderHighlight = remember { Animatable(1f) }

        LaunchedEffect(notice.id, count) {
            launch {
                pulseScale.snapTo(1f)
                pulseScale.animateTo(1.028f, tween(90))
                pulseScale.animateTo(1f, spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium))
            }
            borderHighlight.snapTo(1f)
            borderHighlight.animateTo(0.55f, tween(420))
        }

        Surface(
            onClick = onOpen,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .graphicsLayer {
                    scaleX = pulseScale.value
                    scaleY = pulseScale.value
                },
            shape = RoundedCornerShape(16.dp),
            color = palette.surfaceElevated,
            border = BorderStroke(1.dp, accent.copy(alpha = borderHighlight.value)),
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(
                    targetState = target,
                    contentKey = { it.first.id },
                    transitionSpec = {
                        (slideInVertically { -it / 3 } + fadeIn(tween(150))) togetherWith
                            (slideOutVertically { it / 3 } + fadeOut(tween(110)))
                    },
                    modifier = Modifier.weight(1f),
                    label = "desktop completion",
                ) { (currentNotice, currentCount) ->
                    val border = if (currentNotice.isError) Color(0xFFFB7185) else Color(0xFF34D399)
                    val iconTint = when {
                        !palette.isLight -> border
                        currentNotice.isError -> Color(0xFFBE123C)
                        else -> Color(0xFF047857)
                    }
                    val title = if (currentNotice.isError) strings.desktopNoticeErrorTitle else strings.desktopNoticeDoneTitle
                    val timestamp = remember(currentNotice.id, currentNotice.createdAt) {
                        val arrival = currentNotice.createdAt.takeIf { it > 0L } ?: System.currentTimeMillis()
                        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(arrival))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier.size(34.dp).background(border.copy(alpha = 0.16f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (currentNotice.isError) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    title.format(currentNotice.projectName),
                                    modifier = Modifier.weight(1f, fill = false),
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (currentCount > 1) {
                                    Text(
                                        "×$currentCount",
                                        modifier = Modifier
                                            .background(border.copy(alpha = 0.18f), CircleShape)
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                        color = iconTint,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                    )
                                }
                                Text(
                                    timestamp,
                                    color = palette.textSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                )
                            }
                            Text(
                                currentNotice.summary.ifBlank { currentNotice.title.ifBlank { strings.desktopNoticeDefaultBody } },
                                color = palette.textSecondary,
                                fontSize = 12.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Close, strings.close, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun NavigationDrawerContent(
    state: ChatUiState,
    botDisplayName: String,
    avatarUrl: String,
    onSelectChat: (String) -> Unit,
    onCreateChat: () -> Unit,
    onDeleteChat: (String) -> Unit,
    onRenameChat: (String) -> Unit,
    onOpenWorkbench: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuickUpdate: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    ModalDrawerSheet(
        drawerContainerColor = palette.surface,
        modifier = Modifier
            .width(300.dp)
            .fillMaxHeight(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = avatarUrl.ifBlank { R.drawable.app_avatar },
                        placeholder = painterResource(R.drawable.app_avatar),
                        error = painterResource(R.drawable.app_avatar),
                        fallback = painterResource(R.drawable.app_avatar),
                        contentDescription = botDisplayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(2.dp, palette.accent.copy(alpha = 0.6f), CircleShape),
                    )
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.inputBg)
                            .clickable(onClick = onOpenSettings)
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            if (state.wsConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                            null,
                            tint = if (state.wsConnected) Color(0xFF34D399) else Color(0xFFFBBF24),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (state.connectionMode == ConnectionMode.LAN) strings.lanShort else "Tailscale",
                            fontSize = 12.sp,
                            color = palette.textPrimary,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(botDisplayName, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
                val drawerAddress = state.config.serverUrl
                    .removePrefix("http://")
                    .removePrefix("https://")
                    .ifBlank {
                        val ip = if (state.connectionMode == ConnectionMode.LAN) state.meta?.lanIp else state.meta?.tailscaleIp
                        ip?.let { "$it:${state.meta?.port ?: 8787}" }.orEmpty()
                    }
                Text(
                    text = drawerAddress,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = palette.textSecondary,
                )
            }

            HorizontalDivider(color = palette.borderSubtle)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(strings.chatChannels, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.textSecondary)
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.accent.copy(alpha = 0.16f))
                        .clickable(onClick = onCreateChat)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(Icons.Rounded.Add, null, tint = palette.accent, modifier = Modifier.size(15.dp))
                    Text(strings.newItem, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.accent)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(state.chats, key = { _, c -> c.id }) { _, chat ->
                    val selected = chat.id == state.activeChatId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) palette.accent.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable { onSelectChat(chat.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = chat.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = chat.lastMessagePreview.ifBlank { strings.startChat },
                                fontSize = 12.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { onRenameChat(chat.id) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Edit, strings.renameChat, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                        }
                        if (state.chats.size > 1) {
                            IconButton(
                                onClick = { onDeleteChat(chat.id) },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = strings.delete,
                                    tint = palette.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (state.hasNewVersion) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                            .clickable(onClick = onQuickUpdate)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Text(
                            text = state.meta?.latestApk?.versionName?.let { strings.updateTo.format(it) } ?: strings.installUpdate,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenWorkbench)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(19.dp),
                    )
                    Text(
                        text = strings.workbenchTitle,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    val count = state.unreadDesktopCount.takeIf { it > 0 } ?: state.pendingTodoCount
                    if (count > 0) {
                        Text(
                            text = count.toString(),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accent,
                            modifier = Modifier
                                .background(palette.accent.copy(alpha = 0.14f), CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenSettings)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Settings, null, tint = palette.textSecondary, modifier = Modifier.size(19.dp))
                    Text(
                        text = strings.settingsAndUpdates,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        fontSize = 11.5.sp,
                        color = palette.textSecondary,
                    )
                }
            }
        }
    }
}
