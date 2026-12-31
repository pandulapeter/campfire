/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.songs

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.images.SaveWithDraftImagesUseCase
import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.domain.implementation.FakeRecentlyDeletedRepository
import com.pandulapeter.campfire.domain.implementation.ImageRepositoryStub
import com.pandulapeter.campfire.domain.implementation.RecordingSharedLinksRepository
import com.pandulapeter.campfire.domain.implementation.SetlistRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import com.pandulapeter.campfire.domain.implementation.TEST_PREFERENCES
import com.pandulapeter.campfire.domain.implementation.UserPreferencesRepositoryStub
import com.pandulapeter.campfire.domain.implementation.setlists.EditSetlistUseCaseImpl
import com.pandulapeter.campfire.domain.implementation.setlists.RestoreSetlistUseCaseImpl
import com.pandulapeter.campfire.domain.implementation.testSetlist
import com.pandulapeter.campfire.domain.implementation.testSong
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** An undone deletion, with whatever happened to the library since it. */
class RestoreSongUseCaseImplTest {

    private val files = mutableMapOf<String, String>()
    private val setlistFiles = mutableMapOf("gig.setlist.json" to testSetlist("gig.setlist.json", entries = listOf("b.cho")))
    private var preferences = TEST_PREFERENCES
    private var isStorageFull = false
    private var releases = 0
    private var onSongWritten: suspend () -> Unit = {}
    private val heldFiles = mutableSetOf<String>()
    private var isDraftWritable = true
    private val unsavedTexts = mutableListOf<EditorDraft>()
    private val confirmed = mutableListOf<String>()
    private val recentlyDeleted = FakeRecentlyDeletedRepository()
    private val deleted = DeletedSong(
        fileName = "a.cho",
        text = "Words",
        setlists = listOf(DeletedSong.Place("gig.setlist.json", listOf(Setlist.Entry("a.cho", transposition = 3), Setlist.Entry("b.cho")))),
        overrides = SongOverrides(transposition = 2),
    )

    @Test
    fun `the file and its setlists and what was kept for it are back`() = runTest {
        assertTrue(restoreDeleted())
        assertEquals(mapOf("a.cho" to "Words"), files)
        assertEquals(listOf(Setlist.Entry("a.cho", transposition = 3), Setlist.Entry("b.cho")), setlistFiles.getValue("gig.setlist.json").entries)
        assertEquals(mapOf("a.cho" to 2), preferences.transpositions)
    }

    @Test
    fun `a file that took the name since keeps it and everything names the numbered one`() = runTest {
        files["a.cho"] = "Another song"
        assertTrue(restoreDeleted())
        assertEquals(mapOf("a.cho" to "Another song", "a_(2).cho" to "Words"), files)
        assertEquals(listOf("a_(2).cho", "b.cho"), setlistFiles.getValue("gig.setlist.json").entries.map { it.songFileName })
        assertEquals(mapOf("a_(2).cho" to 2), preferences.transpositions)
    }

    @Test
    fun `what was typed and never saved is handed back under the name the song has and its pictures are held first`() = runTest {
        files["a.cho"] = "Another song"
        assertTrue(restore(recentlyDeleted.addSong(deleted.copy(unsavedTexts = listOf(EditorDraft(fileName = "a.cho", text = TYPED, startingTextHash = "1"))))))
        assertEquals(listOf(EditorDraft(fileName = "a_(2).cho", text = TYPED, startingTextHash = "1")), unsavedTexts)
        assertEquals(setOf("0123456789abcdef.png"), heldFiles)
        assertEquals(1, releases)
    }

    @Test
    fun `a text the device has no room for stays with the deletion - which brings the rest back once however often it is restored`() = runTest {
        val song = recentlyDeleted.addSong(deleted.copy(unsavedTexts = listOf(EditorDraft(fileName = "a.cho", text = "Typed"))))
        files["a.cho"] = "Another song"
        isDraftWritable = false
        repeat(3) { assertFailsWith<IllegalStateException> { restore(song) } }
        assertEquals(1, recentlyDeleted.entries.value?.size)
        isDraftWritable = true
        assertTrue(restore(song))
        assertEquals(listOf(EditorDraft(fileName = "a_(2).cho", text = "Typed")), unsavedTexts)
        assertEquals(mapOf("a.cho" to "Another song", "a_(2).cho" to "Words"), files.toMap())
        assertEquals(listOf("a_(2).cho", "b.cho"), setlistFiles.getValue("gig.setlist.json").entries.map { it.songFileName })
        assertEquals(0, recentlyDeleted.entries.value?.size)
    }

