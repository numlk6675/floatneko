package com.floatneko.mobile.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.floatneko.mobile.data.ConnectionConfig
import com.floatneko.mobile.data.normalizeBaseUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

object ApkUpdater {
    suspend fun downloadApk(
        context: Context,
        client: OkHttpClient,
        config: ConnectionConfig,
        onProgress: (Int) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val base = normalizeBaseUrl(config.serverUrl)
        if (base.isBlank() || config.token.isBlank()) {
            throw IOException("尚未配置电脑网关地址与配对 Token")
        }
        val req = Request.Builder()
            .url("$base/api/apk")
            .header("Authorization", "Bearer ${config.token}")
            .get()
            .build()

        val dir = File(context.cacheDir, "update").apply { mkdirs() }
        val target = File(dir, "floatneko-update.apk")
        val tmp = File(dir, "floatneko-update.apk.tmp")

        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                throw IOException("下载失败（HTTP ${resp.code}）")
            }
            val body = resp.body ?: throw IOException("安装包响应为空")
            val total = body.contentLength()
            body.byteStream().use { input ->
                tmp.outputStream().use { output ->
                    val buf = ByteArray(16 * 1024)
                    var copied = 0L
                    var lastPct = -1
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        copied += read
                        if (total > 0) {
                            val pct = ((copied * 100L) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct)
                            }
                        }
                    }
                    output.flush()
                }
            }
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
        onProgress(100)
        target
    }

    /**
     * Returns true if the system installer was launched, or false if the user was redirected to
     * grant "Install unknown apps" permission first.
     */
    fun launchInstall(context: Context, apkFile: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
        return true
    }
}
