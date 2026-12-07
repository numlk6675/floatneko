package com.floatneko.mobile.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.floatneko.mobile.data.ChatMessage
import com.floatneko.mobile.data.Sticker
import com.floatneko.mobile.data.formatFileSize
import com.floatneko.mobile.data.parseStickerText
import com.floatneko.mobile.service.FileDownloader
import com.floatneko.mobile.ui.i18n.LocalAppStrings
import com.floatneko.mobile.ui.theme.LocalAppPalette
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlinx.coroutines.launch

private val clockFormat = ThreadLocal.withInitial { SimpleDateFormat("HH:mm", Locale.getDefault()) }

fun formatClock(ts: Long): String = clockFormat.get()?.format(Date(ts)) ?: ""

fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("floatneko", text))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubbleItem(
    message: ChatMessage,
    repliedMessage: ChatMessage?,
    stickerByName: Map<String, Sticker>,
    resolveUrl: (String, Boolean) -> String,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    animateEntrance: Boolean = false,
    onReply: (ChatMessage) -> Unit,
    onRetry: (ChatMessage) -> Unit,
    onImageClick: (url: String, filename: String, mimeType: String?) -> Unit,
    onImageLongClick: (url: String, filename: String, mimeType: String?) -> Unit,
    onFileClick: (url: String, filename: String, mimeType: String?, sizeBytes: Long?) -> Unit,
    onCopied: (String) -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    if (message.isSystemNotice) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x2BFBBF24))
                    .border(0.6.dp, Color(0x55FBBF24), RoundedCornerShape(14.dp))
                    .padding(horizontal = 11.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = message.text,
                    fontSize = 11.5.sp,
                    color = palette.textPrimary,
                )
            }
        }
        return
    }
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isUser = message.role == "user"
    val parsed = remember(message.text, stickerByName) {
        parseStickerText(message.text, stickerByName)
    }
    val attachmentUrl = message.imageUrl?.let { resolveUrl(it, message.isImageAttachment) }.orEmpty()
    val attachmentName = message.attachmentNameOrNull ?: strings.attachment

    // Eye-catching GPU-only spring pop-in ONLY for freshly arrived messages
    val isPureSticker = parsed.isPureSticker && attachmentUrl.isEmpty() && parsed.trailingSticker != null
    val enterScale = remember(message.id) { Animatable(if (animateEntrance) (if (isPureSticker) 0.62f else 0.82f) else 1f) }
    val enterAlpha = remember(message.id) { Animatable(if (animateEntrance) 0f else 1f) }
    val enterOffsetY = remember(message.id) { Animatable(if (animateEntrance) 34f else 0f) }
    val enterOffsetX = remember(message.id) { Animatable(if (animateEntrance) (if (isUser) 26f else -26f) else 0f) }

    LaunchedEffect(message.id) {
        if (animateEntrance) {
            launch { enterAlpha.animateTo(1f, tween(150)) }
            launch {
                enterScale.animateTo(
                    1f,
                    spring(
                        dampingRatio = if (isPureSticker) 0.52f else 0.68f,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
            }
            launch {
                enterOffsetY.animateTo(
                    0f,
                    spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                )
            }
            launch {
                enterOffsetX.animateTo(
                    0f,
                    spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow),
                )
            }
        }
    }

    var menuExpanded by remember { mutableStateOf(false) }
    val dragOffsetX = remember { Animatable(0f) }
    var triggeredHaptic by remember { mutableStateOf(false) }

    val bubbleShape = remember(isUser, isFirstInGroup, isLastInGroup) {
        if (isUser) {
            RoundedCornerShape(
                topStart = 20.dp,
                bottomStart = 20.dp,
                topEnd = if (isFirstInGroup) 20.dp else 8.dp,
                bottomEnd = if (isLastInGroup) 5.dp else 8.dp,
            )
        } else {
            RoundedCornerShape(
                topEnd = 20.dp,
                bottomEnd = 20.dp,
                topStart = if (isFirstInGroup) 20.dp else 8.dp,
                bottomStart = if (isLastInGroup) 5.dp else 8.dp,
            )
        }
    }

    val outgoingBrush = remember(palette.bubbleOutStart, palette.bubbleOutEnd) {
        Brush.linearGradient(listOf(palette.bubbleOutStart, palette.bubbleOutEnd))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isFirstInGroup) 8.dp else 2.dp)
            .pointerInput(message.id) {
                // Only lock onto leftward drags (swipe-to-reply) so rightward drags freely open the Drawer!
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var totalDx = 0f
                    var totalDy = 0f
                    var trackingReply = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed || change.isConsumed) break
                        val delta = change.positionChange()
                        totalDx += delta.x
                        totalDy += delta.y
                        if (!trackingReply) {
                            if (abs(totalDy) > slop && abs(totalDy) > abs(totalDx)) {
                                break // vertical scroll
                            }
                            if (totalDx > slop && abs(totalDx) > abs(totalDy)) {
                                break // rightward drag -> let parent open Drawer!
                            }
                            if (totalDx < -slop && abs(totalDx) > abs(totalDy)) {
                                trackingReply = true
                            }
                        }
                        if (trackingReply) {
                            change.consume()
                            val next = (dragOffsetX.value + delta.x * 0.45f).coerceIn(-165f, 0f)
                            if (abs(next) >= 110f && !triggeredHaptic) {
                                triggeredHaptic = true
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            scope.launch { dragOffsetX.snapTo(next) }
                        }
                    }
                    if (trackingReply) {
                        val shouldReply = abs(dragOffsetX.value) >= 110f
                        if (shouldReply) onReply(message)
                        triggeredHaptic = false
                        scope.launch {
                            dragOffsetX.animateTo(
                                0f,
                                spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                    }
                }
            },
    ) {
        // GPU-rendered reply icon revealed on left swipe
        val progress = min(abs(dragOffsetX.value) / 110f, 1f)
        if (progress > 0.05f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp)
                    .graphicsLayer {
                        val s = 0.65f + 0.35f * progress
                        scaleX = s
                        scaleY = s
                        alpha = progress
                    }
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(palette.surfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Reply,
                    contentDescription = strings.reply,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    translationX = dragOffsetX.value + enterOffsetX.value
                    translationY = enterOffsetY.value
                    scaleX = enterScale.value
                    scaleY = enterScale.value
                    alpha = enterAlpha.value
                    transformOrigin = TransformOrigin(if (isUser) 1f else 0f, 1f)
                },
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
        ) {
            if (parsed.isPureSticker && attachmentUrl.isEmpty() && parsed.trailingSticker != null) {
                if (repliedMessage != null) {
                    ReplyQuoteCard(repliedMessage, isUser = false, modifier = Modifier.padding(bottom = 4.dp))
                }
                AsyncImage(
                    model = resolveUrl(parsed.trailingSticker.url, false),
                    contentDescription = parsed.trailingSticker.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(150.dp)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuExpanded = true
                            },
                        ),
                )
                Row(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.36f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = formatClock(message.createdAt),
                        fontSize = 10.5.sp,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    if (isUser) {
                        DeliveryReceiptIcon(pending = message.pending, failed = message.failed)
                    }
                }
                if (isUser && message.failed) {
                    FailedRetryPill(
                        reason = message.failureReason ?: strings.notDeliveredRetry,
                        onRetry = { onRetry(message) },
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .widthIn(min = 56.dp, max = 310.dp)
                        .clip(bubbleShape)
                        .then(
                            if (isUser) {
                                Modifier.background(outgoingBrush)
                            } else {
                                Modifier
                                    .background(palette.bubbleIn)
                                    .border(0.75.dp, palette.borderSubtle, bubbleShape)
                            },
                        )
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuExpanded = true
                            },
                        )
                        .padding(horizontal = 13.dp, vertical = 8.dp),
                ) {
                    Column {
                        if (repliedMessage != null) {
                            ReplyQuoteCard(
                                repliedMessage = repliedMessage,
                                isUser = isUser,
                                modifier = Modifier.padding(bottom = 6.dp),
                            )
                        }

                        if (attachmentUrl.isNotEmpty() && message.isImageAttachment) {
                            Box(
                                modifier = Modifier
                                    .padding(bottom = if (parsed.cleanText.isNotEmpty()) 6.dp else 2.dp)
                                    .fillMaxWidth()
                                    .heightIn(min = 120.dp, max = 250.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .combinedClickable(
                                        onClickLabel = strings.viewFullscreen,
                                        onClick = { onImageClick(attachmentUrl, attachmentName, message.attachmentMime) },
                                        onLongClick = { onImageLongClick(attachmentUrl, attachmentName, message.attachmentMime) },
                                    ),
                            ) {
                                AsyncImage(
                                    model = attachmentUrl,
                                    contentDescription = attachmentName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 250.dp),
                                )
                                if (message.isGifAttachment) {
                                    Text(
                                        text = "GIF",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.56f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }

                        if (parsed.cleanText.isNotEmpty()) {
                            FormattedMessageBody(
                                text = parsed.cleanText,
                                textColor = if (isUser) palette.textOnOut else palette.textPrimary,
                                isUser = isUser,
                                onCopyCode = { code ->
                                    copyToClipboard(context, code)
                                    onCopied(strings.codeCopied)
                                },
                            )
                        }

                        if (attachmentUrl.isNotEmpty() && !message.isImageAttachment) {
                            FileAttachmentCard(
                                filename = attachmentName,
                                mimeType = message.attachmentMime,
                                sizeBytes = message.attachmentSize,
                                isUser = isUser,
                                onClick = {
                                    onFileClick(attachmentUrl, attachmentName, message.attachmentMime, message.attachmentSize)
                                },
                                modifier = Modifier.padding(top = if (parsed.cleanText.isNotEmpty()) 8.dp else 0.dp, bottom = 2.dp),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.End)
                                .padding(top = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = formatClock(message.createdAt),
                                fontSize = 10.5.sp,
                                lineHeight = 11.sp,
                                color = if (isUser) Color.White.copy(alpha = 0.72f) else palette.textSecondary,
                            )
                            if (isUser) {
                                DeliveryReceiptIcon(pending = message.pending, failed = message.failed)
                            }
                        }
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = palette.surfaceElevated,
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.reply, color = palette.textPrimary) },
                            leadingIcon = {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Reply,
                                    contentDescription = null,
                                    tint = palette.accent,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onReply(message)
                            },
                        )
                        if (message.text.isNotBlank()) {
                            DropdownMenuItem(
                                text = { Text(strings.copyAll, color = palette.textPrimary) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = palette.textSecondary,
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    copyToClipboard(context, message.text)
                                    onCopied(strings.copiedToClipboard)
                                },
                            )
                        }
                    }
                }

                // Trailing frameless sticker below text bubble
                if (parsed.trailingSticker != null) {
                    Spacer(Modifier.height(5.dp))
                    AsyncImage(
                        model = resolveUrl(parsed.trailingSticker.url, false),
                        contentDescription = parsed.trailingSticker.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(144.dp),
                    )
                }

                if (isUser && message.failed) {
                    FailedRetryPill(
                        reason = message.failureReason ?: strings.notDeliveredRetry,
                        onRetry = { onRetry(message) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DeliveryReceiptIcon(pending: Boolean, failed: Boolean) {
    val strings = LocalAppStrings.current
    val (icon, tint, desc) = when {
        failed -> Triple(Icons.Rounded.ErrorOutline, Color(0xFFFB7185), strings.sendFailed)
        pending -> Triple(Icons.Rounded.Check, Color.White.copy(alpha = 0.65f), strings.sending)
        else -> Triple(Icons.Rounded.DoneAll, Color(0xFFC7E2FF), strings.receivedByDesktop)
    }
    Icon(
        imageVector = icon,
        contentDescription = desc,
        tint = tint,
        modifier = Modifier.size(13.5.dp),
    )
}

@Composable
private fun FailedRetryPill(reason: String, onRetry: () -> Unit) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    val fg = if (palette.isLight) Color(0xFFBE123C) else Color(0xFFFDA4AF)
    Row(
        modifier = Modifier
            .padding(top = 4.dp)
            .clip(CircleShape)
            .background(Color(0x28FB7185))
            .border(0.6.dp, Color(0x66FB7185), CircleShape)
            .clickable(onClick = onRetry)
            .padding(horizontal = 9.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = strings.retry,
            tint = if (palette.isLight) Color(0xFFE11D48) else Color(0xFFFB7185),
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = reason,
            fontSize = 11.sp,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ReplyQuoteCard(
    repliedMessage: ChatMessage,
    isUser: Boolean,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (isUser) Color.Black.copy(alpha = 0.2f) else palette.accent.copy(alpha = 0.1f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (isUser) Color.White.copy(alpha = 0.8f) else palette.accent),
        )
        Spacer(Modifier.width(7.dp))
        Column(modifier = Modifier.widthIn(max = 220.dp)) {
            Text(
                text = if (repliedMessage.role == "user") strings.you else "FloatNeko",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isUser) Color.White else palette.accent,
                maxLines = 1,
            )
            val fallbackLabel = when {
                repliedMessage.isGifAttachment -> "[GIF]"
                repliedMessage.hasAttachment && !repliedMessage.isImageAttachment -> strings.fileQuote.format(repliedMessage.attachmentNameOrNull ?: strings.attachment)
                repliedMessage.hasAttachment -> strings.imageQuote
                else -> ""
            }
            Text(
                text = repliedMessage.text.ifBlank { fallbackLabel },
                fontSize = 11.5.sp,
                color = if (isUser) Color.White.copy(alpha = 0.8f) else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FileAttachmentCard(
    filename: String,
    mimeType: String?,
    sizeBytes: Long?,
    isUser: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    val ext = filename.substringAfterLast('.', "").uppercase().take(8)
    val mime = mimeType?.lowercase().orEmpty()
    val icon = when {
        mime.contains("pdf") || ext == "PDF" -> Icons.Rounded.PictureAsPdf
        mime.startsWith("audio/") || ext in setOf("MP3", "WAV", "OGG", "M4A", "FLAC") -> Icons.Rounded.AudioFile
        mime.startsWith("video/") || ext in setOf("MP4", "WEBM", "MOV", "MKV") -> Icons.Rounded.VideoFile
        mime.contains("zip") || mime.contains("tar") || mime.contains("gzip") || ext in setOf("ZIP", "RAR", "7Z", "GZ", "TAR") ->
            Icons.Rounded.FolderZip
        FileDownloader.isPreviewableTextFile(filename, mimeType) -> Icons.Rounded.Code
        else -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }
    val subMeta = listOfNotNull(
        ext.takeIf { it.isNotBlank() },
        formatFileSize(sizeBytes).takeIf { it.isNotBlank() },
    ).joinToString(" · ").ifBlank { strings.tapForOptions }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isUser) Color.Black.copy(alpha = 0.22f) else palette.surfaceElevated)
            .border(
                0.6.dp,
                if (isUser) Color.White.copy(alpha = 0.16f) else palette.borderSubtle,
                RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (isUser) Color.White.copy(alpha = 0.18f) else palette.accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isUser) Color.White else palette.accent,
                modifier = Modifier.size(21.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = filename,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = if (isUser) Color.White else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subMeta,
                fontSize = 11.sp,
                color = if (isUser) Color.White.copy(alpha = 0.72f) else palette.textSecondary,
                maxLines = 1,
            )
        }
        Icon(
            imageVector = Icons.Rounded.MoreVert,
            contentDescription = strings.tapForOptions,
            tint = if (isUser) Color.White.copy(alpha = 0.78f) else palette.accent,
            modifier = Modifier.size(18.dp),
        )
    }
}

private data class MdBlock(val isCode: Boolean, val lang: String, val content: String)

private sealed interface MarkdownBlock {
    data object Rule : MarkdownBlock
    data class Heading(val level: Int, val text: AnnotatedString) : MarkdownBlock
    data class Quote(val text: AnnotatedString) : MarkdownBlock
    data class Paragraph(val text: AnnotatedString) : MarkdownBlock
}

private val codeFenceRegex = Regex("""```([a-zA-Z0-9_-]*)\n([\s\S]*?)```""")

@Composable
fun FormattedMessageBody(
    text: String,
    textColor: Color,
    isUser: Boolean,
    onCopyCode: (String) -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    val blocks = remember(text) {
        val out = mutableListOf<MdBlock>()
        var last = 0
        for (m in codeFenceRegex.findAll(text)) {
            if (m.range.first > last) {
                out.add(MdBlock(false, "", text.substring(last, m.range.first)))
            }
            out.add(MdBlock(true, m.groupValues[1], m.groupValues[2].trimEnd('\n')))
            last = m.range.last + 1
        }
        if (last < text.length) {
            out.add(MdBlock(false, "", text.substring(last)))
        }
        out
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        blocks.forEach { block ->
            if (block.isCode) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.codeBg)
                        .border(0.5.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.04f))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = block.lang.ifBlank { "code" }.uppercase(),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFF94A3B8),
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onCopyCode(block.content) }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = strings.copyCode,
                                tint = Color(0xFFCBD5E1),
                                modifier = Modifier.size(12.dp),
                            )
                            Text(strings.copy, fontSize = 10.5.sp, color = Color(0xFFCBD5E1))
                        }
                    }
                    Text(
                        text = block.content,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier.padding(10.dp),
                    )
                }
            } else {
                val inlineCodeBg = if (isUser) Color.Black.copy(alpha = 0.25f) else palette.codeInlineBg
                val inlineCodeFg = if (isUser) Color(0xFFEDE9FE) else palette.codeInlineText
                val linkColor = if (isUser) Color(0xFFBAE6FD) else palette.accent
                val markdown = remember(block.content, inlineCodeBg, inlineCodeFg, linkColor) {
                    runCatching {
                        parseMarkdownBlocks(block.content) { line ->
                            parseInlineMarkdown(line, inlineCodeBg, inlineCodeFg, linkColor)
                        }
                    }.getOrElse {
                        listOf(MarkdownBlock.Paragraph(AnnotatedString(block.content.trim('\n'))))
                    }
                }
                markdown.forEach { element ->
                    when (element) {
                        MarkdownBlock.Rule -> HorizontalDivider(
                            modifier = Modifier.padding(vertical = 3.dp),
                            thickness = 0.75.dp,
                            color = textColor.copy(alpha = 0.18f),
                        )
                        is MarkdownBlock.Heading -> Text(
                            text = element.text,
                            color = textColor,
                            fontSize = if (element.level <= 2) 16.5.sp else 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 22.5.sp,
                        )
                        is MarkdownBlock.Quote -> Row(
                            modifier = Modifier.height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier.width(2.5.dp).fillMaxHeight().background(
                                    color = if (isUser) Color.White.copy(alpha = 0.55f) else palette.accent.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(2.dp),
                                ),
                            )
                            Text(
                                text = element.text,
                                color = textColor.copy(alpha = 0.86f),
                                fontSize = 15.5.sp,
                                lineHeight = 22.5.sp,
                            )
                        }
                        is MarkdownBlock.Paragraph -> Text(
                            text = element.text,
                            color = textColor,
                            fontSize = 15.5.sp,
                            lineHeight = 22.5.sp,
                        )
                    }
                }
            }
        }
    }
}

