package com.alezenonos.nestbaby.photos

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.DocumentsContract
import com.alezenonos.nestbaby.ui.importing.filesIn
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

/** A folder is read through the phone's own folder contract, as its picker gives it. */
class PhotoFolderTest {
    private val tree = DocumentsContract.buildTreeDocumentUri("com.example.files", "root:Saved")

    @Test
    fun everyNamedFileInTheFolderIsListedWithAnAddressInsideIt() =
        runBlocking<Unit> {
            val rows = listOf("root:Saved/a.jpg" to "a.jpg", "root:Saved/x" to null)
            val files = ContentResolver.wrap(Folder(rows)).filesIn(tree)
            val address = DocumentsContract.buildDocumentUriUsingTree(tree, "root:Saved/a.jpg").toString()
            assertEquals(listOf(SavedFile("a.jpg", address)), files)
        }

    @Test
    fun aFolderThatIsGoneIsAnError() {
        assertThrows(IOException::class.java) {
            runBlocking { ContentResolver.wrap(Folder(null)).filesIn(tree) }
        }
    }

    private inner class Folder(
        private val rows: List<Pair<String, String?>>?,
    ) : ContentProvider() {
        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor? {
            assertEquals(DocumentsContract.buildChildDocumentsUriUsingTree(tree, "root:Saved"), uri)
            return rows?.let { all ->
                MatrixCursor(projection).apply { all.forEach { (id, name) -> addRow(arrayOf(id, name)) } }
            }
        }

        override fun onCreate() = true

        override fun getType(uri: Uri): String? = null

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ): Uri? = null

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<out String>?,
        ) = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ) = 0
    }
}
