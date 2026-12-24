package com.alezenonos.nestbaby.photos

import java.io.File

/**
 * Remembers in [folder] whose the photos on this phone are. When the server ends a session, the parent was not
 * asked, and these [files] may be the only copies: they stay, encrypted, until that parent signs in again. They go
 * when the parent chooses to leave, or when another parent signs in.
 */
class PhotosOwner(
    private val folder: File,
    private val files: PhotoFiles,
) {
    private val disk = WholeFiles(folder) { true }

    // Between the choice to leave and the phone being cleared, a round still running must not note the parent again.
    private var leaving = false

    /** The parent [userId] is signed in: the photos are theirs, and those of anyone else go. */
    @Synchronized
    fun use(userId: String) {
        val noted = noted()
        if (leaving || noted == userId) return
        if (noted != null) files.clear()
        disk.write(NOTE, userId.toByteArray())
    }

    /** The parent chose to sign out or to delete their account: the photos go when the phone is cleared. */
    @Synchronized
    fun letGo() {
        leaving = true
        File(folder, NOTE).delete()
    }

    /** The phone's copy of the log was cleared. */
    @Synchronized
    fun phoneCleared() {
        leaving = false
        if (noted() == null) files.clear()
    }

    private fun noted(): String? = disk.read(NOTE)?.let { String(it) }

    private companion object {
        const val NOTE = "owner"
    }
}