private val ruleRegex = Regex("""^\s*([-*_])\1{2,}\s*$""")
private val headingRegex = Regex("""^(#{1,4})\s+(.+)$""")
private val quoteRegex = Regex("""^>\s?(.*)$""")
private val bulletRegex = Regex("""^(\s*)[-*]\s+(.+)$""")

private fun parseMarkdownBlocks(
    source: String,
    parseInline: (String) -> AnnotatedString,
): List<MarkdownBlock> = buildList {
    val lines = mutableListOf<String>()
    var inQuote = false

    fun flushLines() {
        if (lines.isEmpty()) return
        val content = lines.joinToString("\n").trim('\n')
        if (inQuote) {
            add(MarkdownBlock.Quote(parseInline(content)))
        } else if (content.isNotBlank()) {
            add(MarkdownBlock.Paragraph(parseInline(content)))
        }
        lines.clear()
    }

    for (line in source.lineSequence()) {
        val heading = headingRegex.matchEntire(line)
        val quote = quoteRegex.matchEntire(line)
        when {
            ruleRegex.matches(line) -> {
                flushLines()
                add(MarkdownBlock.Rule)
                inQuote = false
            }
            heading != null -> {
                flushLines()
                add(MarkdownBlock.Heading(heading.groupValues[1].length, parseInline(heading.groupValues[2])))
                inQuote = false
            }
            quote != null -> {
                if (!inQuote) flushLines()
                inQuote = true
                lines.add(quote.groupValues[1])
            }
            else -> {
                if (inQuote) flushLines()
                inQuote = false
                val bullet = bulletRegex.matchEntire(line)
                lines.add(if (bullet == null) line else "${bullet.groupValues[1]}• ${bullet.groupValues[2]}")
            }
        }
    }
    flushLines()
}