    @Test
    fun `a song that is back already is not written twice`() = runTest {
        files["a.cho"] = "Words"
        assertTrue(restoreDeleted())
        assertEquals(mapOf("a.cho" to "Words"), files)
        assertEquals(listOf("a.cho"), confirmed, "Said to sync as put back, though nothing was written")
        assertEquals(listOf("a.cho", "b.cho"), setlistFiles.getValue("gig.setlist.json").entries.map { it.songFileName })
    }

    @Test
    fun `a setlist deleted since stays deleted and the rest comes back`() = runTest {
        setlistFiles.clear()
        assertFalse(restoreDeleted())
        assertTrue(setlistFiles.isEmpty())
        assertEquals(mapOf("a.cho" to "Words"), files)
        assertEquals(mapOf("a.cho" to 2), preferences.transpositions)
    }

    @Test
    fun `a new setlist that took the name of a deleted one is left alone and the restore says so`() = runTest {
        val another = testSetlist("gig.setlist.json", entries = listOf("c.cho", "d.cho"))
        setlistFiles["gig.setlist.json"] = another
        assertFalse(restoreDeleted())
        assertEquals(another, setlistFiles["gig.setlist.json"])
        assertEquals(mapOf("a.cho" to "Words"), files)
    }

    @Test
    fun `a file that cannot be written leaves the setlists and the preferences alone`() = runTest {
        isStorageFull = true
        assertFailsWith<IllegalStateException> { restoreDeleted() }
        assertEquals(listOf("b.cho"), setlistFiles.getValue("gig.setlist.json").entries.map { it.songFileName })
        assertEquals(TEST_PREFERENCES, preferences)
    }

    @Test
    fun `a restored song is no longer listed and is not restored twice`() = runTest {
        restoreDeleted()
        assertEquals(0, recentlyDeleted.entries.value?.size)
        assertEquals(1, releases)
        files["a.cho"] = "Edited since"

        assertTrue(restoreDeleted())
        assertEquals(mapOf("a.cho" to "Edited since"), files)
    }

    @Test
    fun `a song has its place back in a setlist deleted after it and restored before it`() = runTest {
        val gig = recentlyDeleted.addSetlist(setlistFiles.remove("gig.setlist.json")!!)
        restoreSetlist(gig)

        assertTrue(restoreDeleted())
        assertEquals(listOf("a.cho", "b.cho"), setlistFiles.getValue("gig.setlist.json").entries.map { it.songFileName })
    }

    @Test
    fun `a song restored before the setlist deleted after it is in the setlist once that is restored`() = runTest {
        files["a.cho"] = "Another song"
        val song = recentlyDeleted.addSong(deleted)
        val gig = recentlyDeleted.addSetlist(setlistFiles.remove("gig.setlist.json")!!)

        assertTrue(restore(song))
        assertTrue(setlistFiles.isEmpty())
        restoreSetlist(gig)
        assertEquals(listOf(Setlist.Entry("a_(2).cho", transposition = 3), Setlist.Entry("b.cho")), setlistFiles.getValue("gig.setlist.json").entries)
    }

    @Test
    fun `a song goes back into the deleted setlist and not into the new one that took its name`() = runTest {
        val song = recentlyDeleted.addSong(deleted)
        recentlyDeleted.addSetlist(setlistFiles.getValue("gig.setlist.json"))
        val another = testSetlist("gig.setlist.json", entries = listOf("c.cho", "d.cho"))
        setlistFiles["gig.setlist.json"] = another

        assertTrue(restore(song))
        assertEquals(another, setlistFiles["gig.setlist.json"])
        assertEquals(listOf("a.cho", "b.cho"), recentlyDeleted.entries.value.orEmpty().filterIsInstance<RecentlyDeleted.Setlist>().single().setlist.entries.map { it.songFileName })
    }

    @Test
    fun `a song that was alone in a setlist deleted since stays out of the new one that took its name`() = runTest {
        val song = recentlyDeleted.addSong(deleted.copy(setlists = listOf(DeletedSong.Place("gig.setlist.json", listOf(Setlist.Entry("a.cho"))))))
        recentlyDeleted.addSetlist(testSetlist("gig.setlist.json"))
        val another = testSetlist("gig.setlist.json", entries = listOf("c.cho", "d.cho")).also { setlistFiles[it.fileName] = it }

        assertTrue(restore(song))
        assertEquals(another, setlistFiles["gig.setlist.json"])
        assertEquals(listOf("a.cho"), recentlyDeleted.entries.value.orEmpty().filterIsInstance<RecentlyDeleted.Setlist>().single().setlist.entries.map { it.songFileName })
    }

