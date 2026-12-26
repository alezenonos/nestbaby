package com.alezenonos.nestbaby.photos

import com.alezenonos.nestbaby.logbook.LogContext
import com.alezenonos.nestbaby.logbook.MemoryEdit
import com.alezenonos.nestbaby.logbook.MemoryRow
import com.alezenonos.nestbaby.logbook.MemoryTable
import com.alezenonos.nestbaby.reports.ToldFailures
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import java.io.IOException

/** Design (2026-12-23-photos-on-memories-design.md): saved photos attach to imported memories by file name. */
@OptIn(ExperimentalCoroutinesApi::class)
class SavedPhotosFlowTest {
    @RegisterExtension val told = ToldFailures()

    private data class Parent(
        override val authorId: String = "user-me",
        override val familyId: String = "fam1",
        override val childId: String = "child1",
    ) : LogContext {
        override fun nameOf(userId: String) = "Someone"
    }

    private val context = MutableStateFlow<LogContext?>(Parent())
    private val memories = FakeMemories()
    private val store = FakeStore()

    private fun CoroutineScope.flow() = SavedPhotosFlow(memories, store, context, this)

    private fun test(body: suspend TestScope.() -> Unit) = runTest(UnconfinedTestDispatcher(), testBody = body)

    private fun file(name: String) = SavedFile(name, "content://$name")

    private fun SavedPhotosFlow.found() = (state.value.step as SavedPhotosStep.Found).match

    private fun SavedPhotosFlow.done() = state.value.step as SavedPhotosStep.Done

    @Test
    fun `a folder's photos are matched to memories by name, and the missing ones listed by memory`() =
        test {
            memories.rows.value =
                listOf(
                    memory("m1", "First smile", """["smile.jpg"]"""),
                    memory("m2", "First word", """["word.jpg"]"""),
                    memory("m3", "At the beach", null),
                )
            val flow = backgroundScope.flow()
            assertEquals(listOf("First smile", "First word"), flow.missing.value)
            flow.choose(Folder(listOf(file("SMILE.JPG"), file("unrelated.jpg"))))
            val match = flow.found()
            assertEquals(listOf(SavedPhoto("m1", "smile.jpg", "content://SMILE.JPG")), match.toAdd)
            assertEquals(listOf("First word"), match.missing)
            assertEquals(0, match.alreadyHere)
            assertEquals(emptyList<SavedPhoto>(), store.added, "nothing is added before the parent agrees")
        }

    @Test
    fun `after a tap the photos are added, and the folder chosen again has nothing new`() =
        test {
            memories.rows.value =
                listOf(memory("m1", "First smile", """["a.jpg","b.jpg"]"""), memory("m2", "Word", """["c.jpg"]"""))
            val flow = backgroundScope.flow()
            val folder = listOf(file("a.jpg"), file("b.jpg"), file("c.jpg"))
            flow.choose(Folder(folder))
            flow.add()
            assertEquals(SavedPhotosStep.Done(added = 3, failed = 0), flow.state.value.step)
            val added = store.added.map { it.memoryId to it.name }
            assertEquals(listOf("m1" to "a.jpg", "m1" to "b.jpg", "m2" to "c.jpg"), added)
            assertEquals(emptyList<String>(), flow.missing.value)

            flow.forget()
            assertEquals(SavedPhotosState(), flow.state.value)
            flow.choose(Folder(folder))
            assertEquals(SavedMatch(emptyList(), emptyList(), alreadyHere = 3, noRoom = 0), flow.found())
            assertEquals(3, flow.found().alreadyHere)
        }

