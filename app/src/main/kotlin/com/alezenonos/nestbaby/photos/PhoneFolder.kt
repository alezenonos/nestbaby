package com.alezenonos.nestbaby.photos

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * The folder at [tree], as the phone's folder picker gave it, without the folders inside it. The app keeps its
 * access until [close]: the picker's own ends when the parent closes the app's screen, which must not stop
 * photos being added.
 */
class PhoneFolder(
    private val resolver: ContentResolver,
    private val tree: Uri,
    private val worker: CoroutineDispatcher = Dispatchers.IO,
) : PhotoFolder {
    override suspend fun files(): List<SavedFile> =
        withContext(worker) {
            try {
                resolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // This file app gives no lasting access; the picker's own will do while the screen is open.
            }
            val folder = DocumentsContract.getTreeDocumentId(tree)
            val columns =
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folder)
            val cursor = resolver.query(children, columns, null, null, null) ?: throw IOException("No such folder")
            cursor.use {
                buildList {
                    while (it.moveToNext()) {
                        val address = DocumentsContract.buildDocumentUriUsingTree(tree, it.getString(0))
                        if (!it.isNull(1)) add(SavedFile(it.getString(1), address.toString()))
                    }
                }
            }
        }

    override fun close() {
        try {
            resolver.releasePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // There was no lasting access to give up.
        }
    }
}

/** The saved copy at [uri], as the phone's file picker gave it, to take photos from. */
fun Context.savedCopy(uri: Uri): ZippedPhotos {
    val place = File(openCopies(cacheDir), UUID.randomUUID().toString())
    return ZippedPhotos(place) { contentResolver.openInputStream(uri) }
}