// Android ICU4C-safe regex: all literal brackets escaped, numbered groups only (no named-group reflection or possessive quantifiers).
private val inlineTokenRegex = Regex(
    listOf(
        """`([^`\n]+)`""",                                      // 1: inline code
        """\[([^\[\]\n]+)\]\((file://[^)\s]+)\)""",             // 2: fileLabel, 3: fileUrl
        """\[([^\[\]\n]+)\]\((https?://[^)\s]+)\)""",           // 4: webLabel, 5: webUrl
        """(file://[^\s<>)\]]+)""",                             // 6: bareFile
        """\*\*([^*\n]+)\*\*""",                                // 7: bold
        """~~([^~\n]+)~~""",                                    // 8: strike
        """(?<!\*)\*([^*\s](?:[^*\n]*?[^*\s])?)\*(?!\*)""",     // 9: italic
        """https?://[^\s<>)\]]+""",                             // bare web URL (full match)
    ).joinToString("|"),
)

private fun fileBasename(path: String): String {
    val name = path.substringBefore('#').substringBefore('?').trimEnd('/', '\\')
        .substringAfterLast('/').substringAfterLast('\\')
    return runCatching { URLDecoder.decode(name.replace("+", "%2B"), Charsets.UTF_8.name()) }.getOrDefault(name)
}

