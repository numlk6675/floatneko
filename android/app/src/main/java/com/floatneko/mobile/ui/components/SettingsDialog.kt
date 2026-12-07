package com.floatneko.mobile.ui.components

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.floatneko.mobile.BuildConfig
import com.floatneko.mobile.data.AppTheme
import com.floatneko.mobile.data.ChatUiState
import com.floatneko.mobile.data.ConnectionMode
import com.floatneko.mobile.ui.i18n.AppLanguage
import com.floatneko.mobile.ui.i18n.LocalAppStrings
import com.floatneko.mobile.ui.theme.LocalAppPalette
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsDialog(
    state: ChatUiState,
    onSelectTheme: (AppTheme) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleSound: () -> Unit,
    onToggleNotifications: () -> Unit,
    onToggleSegmented: () -> Unit,
    onSwitchConnectionMode: (ConnectionMode) -> Unit,
    onQrScanned: (String) -> Unit,
    onOpenManualPairing: () -> Unit,
    onCheckUpdate: () -> Unit,
    onDownloadInstallUpdate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    val context = LocalContext.current
    val qrLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val raw = result.contents?.trim().orEmpty()
        if (raw.isNotBlank()) onQrScanned(raw)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.canvas)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surface)
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = strings.back,
                        tint = palette.textPrimary,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    text = strings.settings,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                )
            }
            HorizontalDivider(color = palette.borderSubtle, thickness = 0.6.dp)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 1. Theme section
                SettingsCard(title = strings.theme, icon = Icons.Rounded.Palette) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val swatches = mapOf(
                            AppTheme.DUSK to Color(0xFFA68CFF),
                            AppTheme.TELEGRAM to Color(0xFF5EB5F7),
                            AppTheme.DAY to Color(0xFF6652DE),
                        )
                        AppTheme.entries.forEach { t ->
                            val active = state.theme == t
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) palette.accent.copy(alpha = 0.18f) else palette.inputBg)
                                    .border(
                                        1.dp,
                                        if (active) palette.accent else palette.borderSubtle,
                                        RoundedCornerShape(12.dp),
                                    )
                                    .clickable { onSelectTheme(t) }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(swatches[t] ?: palette.accent),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = strings.themeName(t),
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (active) palette.textPrimary else palette.textSecondary,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                SettingsCard(title = strings.language, icon = Icons.Rounded.Language) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { language ->
                            FilterChip(
                                selected = language == state.language,
                                onClick = { onSelectLanguage(language) },
                                label = { Text(strings.languageName(language)) },
                            )
                        }
                    }
                }

                // 2. Chat experience switches
                SettingsCard(title = strings.chatExperience, icon = Icons.Rounded.Tune) {
                    SettingsToggleRow(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        title = strings.bubbleSound,
                        subtitle = strings.bubbleSoundDescription,
                        checked = state.soundEnabled,
                        onToggle = onToggleSound,
                    )
                    HorizontalDivider(color = palette.borderSubtle, thickness = 0.5.dp)
                    SettingsToggleRow(
                        icon = Icons.Rounded.Notifications,
                        title = strings.backgroundNotifications,
                        subtitle = strings.backgroundNotificationsDescription,
                        checked = state.notificationsEnabled,
                        onToggle = onToggleNotifications,
                    )
                    HorizontalDivider(color = palette.borderSubtle, thickness = 0.5.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                                    )
                                }.onFailure {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", context.packageName, null),
                                            ),
                                        )
                                    }
                                }
                            }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            strings.systemNotificationSettings,
                            modifier = Modifier.weight(1f),
                            fontSize = 14.sp,
                            color = palette.textPrimary,
                        )
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    HorizontalDivider(color = palette.borderSubtle, thickness = 0.5.dp)
                    SettingsToggleRow(
                        icon = Icons.Rounded.Tune,
                        title = strings.naturalSplitting,
                        subtitle = strings.naturalSplittingDescription,
                        checked = state.segmentedChat,
                        onToggle = onToggleSegmented,
                    )
                }

                // 3. Desktop connection & QR pairing
                SettingsCard(
                    title = strings.desktopGateway,
                    icon = if (state.wsConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                ) {
                    val activeModeLabel = if (state.connectionMode == ConnectionMode.LAN) strings.lanMode else strings.tailscaleMode
                    Text(
                        text = if (state.wsConnected) "${strings.gatewayConnected} · $activeModeLabel" else strings.disconnected,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (state.wsConnected) Color(0xFF34D399) else Color(0xFFFBBF24),
                    )
                    ConnectionModeChips(
                        state.connectionMode,
                        enabled = !state.pairingTesting,
                        onSelect = onSwitchConnectionMode,
                    )
                    val selectedAddress = (if (state.connectionMode == ConnectionMode.LAN) state.lanUrl else state.tailscaleUrl)
                        .ifBlank { state.config.serverUrl }
                    if (selectedAddress.isNotBlank()) {
                        Text(
                            text = selectedAddress,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            color = palette.textPrimary,
                        )
                    }
                    if (state.pairingTesting) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = palette.accent)
                    } else if (state.pairingError.isNotBlank()) {
                        Text(state.pairingError, fontSize = 12.sp, color = Color(0xFFFB7185))
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            enabled = !state.pairingTesting,
                            onClick = {
                                val opts = ScanOptions().apply {
                                    setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                    setPrompt(strings.settingsQrPrompt)
                                    setBeepEnabled(false)
                                    setOrientationLocked(true)
                                }
                                qrLauncher.launch(opts)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = Color.White,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.QrCodeScanner, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.scanToPair, fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = onOpenManualPairing,
                            enabled = !state.pairingTesting,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(strings.manualSetup, fontSize = 13.sp, color = palette.textPrimary)
                        }
                    }
                }

                // 4. In-app one-tap APK update
                SettingsCard(title = strings.appUpdates, icon = Icons.Rounded.SystemUpdate) {
                    val latest = state.meta?.latestApk
                    val latestLabel = latest?.versionName?.let { "v$it" } ?: strings.unknown
                    val sizeMb = if ((latest?.sizeBytes ?: 0L) > 0L) {
                        String.format("%.2f MB", (latest!!.sizeBytes) / (1024.0 * 1024.0))
                    } else {
                        ""
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = strings.currentVersion.format(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = palette.textPrimary,
                            )
                            Text(
                                text = if (state.hasNewVersion) {
                                    strings.desktopNewVersion.format(latestLabel, sizeMb).trimEnd()
                                } else {
                                    strings.desktopVersion.format(latestLabel, sizeMb).trimEnd()
                                },
                                fontSize = 12.sp,
                                color = if (state.hasNewVersion) palette.accent else palette.textSecondary,
                            )
                        }
                        if (state.hasNewVersion) {
                            Text(
                                text = "NEW",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(palette.accent)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }

                    if (state.updateDownloading) {
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (state.updateProgress / 100f).coerceIn(0f, 1f) },
                            color = palette.accent,
                            trackColor = palette.inputBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape),
                        )
                        Text(
                            text = strings.downloadingInstaller.format(state.updateProgress),
                            fontSize = 12.sp,
                            color = palette.textSecondary,
                        )
                    }

                    if (state.updateError.isNotBlank()) {
                        Text(
                            text = state.updateError,
                            fontSize = 12.sp,
                            color = Color(0xFFFCA5A5),
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onCheckUpdate,
                            enabled = !state.checkingUpdate && !state.updateDownloading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp), tint = palette.textPrimary)
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (state.checkingUpdate) strings.checkingUpdate else strings.checkUpdates,
                                fontSize = 13.sp,
                                color = palette.textPrimary,
                            )
                        }
                        Button(
                            onClick = onDownloadInstallUpdate,
                            enabled = state.hasNewVersion && !state.updateDownloading && state.wsConnected,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = Color.White,
                                disabledContainerColor = palette.inputBg,
                                disabledContentColor = palette.textSecondary,
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.SystemUpdate, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = when {
                                    state.updateDownloading -> strings.downloading
                                    state.hasNewVersion -> strings.installUpdate
                                    else -> strings.alreadyLatest
                                },
                                fontSize = 13.sp,
                            )
                        }
                    }
                    // Suppress unused context warning while keeping clean hook
                    context.packageName
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    val palette = LocalAppPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surface)
            .border(0.75.dp, palette.borderSubtle, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, null, tint = palette.accent, modifier = Modifier.size(18.dp))
            Text(
                text = title,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
            )
        }
        content()
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, tint = palette.textSecondary, modifier = Modifier.size(19.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = palette.textPrimary)
            Text(subtitle, fontSize = 11.5.sp, color = palette.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.accent,
            ),
        )
    }
}
