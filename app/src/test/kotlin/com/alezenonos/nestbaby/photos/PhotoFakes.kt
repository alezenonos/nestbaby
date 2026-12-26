package com.alezenonos.nestbaby.photos

import com.alezenonos.nestbaby.logbook.LogContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.Instant

/** The phones, the store and the family that the tests of [FamilyPhotos] share. */
@OptIn(ExperimentalCoroutinesApi::class)
open class FamilyPhotosSetup {
    @TempDir lateinit var folder: File

    internal data class Parent(
        override val authorId: String = "user-me",
        override val familyId: String = "fam1",
        override val childId: String = "child1",
        val members: Int = 2,
        val other: String? = null,
    ) : LogContext {
        override val hasOtherParent get() = members > 1

        override fun isOtherParent(userId: String) = userId == other

        override fun nameOf(userId: String) = "Someone"
    }

    internal val table = FakeTable()
    internal val server = FakeServer()
    internal val context = MutableStateFlow<LogContext?>(Parent())
    internal val pictures = FakePictures()

    internal fun phone(name: String = "a") = PhotoFiles(File(folder, name))

    internal fun CoroutineScope.photos(
        files: PhotoFiles = phone(),
        from: PhotoTable = table,
        worker: CoroutineDispatcher = Dispatchers.Unconfined,
    ): FamilyPhotos {
        val owner = PhotosOwner(File(folder, "owner"), files)
        val parts = PhotoParts(from, server, files, TestSafe, pictures, owner)
        return FamilyPhotos(parts, context, this, worker) { Instant.parse("2026-12-23T10:00:00Z") }
    }

    internal fun test(body: suspend TestScope.() -> Unit) = runTest(UnconfinedTestDispatcher(), testBody = body)

    internal val photoKey = PhotoLock.newKey()

    internal fun row(
        id: String,
        memory: String = "m1",
        key: FamilyKey = server.key,
        createdAt: String = "2026-12-23 10:00:00Z",
    ) = PhotoRow(id, "fam1", memory, key.id, PhotoLock.lockKey(photoKey, key.secret, id), "user-sam", createdAt)
}

internal class FakeTable : PhotoTable {
    val stored = MutableStateFlow(emptyList<PhotoRow>())
    val unsent = mutableSetOf<String>()
    var sendAtOnce = false
    var memoryComes = true
    val entries = mutableSetOf("e1")
    var broken = false
    var cleared = false
    var beforeDelete: suspend () -> Unit = {}

    override fun rows(familyId: String) = stored.map { rows -> rows.filter { it.familyId == familyId } }

    override suspend fun ids() = stored.value.map { it.id }.toSet()

    override suspend fun idsWhileIn(familyId: String) = ids().takeUnless { cleared }

    override suspend fun unsentIds(): Set<String> = unsent

    override suspend fun awaitMemory(memoryId: String) = memoryComes

    override suspend fun awaitEntry(entryId: String) = entryId in entries

    override suspend fun insert(row: PhotoRow) {
        check(!broken)
        if (!sendAtOnce) unsent += row.id
        stored.value += row
    }

    override suspend fun delete(id: String) {
        check(!broken)
        beforeDelete()
        stored.value = stored.value.filterNot { it.id == id }
    }
}

internal class FakeServer : PhotoServer {
    val key = FamilyKey("k1", PhotoLock.newKey(), inUse = true)
    var known = listOf(key)
    val files = mutableMapOf<String, ByteArray>()
    var offline = false
    var tries = 0
    var downloads = 0
    val received = mutableListOf<String>()
    var takesReceipts = true
    var refuse: (String) -> Boolean = { false }

    private fun reach() {
        tries++
        if (offline) throw ServerUnreachable()
    }

    override suspend fun keys(familyId: String): List<FamilyKey> {
        reach()
        return known
    }

    override suspend fun upload(
        path: String,
        bytes: ByteArray,
    ): Boolean {
        reach()
        if (refuse(path)) return false
        files[path] = bytes
        return true
    }

    override suspend fun download(path: String): ByteArray? {
        reach()
        downloads++
        return files[path].takeUnless { refuse(path) }
    }

    override suspend fun received(ids: List<String>): Boolean {
        reach()
        if (takesReceipts) received += ids
        return takesReceipts
    }
}

internal class FakePictures : PictureReader {
    var meanwhile: () -> Unit = {}
    val dropped = mutableListOf<String>()

    override suspend fun read(address: String): Picture? {
        meanwhile()
        return Picture("small $address".toByteArray(), "full $address".toByteArray()).takeIf { address != "broken" }
    }

    override suspend fun preview(address: String) = read(address)?.small

    override suspend fun drop(address: String) {
        dropped += address
    }
}
