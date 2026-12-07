package com.floatneko.mobile.service

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.floatneko.mobile.ui.i18n.AppStrings
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

data class DownloadedAttachment(
    val cacheFile: File,
    val publicPath: String?,
    val mimeType: String,
)

data class TextPreviewResult(val text: String, val truncated: Boolean)

object FileDownloader {
    private val previewableMimeTypes = setOf(
        "application/json", "application/xml", "application/javascript", "application/x-javascript",
        "application/typescript", "application/yaml", "application/x-yaml", "application/toml",
        "application/sql", "application/x-sh", "application/x-httpd-php",
    )
    private val previewableExtensions = setOf(
        "txt", "md", "markdown", "json", "jsonl", "js", "mjs", "cjs", "ts", "tsx", "jsx",
        "kt", "kts", "java", "py", "rb", "go", "rs", "c", "h", "cpp", "hpp", "cc", "cs",
        "swift", "sh", "bash", "zsh", "ps1", "bat", "cmd", "sql", "xml", "html", "htm",
        "css", "scss", "less", "yaml", "yml", "toml", "ini", "cfg", "conf", "env", "log",
        "csv", "tsv", "gradle", "properties", "diff", "patch", "gitignore", "dockerfile",
    )

    fun isPreviewableTextFile(filename: String, mimeType: String?): Boolean {
        val mime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        val name = filename.substringAfterLast('/').substringAfterLast('\\').lowercase()
        val extension = name.substringAfterLast('.', "")
        return mime.startsWith("text/") || mime in previewableMimeTypes ||
            extension in previewableExtensions || name == "dockerfile"
    }

    suspend fun fetchTextPreview(
        client: OkHttpClient,
        url: String,
        strings: AppStrings,
        bearerToken: String? = null,
        maxBytes: Int = 256 * 1024,
    ): TextPreviewResult = withContext(Dispatchers.IO) {
        require(maxBytes >= 0)
        val previewClient = client.newBuilder()
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder().url(url).get().apply {
            bearerToken?.let { header("Authorization", "Bearer $it") }
        }.build()

        previewClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException(strings.downloadFailed.format(response.code))
            val body = response.body ?: throw IOException(strings.emptyResponse)
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            val output = ByteArrayOutputStream()
            body.byteStream().use { input ->
                var remaining = maxBytes.toLong() + 1
                while (remaining > 0) {
                    val count = input.read(buffer, 0, minOf(remaining, buffer.size.toLong()).toInt())
                    if (count == -1) break
                    output.write(buffer, 0, count)
                    remaining -= count
                }
            }
            val bytes = output.toByteArray()
            TextPreviewResult(
                text = String(bytes, 0, minOf(bytes.size, maxBytes), Charsets.UTF_8).removePrefix("\uFEFF"),
                truncated = bytes.size > maxBytes,
            )
        }
    }

    private fun sanitizeName(raw: String): String {
        val cleaned = raw.replace(Regex("""[\\/:*?"<>|\x00-\x1f]"""), "_").trim()
        return cleaned.takeUnless { it.isBlank() || it == "." || it == ".." }.orEmpty().ifBlank { "attachment_${System.currentTimeMillis()}.bin" }.take(120)
    }

    suspend fun downloadAndSave(
        context: Context,
        client: OkHttpClient,
        url: String,
        filename: String,
        mimeType: String?,
        saveToGallery: Boolean,
        strings: AppStrings,
        bearerToken: String? = null,
    ): DownloadedAttachment = withContext(Dispatchers.IO) {
        val dlClient = client.newBuilder()
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(90, TimeUnit.SECONDS)
            .build()

        val request = Request.Builder().url(url).apply {
            bearerToken?.let { header("Authorization", "Bearer $it") }
        }.build()
        val safeName = sanitizeName(filename)
        val root = File(context.cacheDir, "downloads").apply { mkdirs() }
        val dir = Files.createTempDirectory(root.toPath(), "attachment-").toFile()
        val target = File(dir, safeName)
        var resolvedMime = mimeType?.substringBefore(';')?.trim().orEmpty()

        try {
            dlClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException(strings.downloadFailed.format(response.code))
                if (resolvedMime.isBlank() || resolvedMime == "application/octet-stream") {
                    resolvedMime = response.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
                }
                val body = response.body ?: throw IOException(strings.emptyResponse)
                body.byteStream().use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }

            if (resolvedMime.isBlank() || resolvedMime == "application/octet-stream") {
                resolvedMime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(target.extension.lowercase())
                    ?: "application/octet-stream"
            }

            val publicPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val gallery = saveToGallery && resolvedMime.startsWith("image/", ignoreCase = true)
                val directory = if (gallery) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_DOWNLOADS
                val relativePath = "$directory/FloatNeko"
                val collection = if (gallery) MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    else MediaStore.Downloads.EXTERNAL_CONTENT_URI
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
                    put(MediaStore.MediaColumns.MIME_TYPE, resolvedMime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(collection, values) ?: throw IOException(strings.saveFailed)
                try {
                    val output = resolver.openOutputStream(uri) ?: throw IOException(strings.saveFailed)
                    output.use { out -> target.inputStream().use { it.copyTo(out) } }
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    if (resolver.update(uri, values, null, null) == 0) throw IOException(strings.saveFailed)
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
                relativePath
            } else {
                null
            }
            DownloadedAttachment(target, publicPath, resolvedMime)
        } catch (e: Exception) {
            target.delete()
            dir.delete()
            throw e
        }
    }

    fun openFile(context: Context, file: File, mimeType: String, chooserTitle: String): Boolean {
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        }.getOrDefault(false)
    }
}