    @Test
    fun `a setlist deleted before its song and restored after it holds the song under its new name`() = runTest {
        val gig = recentlyDeleted.addSetlist(testSetlist("gig.setlist.json", entries = listOf("a.cho", "b.cho")))
        setlistFiles.clear()
        files["a.cho"] = "Another song"
        restoreDeleted()

        restoreSetlist(gig)
        assertEquals(listOf("a_(2).cho", "b.cho"), setlistFiles.getValue("gig.setlist.json").entries.map { it.songFileName })
    }

    @Test
    fun `a song goes back to its place in a setlist renamed since and not into the new one that took its name`() = runTest {
        val alone = deleted.copy(setlists = listOf(DeletedSong.Place("gig.setlist.json", listOf(Setlist.Entry("a.cho", transposition = 3)))))
        listOf(deleted, alone).forEach { deletedSong ->
            files.clear()
            setlistFiles.clear()
            setlistFiles["gig.setlist.json"] = testSetlist("gig.setlist.json", entries = deletedSong.setlists.single().entries.drop(1).map { it.songFileName })
            val song = recentlyDeleted.addSong(deletedSong)
            rename("gig.setlist.json", "gala")
            val another = testSetlist("gig.setlist.json", entries = listOf("c.cho", "d.cho")).also { setlistFiles[it.fileName] = it }

            assertTrue(restore(song))
            assertEquals(deletedSong.setlists.single().entries, setlistFiles.getValue("gala.setlist.json").entries)
            assertEquals(another, setlistFiles["gig.setlist.json"])
        }
    }

    @Test
    fun `a song stays out of a setlist made under the name of its own while it comes back`() = runTest {
        val another = testSetlist("gig.setlist.json", entries = listOf("b.cho"))
        onSongWritten = {
            setlistFiles[another.fileName] = another
            recentlyDeleted.forgetSetlist(another.fileName)
        }

        assertFalse(restoreDeleted())
        assertEquals(another, setlistFiles["gig.setlist.json"])
        assertEquals(mapOf("a.cho" to "Words"), files)
    }

    @Test
    fun `songs that stood side by side are in their order again whichever comes back first`() = runTest {
        val entries = listOf("x.cho", "a.cho", "b.cho").map { Setlist.Entry(it) }
        for (isFirstDeletedFirst in listOf(true, false)) {
            files.clear()
            setlistFiles["gig.setlist.json"] = testSetlist("gig.setlist.json", entries = listOf("x.cho"))
            val first = recentlyDeleted.addSong(deleted.copy(setlists = listOf(DeletedSong.Place("gig.setlist.json", entries))))
            val second = recentlyDeleted.addSong(deleted.copy(fileName = "b.cho", setlists = listOf(DeletedSong.Place("gig.setlist.json", entries - entries[1]))))

            listOf(first, second).let { if (isFirstDeletedFirst) it else it.reversed() }.forEach { assertTrue(restore(it)) }

            assertEquals(entries, setlistFiles.getValue("gig.setlist.json").entries)
        }
    }

    @Test
    fun `songs that were all of a setlist come back into it from the first one deleted`() = runTest {
        val entries = listOf("a.cho", "b.cho", "c.cho").map { Setlist.Entry(it) }
        setlistFiles["gig.setlist.json"] = testSetlist("gig.setlist.json")
        val songs = entries.indices.map {
            recentlyDeleted.addSong(deleted.copy(fileName = entries[it].songFileName, setlists = listOf(DeletedSong.Place("gig.setlist.json", entries.drop(it)))))
        }

        songs.forEach { assertTrue(restore(it)) }

        assertEquals(entries, setlistFiles.getValue("gig.setlist.json").entries)
    }

    @Test
    fun `the last song of a setlist comes back into it beside songs it never stood with`() = runTest {
        val alone = Setlist.Entry("b.cho", transposition = 3)
        setlistFiles["gig.setlist.json"] = testSetlist("gig.setlist.json", entries = listOf("d.cho"))
        val first = recentlyDeleted.addSong(deleted.copy(setlists = listOf(DeletedSong.Place("gig.setlist.json", listOf(Setlist.Entry("a.cho"), alone)))))
        val last = recentlyDeleted.addSong(deleted.copy(fileName = "b.cho", setlists = listOf(DeletedSong.Place("gig.setlist.json", listOf(alone)))))

        restore(first)
        assertTrue(restore(last))

        assertEquals(listOf(Setlist.Entry("d.cho"), alone), setlistFiles.getValue("gig.setlist.json").entries)
    }

