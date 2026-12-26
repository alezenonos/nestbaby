package com.alezenonos.nestbaby.importing

import com.alezenonos.nestbaby.exporting.ENTRIES_FILE
import com.alezenonos.nestbaby.exporting.HEALTH_FILE
import com.alezenonos.nestbaby.exporting.MEMORIES_FILE
import com.alezenonos.nestbaby.logbook.LogContext
import java.io.BufferedInputStream
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream
import com.alezenonos.nestbaby.logbook.Milk as LoggedMilk

/** A file a parent picked, read but not saved: another app's export, or a copy saved from this app. */
interface ImportFile {
    /** The baby's name in the file, if it says. */
    val baby: String?

    /** The baby's profile in the file, if it has one. */
    val child: ImportedChild? get() = null

    /** How many babies the records belong to, as far as they say. */
    val babies: Int

    /** How many photos the file's memories name; those on entries are not brought in. */
    val photos: Int

    /** Whether it is a copy saved from this app, which holds the pictures too. */
    val savedCopy: Boolean get() = false

    /**
     * The file's records as rows of [context]'s family and baby, written by its parent as part of the
     * import [importId]. Ids in the file never choose the family. [known] are the ids the family has.
     * [unsaidMilk] is the milk of the bottles that do not say; without it they are left out.
     */
    fun rows(
        context: LogContext,
        importId: String,
        unsaidMilk: LoggedMilk?,
        known: Set<String>,
    ): ImportedRows
}

private val LOG_TABLES = setOf(ENTRIES_FILE, MEMORIES_FILE)
private val TABLES = LOG_TABLES + HEALTH_FILE
private val ZIP_START = "PK".toByteArray()

/**
 * Reads the file in [input], whichever of the kinds it is.
 *
 * [type] is the kind of file the phone says it is.
 *
 * @throws PhotoChosen if it is a picture.
 * @throws IllegalArgumentException if it is none of them.
 */
fun readImportFile(
    input: InputStream,
    type: String? = null,
): ImportFile {
    if (type?.startsWith("image/") == true) throw PhotoChosen()
    val file = BufferedInputStream(input)
    file.mark(ZIP_START.size)
    val zipped = ZIP_START.all { file.read() == it.toInt() }
    file.reset()
    return if (zipped) readZip(ZipInputStream(file)) else readNaraExport(readFile(file))
}

/** The parent chose a picture where the export file goes. */
class PhotoChosen : IllegalArgumentException()

private fun readZip(zip: ZipInputStream): ImportFile {
    // Only these are unpacked into memory, each up to the size limit. They come first, before any photos. A copy
    // saved before the health profile has no table of it, so anything else after the log ends the reading.
    val tables = mutableMapOf<String, String>()
    generateSequence { zip.nextEntry }
        .takeWhile { it.name in TABLES || !tables.keys.containsAll(LOG_TABLES) }
        .filter { it.name in TABLES }
        .forEach { tables[it.name] = readFile(zip) }
    return SavedCopy(tables[ENTRIES_FILE].orEmpty(), tables[MEMORIES_FILE].orEmpty(), tables[HEALTH_FILE])
}

/**
 * The id of the record that [part] of the file's record [sourceId] becomes in a family: the same each
 * time, on either parent's phone, and never one of another family.
 */
internal fun recordId(
    familyId: String,
    sourceId: String,
    part: Int = 0,
): String = UUID.nameUUIDFromBytes("$familyId/$sourceId/$part".toByteArray()).toString()