private fun parseInlineMarkdown(
    source: String,
    inlineCodeBg: Color,
    inlineCodeFg: Color,
    linkColor: Color,
): AnnotatedString = buildAnnotatedString {
    val fileStyle = SpanStyle(
        background = inlineCodeBg,
        color = linkColor,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
    )
    val linkStyles = TextLinkStyles(style = SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
    var last = 0
    for (match in inlineTokenRegex.findAll(source)) {
        append(source.substring(last, match.range.first))
        val g = match.groups
        val code = g[1]?.value
        val fileLabel = g[2]?.value
        val fileUrl = g[3]?.value
        val webLabel = g[4]?.value
        val webUrl = g[5]?.value
        val bareFile = g[6]?.value
        val bold = g[7]?.value
        val strike = g[8]?.value
        val italic = g[9]?.value
        when {
            code != null -> {
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = inlineCodeBg,
                        color = inlineCodeFg,
                        fontSize = 13.5.sp,
                    ),
                ) {
                    append(code)
                }
            }
            fileLabel != null && fileUrl != null -> {
                val label = if ('/' in fileLabel || '\\' in fileLabel) fileBasename(fileLabel) else fileLabel
                withStyle(fileStyle) { append(label.ifEmpty { fileBasename(fileUrl) }) }
            }
            webLabel != null && webUrl != null -> {
                withLink(LinkAnnotation.Url(webUrl, linkStyles)) {
                    append(webLabel)
                }
            }
            bareFile != null -> {
                val path = bareFile.trimEnd('.', ',', '。', '，')
                withStyle(fileStyle) { append(fileBasename(path)) }
                append(bareFile.substring(path.length))
            }
            bold != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(bold) }
            strike != null -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(strike) }
            italic != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(italic) }
            else -> {
                val url = match.value.trimEnd('.', ',', '。', '，', '!', '?', ';', ':')
                withLink(LinkAnnotation.Url(url, linkStyles)) {
                    append(url)
                }
                append(match.value.substring(url.length))
            }
        }
        last = match.range.last + 1
    }
    if (last < source.length) append(source.substring(last))
}