    @Test
    fun `a song goes back to its place in a setlist restored under a number`() = runTest {
        val song = recentlyDeleted.addSong(deleted)
        val gig = recentlyDeleted.addSetlist(setlistFiles.getValue("gig.setlist.json"))
        val another = testSetlist("gig.setlist.json", entries = listOf("c.cho", "d.cho")).also { setlistFiles[it.fileName] = it }
        restoreSetlist(gig)

        assertTrue(restore(song))
        assertEquals(deleted.setlists.single().entries, setlistFiles.getValue("gig_(2).setlist.json").entries)
        assertEquals(another, setlistFiles["gig.setlist.json"])
    }

    @Test
    fun `a setlist’s rename cut off before the old file goes leaves the song a place in the new one`() = runTest {
        val song = recentlyDeleted.addSong(deleted)
        onRenameHalfWay = { error("The process was killed.") }
        assertFailsWith<IllegalStateException> { rename("gig.setlist.json", "gala") }

        assertTrue(restore(song))
        assertEquals(deleted.setlists.single().entries, setlistFiles.getValue("gala.setlist.json").entries)
    }

    private var onRenameHalfWay: () -> Unit = {}

    private suspend fun rename(fileName: String, title: String) = EditSetlistUseCaseImpl(recentlyDeleted, setlistRepository, RecordingSharedLinksRepository())
        .invoke(fileName = fileName, title = title, description = "", date = LocalDate(2026, 12, 24), isCountdownShown = false)

    private var entry: RecentlyDeleted.Song? = null

    private suspend fun restoreDeleted() = restore(entry ?: recentlyDeleted.addSong(deleted).also { entry = it })

    private val setlistRepository = object : SetlistRepositoryStub() {
        override suspend fun loadSetlistDocument(fileName: String): String? = null

        override suspend fun updateSetlist(fileName: String, transform: (Setlist) -> Setlist) = setlistFiles[fileName]?.let(transform)?.also { setlistFiles[fileName] = it }

        override suspend fun importSetlist(setlist: Setlist, shouldReplace: Boolean) =
            setlist.copy(fileName = if (setlist.fileName in setlistFiles) setlist.fileName.replace(".setlist", "_(2).setlist") else setlist.fileName).also { setlistFiles[it.fileName] = it }

        override suspend fun renameSetlist(
            fileName: String,
            title: String,
            description: String,
            date: LocalDate,
            isCountdownShown: Boolean,
            onBeforeDeletion: suspend (newFileName: String) -> Unit,
        ): Setlist {
            val renamed = setlistFiles.getValue(fileName).copy(fileName = "$title.setlist.json", title = title).also { setlistFiles[it.fileName] = it }
            onBeforeDeletion(renamed.fileName)
            onRenameHalfWay()
            setlistFiles -= fileName
            return renamed
        }

        override suspend fun adoptImported(setlists: Collection<Setlist>) = Unit
    }

    private val restoreSetlist = RestoreSetlistUseCaseImpl(recentlyDeleted, setlistRepository)

    private suspend fun restore(song: RecentlyDeleted.Song) = restoreSong(song) {
        assertEquals(1, recentlyDeleted.entries.value?.size, "The deletion was forgotten before what it kept was taken.")
        check(isDraftWritable) { "No room." }
        unsavedTexts += it
    }

    private val restoreSong = RestoreSongUseCaseImpl(
        recentlyDeletedRepository = recentlyDeleted,
        imageRepository = object : ImageRepositoryStub() {
            override suspend fun releaseDeletedFiles() {
                releases++
            }

            override suspend fun holdTakenBackFiles(names: Set<String>) {
                assertEquals(1, recentlyDeleted.entries.value?.size, "The deletion was forgotten before the files its text names were held.")
                heldFiles += names
            }
        },
        songRepository = object : SongRepositoryStub() {
            override suspend fun confirmRestored(fileName: String, text: String) = (files[fileName] == text).also { if (it) confirmed += fileName }

            override suspend fun importSong(fileName: String, text: String, shouldReplace: Boolean, takenNames: Set<String>?): Song {
                check(!isStorageFull) { "No room." }
                val name = if (fileName in files) fileName.replace(".cho", "_(2).cho") else fileName
                files[name] = text
                onSongWritten()
                return testSong(name)
            }

            override suspend fun adoptImported(songs: Collection<Song>) = Unit
        },
        setlistRepository = setlistRepository,
        userPreferencesRepository = object : UserPreferencesRepositoryStub() {
            override suspend fun updateUserPreferences(transform: (UserPreferences) -> UserPreferences) {
                preferences = transform(preferences)
            }
        },
        saveWithDraftImages = object : SaveWithDraftImagesUseCase {
            override suspend fun <T> invoke(text: String, save: suspend (text: String) -> T) = save(text)
        },
        logger = Logger.Standard,
    )

    private companion object {
        const val TYPED = "Typed\n{image: src=0123456789abcdef.png}"
    }
}