    @Test
    fun `a saved copy's folder brings back the photos this phone no longer has`() =
        test {
            val lost = "aaaaaaaa-0000-4000-8000-000000000041"
            val imported = "aaaaaaaa-0000-4000-8000-000000000042"
            val nowhere = "aaaaaaaa-0000-4000-8000-000000000043"
            memories.rows.value =
                listOf(
                    memory("m1", "First walk", null),
                    memory("m2", "First smile", """["smile.jpg","word.jpg"]"""),
                    memory("m3", "At the beach", null),
                )
            store.photos.value =
                mapOf(
                    "m1" to List(2) { Photo("p$it", "m1") } + Photo(lost, "m1", here = false, gone = true),
                    "m2" to
                        listOf(
                            Photo(imported, "m2", here = false, sourceName = "smile.jpg", gone = true),
                            Photo("p9", "m2", sourceName = "word.jpg"),
                        ),
                    "m3" to
                        listOf(
                            Photo(nowhere, "m3", here = false, gone = true),
                            Photo("arriving", "m3", here = false),
                        ),
                )
            val flow = backgroundScope.flow()
            assertEquals(listOf("First walk", "First smile", "At the beach"), flow.missing.value)
            val folder = listOf(file("2026-12-06-$lost.jpg"), file("smile.jpg"), file("2026-12-06-arriving.jpg"))
            flow.choose(Folder(folder))
            val found = flow.found()
            assertEquals(listOf(lost, imported), found.toAdd.map { it.id })
            val addresses = found.toAdd.map { it.address }
            assertEquals(listOf("content://2026-12-06-$lost.jpg", "content://smile.jpg"), addresses)
            assertEquals(listOf("At the beach"), found.missing)
            assertEquals(listOf(1, 0), listOf(found.alreadyHere, found.noRoom))

            store.before = { store.photos.value = mapOf("m1" to store.photos.value["m1"].orEmpty()) }
            flow.add()
            assertEquals(listOf(lost), store.added.map { it.id }, "the other one was deleted meanwhile")
            assertEquals(SavedPhotosStep.Done(added = 1, failed = 0), flow.state.value.step)
        }

    @Test
    fun `a photo whose file got a copy number is found, and kept under the name the memory uses`() =
        test {
            memories.rows.value =
                listOf(
                    memory("m1", "Smile", """["a.jpg"]"""),
                    memory("m2", "Word", """["b.jpg"]"""),
                    memory("m3", "Walk", """["c.jpg"]"""),
                )
            val folder = listOf(file("a 1.jpg"), file("b (2).JPG"), file("c(12).jpg"))
            val flow = backgroundScope.flow()
            flow.choose(Folder(folder))
            val expected =
                listOf(
                    SavedPhoto("m1", "a.jpg", "content://a 1.jpg"),
                    SavedPhoto("m2", "b.jpg", "content://b (2).JPG"),
                    SavedPhoto("m3", "c.jpg", "content://c(12).jpg"),
                )
            assertEquals(expected, flow.found().toAdd)
            assertEquals(emptyList<String>(), flow.found().missing)
            flow.add()
            flow.choose(Folder(folder))
            assertEquals(SavedMatch(emptyList(), emptyList(), alreadyHere = 3, noRoom = 0), flow.found())
        }

    @Test
    fun `the file with the exact name is used before a copy of it`() =
        test {
            memories.rows.value = listOf(memory("m1", "Smile", """["a.jpg"]"""))
            val flow = backgroundScope.flow()
            for (folder in listOf(listOf("a.jpg", "a 1.jpg"), listOf("a 1.jpg", "a.jpg"))) {
                flow.choose(Folder(folder.map(::file)))
                assertEquals(listOf("content://a.jpg"), flow.found().toAdd.map { it.address })
            }
        }

    @Test
    fun `a file that another memory names is not taken for a copy`() =
        test {
            memories.rows.value =
                listOf(memory("m1", "Smile", """["a.jpg"]"""), memory("m2", "Word", """["a 1.jpg"]"""))
            val flow = backgroundScope.flow()
            flow.choose(Folder(listOf(file("a 1.jpg"))))
            assertEquals(listOf(SavedPhoto("m2", "a 1.jpg", "content://a 1.jpg")), flow.found().toAdd)
            assertEquals(listOf("Smile"), flow.found().missing)
        }

    @Test
    fun `a name that only looks alike is not taken for a copy`() =
        test {
            memories.rows.value = listOf(memory("m1", "Smile", """["a.jpg"]"""))
            val flow = backgroundScope.flow()
            val others = listOf("a1.jpg", "a 2026.jpg", "a 1.png", "a one.jpg", "ba 1.jpg", "a 1 b.jpg")
            flow.choose(Folder(others.map(::file)))
            assertEquals(emptyList<SavedPhoto>(), flow.found().toAdd)
            assertEquals(listOf("Smile"), flow.found().missing)
        }

