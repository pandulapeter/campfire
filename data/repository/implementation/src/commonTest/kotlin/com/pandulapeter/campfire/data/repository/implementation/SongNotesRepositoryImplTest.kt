/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.image.ImageIntake
import com.pandulapeter.campfire.data.model.image.ImageRefusal
import com.pandulapeter.campfire.data.model.library.conflictCopyName
import com.pandulapeter.campfire.data.model.notes.NewSongNote
import com.pandulapeter.campfire.data.model.notes.NewerSongNotesException
import com.pandulapeter.campfire.data.model.notes.NotedSong
import com.pandulapeter.campfire.data.model.notes.SongNote
import com.pandulapeter.campfire.data.model.notes.SongNotes
import com.pandulapeter.campfire.data.repository.implementation.base.testEnvironment
import com.pandulapeter.campfire.data.source.local.api.ImageShelf
import com.pandulapeter.campfire.data.source.local.api.LibraryChanges
import com.pandulapeter.campfire.data.source.local.api.LibraryFileLock
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import com.pandulapeter.campfire.data.source.local.api.SongNotesLocalSource
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SongNotesRepositoryImplTest {

    private val local = FakeSongNotesLocalSource()
    private val images = FakeImageLocalSource()
    private val pictures get() = images.shelves.getValue(ImageShelf.NOTES)

    private fun TestScope.repository() = SongNotesRepositoryImpl(
        songNotesLocalSource = local,
        imageLocalSource = images,
        libraryFileLock = LibraryFileLock(),
        libraryChanges = LibraryChanges(),
        environment = testEnvironment(),
    )

    private suspend fun SongNotesRepositoryImpl.add(text: String) =
        changeNotes(SONG, TEXT, added = listOf(NewSongNote(line = 0, content = SongNote.Content.Text(text))), removedIds = emptySet())

    private suspend fun SongNotesRepositoryImpl.remove(song: NotedSong, vararg ids: String) =
        changeNotes(song, TEXT, added = emptyList(), removedIds = ids.toSet())

    private suspend fun SongNotesRepositoryImpl.listed() = notes.first().data

    @Test
    fun `a change is made on what the file holds and is listed`() = runTest {
        val repository = repository()
        repository.loadNotesIfNeeded()
        repository.add("Here")
        // What a sync run wrote behind the repository's back.
        local.documents[NAME] = local.documents.getValue(NAME)
            .changed(SONG, TEXT, added = listOf(NewSongNote(line = null, content = SongNote.Content.Text("There"))), removedIds = emptySet())

        val changed = repository.add("Here too")

        assertEquals(setOf("Here", "There", "Here too"), changed.items.mapTo(hashSetOf()) { (it.content as SongNote.Content.Text).text })
        assertEquals(changed, local.documents[NAME])
        assertEquals(listOf(changed), repository.listed())
    }

    @Test
    fun `taking off what is not there writes nothing`() = runTest {
        repository().remove(SONG, "nothing")

        assertTrue(local.documents.isEmpty())
    }

    @Test
    fun `nothing is written over a document that cannot be read and no picture is left beside it`() = runTest {
        local.failures[NAME] = NewerSongNotesException()
        val repository = repository()

        assertFailsWith<NewerSongNotesException> { repository.add("Here") }
        assertFailsWith<NewerSongNotesException> { repository.addPicture(SONG, TEXT, line = 0, bytes = PHOTO, width = null) }

        assertTrue(local.documents.isEmpty())
        assertTrue(pictures.isEmpty())
    }

    @Test
    fun `a picture is kept while any song shows it`() = runTest {
        val repository = repository()
        val name = assertIs<ImageIntake.Accepted>(repository.addPicture(SONG, TEXT, line = 0, bytes = PHOTO, width = "50%")).name
        repository.addPicture(OTHER_SONG, TEXT, line = null, bytes = PHOTO, width = null)
        assertContentEquals(PHOTO, repository.loadPicture(name))

        repository.remove(SONG, local.documents.getValue(NAME).items.single().id)
        assertEquals(setOf(name), pictures.keys)

        repository.remove(OTHER_SONG, local.documents.getValue(SongNotes.fileNameFor(OTHER_SONG.fileName)).items.single().id)
        assertTrue(pictures.isEmpty())
        assertNull(repository.loadPicture(name))
    }

    @Test
    fun `a picture damaged where it is kept is put right as it is added again`() = runTest {
        val repository = repository()
        val name = assertIs<ImageIntake.Accepted>(repository.addPicture(SONG, TEXT, line = 0, bytes = PHOTO, width = null)).name
        pictures[name] = ByteArray(PHOTO.size)

        repository.addPicture(SONG, TEXT, line = 0, bytes = PHOTO, width = null)

        assertContentEquals(PHOTO, pictures[name])
    }

    @Test
    fun `what is no picture is refused and changes nothing`() = runTest {
        val answer = repository().addPicture(SONG, TEXT, line = 0, bytes = "text".encodeToByteArray(), width = null)

        assertEquals(ImageIntake.Refused(ImageRefusal.NOT_AN_IMAGE), answer)
        assertTrue(local.documents.isEmpty())
        assertTrue(pictures.isEmpty())
    }

    @Test
    fun `a picture a killed process left unnamed goes with the first read`() = runTest {
        repository().add("Here")
        pictures[STRAY] = PHOTO

        repository().loadNotesIfNeeded()

        assertTrue(pictures.isEmpty())
    }

    @Test
    fun `no picture goes while a document that may show it cannot be read or names it in its own way or none is there`() = runTest {
        pictures[STRAY] = PHOTO
        repository().loadNotesIfNeeded()
        assertEquals(setOf(STRAY), pictures.keys)

        local.failures["another.notes.json"] = NewerSongNotesException()
        repository().add("Here")
        repository().loadNotesIfNeeded()
        assertEquals(setOf(STRAY), pictures.keys)

        local.failures.clear()
        local.documents[NAME] = local.documents.getValue(NAME).let { notes ->
            notes.copy(items = notes.items.map { it.copy(unknownFields = """{"thumbnail":"$STRAY"}""") })
        }
        repository().loadNotesIfNeeded()
        assertEquals(setOf(STRAY), pictures.keys)
    }

    @Test
    fun `a refresh takes in what sync wrote`() = runTest {
        val repository = repository()
        repository.loadNotesIfNeeded()
        repository.add("Here")
        val synced = local.documents.getValue(NAME).let { it.changed(SONG, TEXT, added = emptyList(), removedIds = setOf(it.items.single().id)) }
        local.documents[NAME] = synced

        repository.refresh(setOf(NAME))

        assertEquals(listOf(synced), repository.listed())
    }

    /** Another device's version of [NAME], as sync keeps it beside this one's. */
    private fun putCopy(text: String, number: Int = 2) = copy(text, number).also { local.documents[it.fileName] = it }

    private fun copy(text: String, number: Int = 2) = SongNotes.emptyFor(SONG.fileName)
        .changed(SONG, TEXT, added = listOf(NewSongNote(line = 0, content = SongNote.Content.Text(text))), removedIds = emptySet())
        .copy(fileName = conflictCopyName(NAME, number))

    private fun textsOf(name: String) = local.documents[name]?.items.orEmpty().map { (it.content as SongNote.Content.Text).text }.toSet()

    @Test
    fun `a load folds what sync kept beside a document into it and empties the copies`() = runTest {
        repository().add("Here")
        val copies = listOf(putCopy("There"), putCopy("Elsewhere", number = 3))

        val loaded = repository().loadNotesIfNeeded()

        assertEquals(setOf("Here", "There", "Elsewhere"), textsOf(NAME))
        copies.forEach { assertEquals(it.emptied(), local.documents[it.fileName]) }
        assertEquals(local.documents.values.toSet(), loaded?.toSet())
    }

    @Test
    fun `a copy waits for its document and is folded once sync has brought that`() = runTest {
        val repository = repository()
        val copy = putCopy("There")
        repository.loadNotesIfNeeded()
        repository.rescan()
        assertEquals(mapOf(copy.fileName to copy), local.documents.toMap())

        local.documents[NAME] = copy("Here").copy(fileName = NAME)
        repository.refresh(setOf(NAME))

        assertEquals(setOf("Here", "There"), textsOf(NAME))
        assertEquals(copy.emptied(), local.documents[copy.fileName])
    }

    @Test
    fun `nothing is folded during a sync run and everything after it`() = runTest {
        val repository = repository()
        repository.loadNotesIfNeeded()
        repository.add("Here")

        val during = repository.withUpkeepHeld {
            val copy = putCopy("There")
            repository.refresh(setOf(copy.fileName))
            repository.withUpkeepHeld { repository.rescan() }
            textsOf(NAME)
        }

        assertEquals(setOf("Here"), during)
        assertEquals(setOf("Here", "There"), textsOf(NAME))
    }

    @Test
    fun `a run that fails or is stopped has what it brought folded all the same`() = runTest {
        val repository = repository()
        repository.loadNotesIfNeeded()
        repository.add("Here")

        assertFailsWith<LibraryStorageException> {
            repository.withUpkeepHeld {
                repository.refresh(setOf(putCopy("There").fileName))
                throw LibraryStorageException("Offline")
            }
        }
        assertEquals(setOf("Here", "There"), textsOf(NAME))

        val run = launch {
            repository.withUpkeepHeld {
                repository.refresh(setOf(putCopy("Elsewhere", number = 3).fileName))
                awaitCancellation()
            }
        }
        runCurrent()
        run.cancelAndJoin()
        assertEquals(setOf("Here", "There", "Elsewhere"), textsOf(NAME))
    }

    @Test
    fun `no picture goes during a sync run that may bring the document showing it and one nobody shows goes after it`() = runTest {
        val repository = repository()
        val shown = assertIs<ImageIntake.Accepted>(repository.addPicture(SONG, TEXT, line = 0, bytes = PHOTO, width = null)).name

        repository.withUpkeepHeld {
            pictures[STRAY] = PHOTO
            pictures[AHEAD] = PHOTO
            // The first read of the process, which tidies, and a picture taken off.
            repository.loadNotesIfNeeded()
            repository.remove(SONG, local.documents.getValue(NAME).items.single().id)
            assertEquals(setOf(shown, STRAY, AHEAD), pictures.keys)
            val arrived = SongNotes.emptyFor(OTHER_SONG.fileName)
                .changed(OTHER_SONG, TEXT, added = listOf(NewSongNote(line = null, content = SongNote.Content.Picture(AHEAD, width = null))), removedIds = emptySet())
            local.documents[arrived.fileName] = arrived
            repository.refresh(setOf(arrived.fileName))
        }

        assertEquals(setOf(AHEAD), pictures.keys)
    }

    @Test
    fun `a refresh and a rescan fold what sync has just kept`() = runTest {
        val repository = repository()
        repository.loadNotesIfNeeded()
        local.documents[NAME] = SongNotes.emptyFor(SONG.fileName)
        val first = putCopy("There")

        repository.refresh(setOf(NAME, first.fileName))
        assertEquals(setOf("There"), textsOf(NAME))

        putCopy("Elsewhere", number = 3)
        repository.rescan()
        assertEquals(setOf("There", "Elsewhere"), textsOf(NAME))
        assertEquals(local.documents.values.toSet(), repository.listed()?.toSet())
    }

    @Test
    fun `a copy is left as it is while its document cannot be read or written and folded by a later refresh`() = runTest {
        val copy = putCopy("There")
        val document = SongNotes.emptyFor(SONG.fileName).also { local.documents[NAME] = it }
        val before = mapOf(copy.fileName to copy, NAME to document)
        local.failures[NAME] = NewerSongNotesException()
        val repository = repository()
        repository.loadNotesIfNeeded()
        assertEquals(before, local.documents.toMap())

        local.failures.clear()
        local.unwritable = NAME
        repository.refresh(setOf(NAME))
        assertEquals(before, local.documents.toMap())

        local.unwritable = null
        repository.refresh(setOf(NAME))
        assertEquals(setOf("There"), textsOf(NAME))
        assertEquals(copy.emptied(), local.documents[copy.fileName])
    }

    @Test
    fun `a fold cut off before the copy was emptied leaves the notes in both and nothing to do`() = runTest {
        val copy = putCopy("There")
        local.documents[NAME] = SongNotes.emptyFor(SONG.fileName)
        local.unwritable = copy.fileName
        repository().loadNotesIfNeeded()
        assertEquals(copy, local.documents[copy.fileName])
        val folded = local.documents[NAME]

        local.unwritable = null
        repository().loadNotesIfNeeded()

        assertEquals(setOf("There"), textsOf(NAME))
        assertEquals(mapOf(NAME to folded, copy.fileName to copy), local.documents.toMap())
    }

    @Test
    fun `whatever order sync brings the versions of a document in and folds come between none of their notes is lost`() = runTest {
        repeat(200) { seed ->
            val random = Random(seed)
            local.documents.clear()
            // What the folder holds under the document's name and its numbers; this device starts with any one of them, in step.
            val folder = List(3) { putCopy("Version $it", number = it + 2) }.mapIndexed { index, version ->
                if (index == 0) version.copy(fileName = NAME) else version
            }
            local.documents.clear()
            var inStep = folder.random(random).copy(fileName = NAME)
            local.documents[NAME] = inStep
            val repository = repository()
            repository.loadNotesIfNeeded()
            folder.shuffled(random).forEach { arriving ->
                val here = local.documents[arriving.fileName]
                // As the engine does: a file changed here since keeps its name, and the other version is numbered.
                val kept = if (here == null || here == inStep) arriving else arriving.copy(fileName = conflictCopyName(NAME, 9))
                local.documents[kept.fileName] = kept
                if (kept.fileName == NAME) inStep = kept
                if (random.nextBoolean()) repository.refresh(setOf(kept.fileName))
            }
            repository.rescan()

            assertEquals(setOf("Version 0", "Version 1", "Version 2"), textsOf(NAME), "seed $seed")
        }
    }

    private class FakeSongNotesLocalSource : SongNotesLocalSource {

        val documents = mutableMapOf<String, SongNotes>()

        /** Documents that are there and cannot be read, and why. */
        val failures = mutableMapOf<String, Exception>()

        /** The document every write of which fails. */
        var unwritable: String? = null

        override suspend fun loadAll() = SongNotesLocalSource.LoadedNotes(readable = documents.values.toList(), unreadable = failures.keys.toSet())

        override suspend fun load(fileName: String): SongNotes? = failures[fileName]?.let { throw it } ?: documents[fileName]

        override suspend fun save(notes: SongNotes) {
            if (notes.fileName == unwritable) throw LibraryStorageException("No room.")
            documents[notes.fileName] = notes
        }
    }

    private companion object {
        val SONG = NotedSong(fileName = "house.cho", title = "House", artist = "The Animals")
        val OTHER_SONG = NotedSong(fileName = "other.cho", title = "Other", artist = "")
        val NAME = SongNotes.fileNameFor(SONG.fileName)
        val PHOTO = png(width = 40, height = 30)
        const val TEXT = "Some words"
        const val STRAY = "0123456789abcdef.png"
        const val AHEAD = "fedcba9876543210.png"
    }
}
