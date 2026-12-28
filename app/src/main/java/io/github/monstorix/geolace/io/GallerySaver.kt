package io.github.monstorix.geolace.io

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Saves a PNG into the public Pictures/Geolace gallery folder. */
object GallerySaver {
    private const val FOLDER = "Geolace"

    fun save(context: Context, png: ByteArray, timestamp: Long = System.currentTimeMillis()): Uri {
        val name = SimpleDateFormat("yyyy-MM-dd-HHmmss", Locale.US).format(Date(timestamp)) + ".png"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithMediaStore(context, name, png)
        } else {
            saveToPublicDirectory(context, name, png)
        }
    }

    private fun saveWithMediaStore(context: Context, name: String, png: ByteArray): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/$FOLDER"
            )
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: error("Could not create image")
        try {
            resolver.openOutputStream(uri)?.use { it.write(png) } ?: error("Cannot open output")
            val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
        return uri
    }

    @Suppress("DEPRECATION")
    private fun saveToPublicDirectory(context: Context, name: String, png: ByteArray): Uri {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
            FOLDER
        )
        if (!dir.exists() && !dir.mkdirs()) error("Could not create Pictures/$FOLDER")
        val base = name.removeSuffix(".png")
        var file = File(dir, name)
        var suffix = 1
        while (file.exists()) {
            file = File(dir, "$base-$suffix.png")
            suffix++
        }
        file.outputStream().use { it.write(png) }
        MediaScannerConnection.scanFile(
            context,
            arrayOf(file.absolutePath),
            arrayOf("image/png"),
            null
        )
        return Uri.fromFile(file)
    }
}