    @Test
    fun `a lost photo comes back from a file that got a copy number`() =
        test {
            val lost = "aaaaaaaa-0000-4000-8000-000000000041"
            val imported = "aaaaaaaa-0000-4000-8000-000000000042"
            memories.rows.value =
                listOf(memory("m1", "First walk", null), memory("m2", "First smile", """["smile.jpg"]"""))
            store.photos.value =
                mapOf(
                    "m1" to listOf(Photo(lost, "m1", here = false, gone = true)),
                    "m2" to listOf(Photo(imported, "m2", here = false, sourceName = "smile.jpg", gone = true)),
                )
            val flow = backgroundScope.flow()
            flow.choose(Folder(listOf(file("2026-12-06-$lost (1).jpg"), file("smile 1.jpg"))))
            val found = flow.found().toAdd.map { it.id to it.address }
            val expected =
                listOf(lost to "content://2026-12-06-$lost (1).jpg", imported to "content://smile 1.jpg")
            assertEquals(expected, found)

            flow.choose(Folder(listOf(file("2026-12-06-$lost.jpg"), file("2026-12-06-$lost (1).jpg"))))
            assertEquals(listOf("content://2026-12-06-$lost.jpg"), flow.found().toAdd.map { it.address })
        }

    @Test
    fun `a memory never gets more than three photos`() =
        test {
            store.photos.value = mapOf("m1" to List(2) { Photo("p$it", "m1") })
            memories.rows.value = listOf(memory("m1", "Party", """["a.jpg","b.jpg"]"""))
            val flow = backgroundScope.flow()
            assertEquals(listOf("Party"), flow.missing.value)
            flow.choose(Folder(listOf(file("a.jpg"), file("b.jpg"))))
            assertEquals(listOf("a.jpg"), flow.found().toAdd.map { it.name })
            assertEquals(1, flow.found().noRoom)
        }

    @Test
    fun `a photo that is not in the folder does not take the place of one that is`() =
        test {
            store.photos.value = mapOf("m1" to List(2) { Photo("p$it", "m1") })
            memories.rows.value = listOf(memory("m1", "Party", """["a.jpg","b.jpg"]"""))
            val flow = backgroundScope.flow()
            flow.choose(Folder(listOf(file("b.jpg"))))
            assertEquals(listOf("b.jpg"), flow.found().toAdd.map { it.name })
            assertEquals(emptyList<String>(), flow.found().missing, "it would not fit any more")
            assertEquals(1, flow.found().noRoom)
        }

    @Test
    fun `a photo the other parent added meanwhile is not added twice`() =
        test {
            memories.rows.value =
                listOf(memory("m1", "Smile", """["a.jpg"]"""), memory("m2", "Word", """["b.jpg"]"""))
            val flow = backgroundScope.flow()
            flow.choose(Folder(listOf(file("a.jpg"), file("b.jpg"))))
            store.photos.value = mapOf("m1" to listOf(Photo("theirs", "m1", sourceName = "a.jpg")))
            flow.add()
            assertEquals(listOf("b.jpg"), store.added.map { it.name })
            assertEquals(SavedPhotosStep.Done(added = 1, failed = 0), flow.state.value.step)
        }

    @Test
    fun `a file that is not a picture is counted, and the others are added`() =
        test {
            memories.rows.value =
                listOf(memory("m1", "Smile", """["broken.jpg"]"""), memory("m2", "Word", """["b.jpg"]"""))
            store.answers["broken.jpg"] = NOT_ADDED
            val flow = backgroundScope.flow()
            flow.choose(Folder(listOf(file("broken.jpg"), file("b.jpg"))))
            flow.add()
            assertEquals(1 to 1, flow.done().added to flow.done().failed)
        }

    @Test
    fun `without the family's key it stops at once and says so, and can be tried again`() =
        test {
            memories.rows.value =
                listOf(memory("m1", "Smile", """["a.jpg"]"""), memory("m2", "Word", """["b.jpg"]"""))
            store.answers["a.jpg"] = NO_KEY_YET
            val flow = backgroundScope.flow()
            flow.choose(Folder(listOf(file("a.jpg"), file("b.jpg"))))
            flow.add()
            assertEquals(NO_KEY_YET, flow.state.value.message)
            assertEquals(2, flow.found().toAdd.size)
            store.answers.clear()
            flow.add()
            assertEquals(SavedPhotosState(SavedPhotosStep.Done(added = 2, failed = 0)), flow.state.value)
        }

