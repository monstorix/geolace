package io.github.monstorix.geolace.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import io.github.monstorix.geolace.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

suspend fun shareBytes(context: Context, bytes: ByteArray, fileName: String, mimeType: String) {
    val uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeBytes(bytes)
        FileProvider.getUriForFile(context, context.packageName + ".files", file)
    }
    launchShareChooser(context, uri, fileName, mimeType)
}

suspend fun shareFile(context: Context, source: File, fileName: String, mimeType: String) {
    val uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val target = File(dir, fileName)
        if (source.canonicalPath != target.canonicalPath) {
            source.copyTo(target, overwrite = true)
        }
        FileProvider.getUriForFile(context, context.packageName + ".files", target)
    }
    launchShareChooser(context, uri, fileName, mimeType)
}

private suspend fun launchShareChooser(
    context: Context,
    uri: android.net.Uri,
    fileName: String,
    mimeType: String
) {
    withContext(Dispatchers.Main.immediate) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.share_chooser_title, fileName)))
    }
}

internal fun safeTitle(context: Context, title: String, extension: String): String {
    val cleaned = title.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        .ifBlank { context.getString(R.string.drawing_file_fallback) }
    return "$cleaned.$extension"
}
