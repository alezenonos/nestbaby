package com.alezenonos.nestbaby.photos

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.time.Duration
import java.time.Instant
import java.util.UUID

/**
 * Where the phone's camera puts a photo it takes for the app: a file in the app's cache, which the gallery and its
 * cloud backup do not see. The file is deleted once the photo is saved, encrypted, or given up.
 */
class CameraPhotos(
    private val context: Context,
) {
    private val folder = File(context.cacheDir, "camera")

    /** The addresses of these files start with it. */
    val authority = "${context.packageName}.camera"

    /** The address of a new file for the camera to fill. */
    fun newAddress(): Uri {
        tidyCamera(folder, Instant.now())
        folder.mkdirs()
        return FileProvider.getUriForFile(context, authority, File(folder, "${UUID.randomUUID()}.jpg"))
    }

    /** Deletes what a closed or stopped app left behind. */
    fun tidy() = tidyCamera(folder, Instant.now())

    /** Deletes every file, as when the parent signs out. */
    fun clear() {
        folder.deleteRecursively()
    }
}

/**
 * Deletes the files in [folder] that are over a day old [now]. Younger ones may be in use: the phone can stop the
 * app while its camera is open, and start it again for the photo.
 */
internal fun tidyCamera(
    folder: File,
    now: Instant,
) {
    val oldest = now.minus(Duration.ofDays(1)).toEpochMilli()
    folder
        .listFiles()
        .orEmpty()
        .filter { it.lastModified() < oldest }
        .forEach { it.delete() }
}