    @Test
    fun `the button is gone from the tap itself, before the first photo is begun`() =
        runTest {
            memories.rows.value = listOf(memory("m1", "Smile", """["a.jpg"]"""))
            val flow = backgroundScope.flow()
            flow.choose(Folder(listOf(file("a.jpg"))))
            runCurrent()
            flow.add()
            assertEquals(SavedPhotosStep.Adding(now = 1, of = 1), flow.state.value.step)
            assertEquals(emptyList<SavedPhoto>(), store.added)
        }

    @Test
    fun `progress counts the photo being added`() =
        test {
            memories.rows.value =
                listOf(memory("m1", "Smile", """["a.jpg"]"""), memory("m2", "Word", """["b.jpg"]"""))
            val gate = CompletableDeferred<Unit>()
            store.before = { if (it.name == "b.jpg") gate.await() }
            val flow = backgroundScope.flow()
            flow.choose(Folder(listOf(file("a.jpg"), file("b.jpg"))))
            flow.add()
            assertEquals(SavedPhotosStep.Adding(now = 2, of = 2), flow.state.value.step)
            gate.complete(Unit)
            assertEquals(SavedPhotosStep.Done(added = 2, failed = 0), flow.state.value.step)
        }

    @Test
    fun `signing out while photos are added stops the rest and shows nothing`() =
        test {
            memories.rows.value =
                listOf(memory("m1", "Smile", """["a.jpg"]"""), memory("m2", "Word", """["b.jpg"]"""))
            val gate = CompletableDeferred<Unit>()
            store.before = { gate.await() }
            val flow = backgroundScope.flow()
            flow.choose(Folder(listOf(file("a.jpg"), file("b.jpg"))))
            flow.add()
            flow.forget()
            gate.complete(Unit)
            assertEquals(listOf("a.jpg"), store.added.map { it.name })
            assertEquals(SavedPhotosState(), flow.state.value)
        }

    @Test
    fun `another family's phone gets none of the rest`() =
        test {
            memories.rows.value =
                listOf(memory("m1", "Smile", """["a.jpg"]"""), memory("m2", "Word", """["b.jpg"]"""))
            val flow = backgroundScope.flow()
            flow.choose(Folder(listOf(file("a.jpg"), file("b.jpg"))))
            store.before = {
                context.value = Parent(familyId = "fam2")
                yield()
            }
            flow.add()
            assertEquals(listOf("a.jpg"), store.added.map { it.name })
            assertEquals(SavedPhotosState(), flow.state.value)
        }

    @Test
    fun `a folder that cannot be opened says so`() =
        test {
            val flow = backgroundScope.flow()
            flow.choose(Folder { throw IOException("gone") })
            assertEquals(SavedPhotosState(message = FOLDER_UNREADABLE), flow.state.value)
        }

    @Test
    fun `leaving while the folder is read shows nothing afterwards`() =
        test {
            val gate = CompletableDeferred<Unit>()
            val flow = backgroundScope.flow()
            val folder =
                Folder {
                    gate.await()
                    emptyList()
                }
            flow.choose(folder)
            assertEquals(SavedPhotosStep.Looking, flow.state.value.step)
            flow.forget()
            gate.complete(Unit)
            assertEquals(SavedPhotosState(), flow.state.value)
        }

    @Test
    fun `a second tap on the button adds nothing twice`() =
        test {
            memories.rows.value = listOf(memory("m1", "Smile", """["a.jpg"]"""))
            val gate = CompletableDeferred<Unit>()
            store.before = { gate.await() }
            val flow = backgroundScope.flow()
            flow.choose(Folder(listOf(file("a.jpg"))))
            flow.add()
            flow.add()
            gate.complete(Unit)
            assertEquals(1, store.added.size)
        }

    @Test
    fun `what a folder has for one family is not shown to, or added for, another`() =
        test {
            memories.rows.value = listOf(memory("m1", "Smile", """["a.jpg"]"""))
            val flow = backgroundScope.flow()
            flow.choose(Folder(listOf(file("a.jpg"))))
            context.value = Parent(familyId = "fam2")
            assertEquals(SavedPhotosState(), flow.state.value)
            flow.add()
            assertEquals(emptyList<SavedPhoto>(), store.added)
        }

