package com.floatneko.mobile.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.floatneko.mobile.data.ConnectionConfig
import com.floatneko.mobile.data.ConnectionMode
import com.floatneko.mobile.data.detectConnectionModeFromUrl
import com.floatneko.mobile.data.parsePairingLink
import com.floatneko.mobile.ui.i18n.LocalAppStrings
import com.floatneko.mobile.ui.theme.LocalAppPalette
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

@Composable
fun PairingDialog(
    initialConfig: ConnectionConfig,
    testing: Boolean,
    error: String,
    dismissible: Boolean,
    onSave: (String, String, ConnectionMode) -> Unit,
    onDismiss: () -> Unit,
    onInvalidQr: () -> Unit,
    tailscaleUrl: String = "",
    lanUrl: String = "",
    activeMode: ConnectionMode = detectConnectionModeFromUrl(initialConfig.serverUrl),
    initialMode: ConnectionMode = activeMode,
) {
    val strings = LocalAppStrings.current
    val palette = LocalAppPalette.current
    var quickLink by remember { mutableStateOf("") }
    var mode by remember(initialMode) { mutableStateOf(initialMode) }
    val drafts = remember { mutableStateMapOf<ConnectionMode, String>() }
    var token by remember { mutableStateOf(initialConfig.token) }
    val serverUrl = drafts[mode] ?: when {
        mode == activeMode && initialConfig.serverUrl.isNotBlank() -> initialConfig.serverUrl
        mode == ConnectionMode.LAN -> lanUrl
        else -> tailscaleUrl
    }

    val qrLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val raw = result.contents?.trim().orEmpty()
        if (raw.isNotBlank()) {
            quickLink = raw
            val parsed = parsePairingLink(raw)
            if (parsed == null) {
                onInvalidQr()
            } else {
                mode = detectConnectionModeFromUrl(parsed.serverUrl)
                drafts[mode] = parsed.serverUrl
                if (parsed.token.isNotBlank()) {
                    token = parsed.token
                    onSave(parsed.serverUrl, parsed.token, mode)
                }
            }
        }
    }

    Dialog(onDismissRequest = { if (dismissible && !testing) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(palette.surface)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = strings.connectGateway,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                    )
                }
                if (dismissible) {
                    IconButton(onClick = onDismiss, enabled = !testing) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = palette.textSecondary)
                    }
                }
            }

            ConnectionModeChips(mode, enabled = !testing, onSelect = { mode = it })

            OutlinedButton(
                onClick = {
                    val opts = ScanOptions().apply {
                        setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                        setPrompt(strings.pairingQrPrompt)
                        setBeepEnabled(false)
                        setOrientationLocked(true)
                    }
                    qrLauncher.launch(opts)
                },
                enabled = !testing,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
            ) {
                Icon(
                    Icons.Rounded.QrCodeScanner,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = strings.scanGateway,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.accent,
                )
            }

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = palette.borderSubtle,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary,
                focusedContainerColor = palette.inputBg,
                unfocusedContainerColor = palette.inputBg,
            )

            OutlinedTextField(
                value = quickLink,
                onValueChange = { raw ->
                    quickLink = raw
                    val parsed = parsePairingLink(raw)
                    if (parsed != null && parsed.token.isNotBlank()) {
                        mode = detectConnectionModeFromUrl(parsed.serverUrl)
                        drafts[mode] = parsed.serverUrl
                        token = parsed.token
                    }
                },
                enabled = !testing,
                label = { Text(strings.pastePairingLink, fontSize = 12.sp) },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = serverUrl,
                onValueChange = { drafts[mode] = it },
                enabled = !testing,
                label = { Text(if (mode == ConnectionMode.LAN) strings.lanAddress else strings.tailscaleAddress, fontSize = 12.sp) },
                placeholder = {
                    Text(if (mode == ConnectionMode.LAN) "http://10.x.x.x:8788" else "http://100.x.x.x:8788")
                },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                enabled = !testing,
                label = { Text(strings.pairingToken, fontSize = 12.sp) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                colors = fieldColors,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            if (error.isNotBlank()) {
                Text(
                    text = error,
                    fontSize = 12.sp,
                    color = Color(0xFFFCA5A5),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x26EF4444))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }

            Spacer(Modifier.height(2.dp))
            Button(
                onClick = { onSave(serverUrl, token, detectConnectionModeFromUrl(serverUrl, mode)) },
                enabled = !testing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                if (testing) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                } else {
                    Text(
                        text = strings.saveAndConnect,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Default,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ConnectionModeChips(
    selectedMode: ConnectionMode,
    enabled: Boolean,
    onSelect: (ConnectionMode) -> Unit,
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ConnectionMode.entries.forEach { mode ->
            FilterChip(
                selected = mode == selectedMode,
                onClick = { onSelect(mode) },
                enabled = enabled,
                label = { Text(if (mode == ConnectionMode.LAN) strings.lanMode else strings.tailscaleMode) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
