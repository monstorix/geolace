package io.github.monstorix.geolace.io

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Saves an MP4 into the public Movies/Geolace folder. */
object VideoSaver {
    private const val FOLDER = "Geolace"

    suspend fun save(
        context: Context,
        source: File,
        timestamp: Long = System.currentTimeMillis()
    ): Uri = withContext(Dispatchers.IO) {
        val name = SimpleDateFormat("yyyy-MM-dd-HHmmss", Locale.US).format(Date(timestamp)) + ".mp4"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithMediaStore(context, source, name)
        } else {
            saveToPublicDirectory(context, source, name)
        }
    }

    private fun saveWithMediaStore(context: Context, source: File, name: String): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(
                MediaStore.Video.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_MOVIES}/$FOLDER"
            )
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: error("Could not create video")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { input -> input.copyTo(out) }
            } ?: error("Cannot open output")
            val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
        return uri
    }

    @Suppress("DEPRECATION")
    private fun saveToPublicDirectory(context: Context, source: File, name: String): Uri {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
            FOLDER
        )
        if (!dir.exists() && !dir.mkdirs()) error("Could not create Movies/$FOLDER")
        val base = name.removeSuffix(".mp4")
        var file = File(dir, name)
        var suffix = 1
        while (file.exists()) {
            file = File(dir, "$base-$suffix.mp4")
            suffix++
        }
        source.inputStream().use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        MediaScannerConnection.scanFile(
            context,
            arrayOf(file.absolutePath),
            arrayOf("video/mp4"),
            null
        )
        return Uri.fromFile(file)
    }
}