    @Test
    fun `memories that arrive while the folder is read are matched too`() =
        test {
            context.value = null
            val gate = CompletableDeferred<Unit>()
            val flow = backgroundScope.flow()
            val folder =
                Folder {
                    gate.await()
                    listOf(file("a.jpg"))
                }
            flow.choose(folder)
            gate.complete(Unit)
            assertEquals(SavedPhotosStep.Looking, flow.state.value.step, "the family is not known yet")
            memories.rows.value = listOf(memory("m1", "Smile", """["a.jpg"]"""))
            context.value = Parent()
            assertEquals(1, flow.found().toAdd.size)
        }

    @Test
    fun `a photo whose memory was deleted meanwhile is not counted as added`() =
        test {
            memories.rows.value =
                listOf(
                    memory("m1", "Smile", """["a.jpg"]"""),
                    memory("m2", "Word", """["b.jpg"]"""),
                    memory("m3", "Walk", """["c.jpg"]"""),
                )
            store.answers["b.jpg"] = MEMORY_GONE
            val flow = backgroundScope.flow()
            flow.choose(Folder(listOf(file("a.jpg"), file("b.jpg"), file("c.jpg"))))
            memories.rows.value = memories.rows.value.filterNot { it.id == "m1" }
            flow.add()
            assertEquals(listOf("c.jpg"), store.added.map { it.name })
            assertEquals(SavedPhotosStep.Done(added = 1, failed = 0), flow.state.value.step)
        }

    @Test
    fun `a memory that filled up meanwhile is left as it is, and that is said`() =
        test {
            memories.rows.value = listOf(memory("m1", "Party", """["a.jpg"]"""))
            val flow = backgroundScope.flow()
            flow.choose(Folder(listOf(file("a.jpg"))))
            store.photos.value = mapOf("m1" to List(3) { Photo("p$it", "m1") })
            flow.add()
            assertEquals(emptyList<SavedPhoto>(), store.added)
            assertEquals(0 to 1, flow.done().added to flow.done().noRoom)
            assertEquals(0, flow.done().failed)
        }

    @Test
    fun `each photo is made ready just before it is added, and one that cannot be is left out`() =
        test {
            memories.rows.value =
                listOf(memory("m1", "Smile", """["a.jpg","b.jpg"]"""), memory("m2", "Word", """["c.jpg"]"""))
            val asked = mutableListOf<String>()
            val zipped =
                Folder(
                    ready = { address ->
                        assertEquals(asked.size, store.added.size + if ("content://b.jpg" in asked) 1 else 0)
                        asked += address
                        if (address == "content://b.jpg") throw IOException("damaged")
                        "file://$address"
                    },
                ) { listOf(file("a.jpg"), file("b.jpg"), file("c.jpg")) }
            val flow = backgroundScope.flow()
            flow.choose(zipped)
            assertEquals(emptyList<String>(), asked, "nothing is taken out before the parent agrees")
            flow.add()
            assertEquals(listOf("content://a.jpg", "content://b.jpg", "content://c.jpg"), asked)
            assertEquals(listOf("file://content://a.jpg", "file://content://c.jpg"), store.added.map { it.address })
            assertEquals(SavedPhotosStep.Done(added = 2, failed = 1), flow.state.value.step)
            assertEquals(listOf("damaged"), told.messages)
        }

    @Test
    fun `a copy that cannot be opened has a message of its own`() =
        test {
            val flow = backgroundScope.flow()
            flow.choose(Folder(unreadable = COPY_UNREADABLE) { throw IOException("not a zip") })
            assertEquals(SavedPhotosState(message = COPY_UNREADABLE), flow.state.value)
            assertEquals(listOf("not a zip"), told.messages)
        }

    @Test
    fun `the folder is given back once it is no longer needed`() =
        test {
            memories.rows.value = listOf(memory("m1", "Smile", """["a.jpg"]"""))
            val flow = backgroundScope.flow()
            val first = Folder(listOf(file("a.jpg")))
            val second = Folder(listOf(file("a.jpg")))
            flow.choose(first)
            assertEquals(0, first.closed)
            flow.choose(second)
            assertEquals(1, first.closed)
            flow.add()
            assertEquals(1, second.closed)
            val third = Folder(emptyList())
            flow.choose(third)
            flow.forget()
            assertEquals(1, third.closed)
            val broken = Folder { throw IOException("gone") }
            flow.choose(broken)
            assertEquals(1, broken.closed)
        }

    @Test
    fun `leaving gives the folder back, but not while photos are being added`() =
        test {
            memories.rows.value = listOf(memory("m1", "Smile", """["a.jpg"]"""))
            val flow = backgroundScope.flow()
            val left = Folder(listOf(file("a.jpg")))
            flow.choose(left)
            flow.leave()
            assertEquals(1, left.closed)
            assertEquals(SavedPhotosState(), flow.state.value)

            val agreed = Folder(listOf(file("a.jpg")))
            flow.choose(agreed)
            store.before = {
                flow.leave()
                assertEquals(0, agreed.closed)
            }
            flow.add()
            assertEquals(1, agreed.closed)
            assertEquals(SavedPhotosStep.Done(added = 1, failed = 0), flow.state.value.step)
        }

    @Test
    fun `C7 a parent who is no longer in the family keeps nothing of the folder`() =
        test {
            memories.rows.value = listOf(memory("m1", "Smile", """["a.jpg"]"""))
            val flow = backgroundScope.flow()
            val gate = CompletableDeferred<Unit>()
            val arriving =
                Folder {
                    gate.await()
                    emptyList()
                }
            for (folder in listOf(Folder(listOf(file("a.jpg"))), arriving)) {
                context.value = Parent()
                flow.choose(folder)
                context.value = null
                assertEquals(1, folder.closed)
                assertEquals(SavedPhotosState(), flow.state.value)
            }
        }

    @Test
    fun `names that cannot be read, and nobody signed in, ask for nothing`() =
        test {
            memories.rows.value = listOf(memory("m1", "Smile", "not a list"), memory("m2", "Word", "[1,null]"))
            val flow = backgroundScope.flow()
            assertEquals(emptyList<String>(), flow.missing.value)
            context.value = null
            memories.rows.value = listOf(memory("m1", "Smile", """["a.jpg"]"""))
            assertEquals(emptyList<String>(), flow.missing.value)
            flow.add()
            assertEquals(SavedPhotosState(), flow.state.value)
        }

    @Test
    fun `the texts count in plain words`() {
        assertEquals("1 photo", photosText(1))
        assertEquals("12 photos", photosText(12))
        assertEquals("1 photo added", addedText(SavedPhotosStep.Done(added = 1, failed = 0)))
        assertEquals("No photos added", addedText(SavedPhotosStep.Done(added = 0, failed = 2)))
    }

    private fun memory(
        id: String,
        title: String,
        names: String?,
    ) = MemoryRow(id, "fam1", "child1", title, "2026-12-01", null, "user-me", photoNames = names)
}

private class Folder(
    override val unreadable: String = FOLDER_UNREADABLE,
    private val ready: (String) -> String = { it },
    private val list: suspend () -> List<SavedFile>,
) : PhotoFolder {
    constructor(files: List<SavedFile>) : this(list = { files })

    var closed = 0

    override suspend fun files() = list()

    override suspend fun ready(address: String) = ready.invoke(address)

    override fun close() {
        closed++
    }
}

private class FakeMemories : MemoryTable {
    val rows = MutableStateFlow(emptyList<MemoryRow>())

    override fun rows(
        familyId: String,
        childId: String,
    ) = rows.map { all -> all.filter { it.familyId == familyId && it.childId == childId } }

    override suspend fun insert(row: MemoryRow) = error("not used")

    override suspend fun update(edit: MemoryEdit) = error("not used")

    override suspend fun delete(id: String) = error("not used")
}

private class FakeStore : PhotoStore {
    override val canAdd: suspend () -> Boolean = { error("not used") }
    override val photos = MutableStateFlow(emptyMap<String, List<Photo>>())
    val added = mutableListOf<SavedPhoto>()
    val answers = mutableMapOf<String, String>()
    var before: suspend (SavedPhoto) -> Unit = {}

    override suspend fun addSaved(photo: SavedPhoto): String? {
        before(photo)
        answers[photo.name]?.let { return it }
        added += photo
        val shown = Photo("new-${photo.name}", photo.memoryId, sourceName = photo.name)
        photos.value += photo.memoryId to photos.value[photo.memoryId].orEmpty() + shown
        return null
    }

    override fun add(
        memoryId: String,
        picked: List<String>,
    ) = error("not used")

    override fun addToNappy(
        entryId: String,
        picked: String,
    ) = error("not used")

    override fun drop(picked: String) = error("not used")

    override fun remove(ids: Set<String>) = error("not used")

    override suspend fun picture(
        id: String,
        size: PhotoSize,
    ) = null

    override suspend fun preview(picked: String) = null
}
