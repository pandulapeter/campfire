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

import com.pandulapeter.campfire.data.repository.api.SongRepository
import com.pandulapeter.campfire.domain.implementation.FakeRecentlyDeletedRepository
import com.pandulapeter.campfire.domain.implementation.RecordingSharedLinksRepository
import com.pandulapeter.campfire.domain.implementation.SetlistRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import com.pandulapeter.campfire.domain.implementation.TEST_PREFERENCES
import com.pandulapeter.campfire.domain.implementation.UserPreferencesRepositoryStub
import com.pandulapeter.campfire.domain.implementation.testSetlist
import com.pandulapeter.campfire.domain.implementation.testSong
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.song.SongCopy
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.domain.api.songs.SongFileRename
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The walk a rename and a deletion make once the song's new file is written or its file is gone: every reference is
 * attempted whatever fails, and the answer is whether all of them followed.
 */
class SongReferencesTest {

    private val setlists = FakeSetlistRepository(
        listOf(
            testSetlist("first.setlist.json", entries = listOf("a.cho", "b.cho")),
            testSetlist("second.setlist.json", entries = listOf("b.cho", "a.cho")),
            testSetlist("other.setlist.json", entries = listOf("b.cho")),
        ),
    )
    private val preferences = FakeUserPreferencesRepository(mapOf("a.cho" to 2, "b.cho" to 1))
    private val sharedLinks = RecordingSharedLinksRepository()
    private val recentlyDeleted = FakeRecentlyDeletedRepository()

    @Test
    fun `a rename moves every entry and the transposition`() = runTest {
        assertTrue(follow(newFileName = "c.cho"))

        assertEquals(listOf("c.cho", "b.cho"), setlists.entriesOf("first.setlist.json"))
        assertEquals(listOf("b.cho", "c.cho"), setlists.entriesOf("second.setlist.json"))
        assertEquals(listOf("b.cho"), setlists.entriesOf("other.setlist.json"))
        assertEquals(mapOf("b.cho" to 1, "c.cho" to 2), preferences.transpositions)
    }

    @Test
    fun `a deletion drops every entry and the transposition`() = runTest {
        assertTrue(follow(newFileName = null))

        assertEquals(listOf("b.cho"), setlists.entriesOf("first.setlist.json"))
        assertEquals(listOf("b.cho"), setlists.entriesOf("second.setlist.json"))
        assertEquals(mapOf("b.cho" to 1), preferences.transpositions)
    }

    @Test
    fun `an entry spelling the song in another case follows a rename and goes with a deletion`() = runTest {
        setlists.add(testSetlist("spelt.setlist.json", entries = listOf("A.cho", "b.cho")))

        assertTrue(follow(newFileName = "c.cho"))
        assertEquals(listOf("c.cho", "b.cho"), setlists.entriesOf("spelt.setlist.json"))

        setlists.add(testSetlist("spelt.setlist.json", entries = listOf("C.cho", "b.cho")))
        assertTrue(follow(newFileName = null, fileName = "c.cho"))
        assertEquals(listOf("b.cho"), setlists.entriesOf("spelt.setlist.json"))
    }

    @Test
    fun `setlists that cannot be listed are a failure and the transposition still follows`() = runTest {
        setlists.isListingBroken = true

        assertFalse(follow(newFileName = "c.cho"))
        assertEquals(mapOf("b.cho" to 1, "c.cho" to 2), preferences.transpositions)

        assertFalse(follow(newFileName = null, fileName = "c.cho"))
        assertEquals(mapOf("b.cho" to 1), preferences.transpositions)
    }

    @Test
    fun `a setlist that cannot be written does not stop the rest`() = runTest {
        setlists.unwritable = setOf("first.setlist.json")

        assertFalse(follow(newFileName = null))

        assertEquals(listOf("a.cho", "b.cho"), setlists.entriesOf("first.setlist.json"))
        assertEquals(listOf("b.cho"), setlists.entriesOf("second.setlist.json"))
        assertEquals(mapOf("b.cho" to 1), preferences.transpositions)
    }

    @Test
    fun `the folded sections follow a rename and go with a deletion`() = runTest {
        val folded = FakeUserPreferencesRepository(transpositions = emptyMap(), foldedSections = mapOf("a.cho" to setOf("chorus#1"), "b.cho" to setOf("verse#2")))

        assertTrue(followSongReferences(setlistRepository = setlists, userPreferencesRepository = folded, logger = Logger.Standard, fileName = "a.cho", newFileName = "c.cho"))
        assertEquals(mapOf("b.cho" to setOf("verse#2"), "c.cho" to setOf("chorus#1")), folded.foldedSections)

        assertTrue(followSongReferences(setlistRepository = setlists, userPreferencesRepository = folded, logger = Logger.Standard, fileName = "c.cho", newFileName = null))
        assertEquals(mapOf("b.cho" to setOf("verse#2")), folded.foldedSections)
    }

    @Test
    fun `a setlist that went away is nothing left to follow`() = runTest {
        setlists.gone = setOf("first.setlist.json")

        assertTrue(follow(newFileName = null))
        assertEquals(listOf("b.cho"), setlists.entriesOf("second.setlist.json"))
    }

    @Test
    fun `a deletion answers what the walk answered`() = runTest {
        setlists.unwritable = setOf("first.setlist.json")
        val songs = FakeSongRepository()

        val deletion = deleteSong(songs).invoke("a.cho")
        assertFalse(deletion.haveReferencesBeenRemoved)
        assertEquals(listOf("a.cho"), songs.deleted)
        assertEquals(listOf("stopSharingDeleted(song, a.cho)"), sharedLinks.noted)
    }

    @Test
    fun `a song whose file cannot be read is deleted with nothing to bring back`() = runTest {
        assertNull(deleteSong(FakeSongRepository()).invoke("a.cho").deleted)
        assertEquals(0, recentlyDeleted.entries.value?.size)
    }

    @Test
    fun `a deletion brings back the text the file was deleted with and holds what that text names`() = runTest {
        val text = "{title: A}\n{image: src=0123456789abcdef.png}"

        val deleted = deleteSong(FakeSongRepository(text = text)).invoke("a.cho").deleted

        assertEquals(text, deleted?.song?.text)
        assertEquals(setOf("0123456789abcdef.png"), recentlyDeleted.heldFileNames())
        assertEquals(listOf<RecentlyDeleted?>(deleted), recentlyDeleted.entries.value.orEmpty())
    }

    @Test
    fun `what is kept of a deleted song says where it stood and what the preferences held for it`() = runTest {
        val song = deleteSong(FakeSongRepository(text = "Words")).invoke("a.cho").deleted?.song

        assertEquals(
            mapOf("first.setlist.json" to listOf("a.cho", "b.cho"), "second.setlist.json" to listOf("b.cho", "a.cho")),
            song?.setlists?.associate { place -> place.setlistFileName to place.entries.map { it.songFileName } },
        )
        assertEquals(SongOverrides(transposition = 2), song?.overrides)
    }

    @Test
    fun `a song that could not be deleted is not walked and is not listed as deleted`() = runTest {
        val songs = FakeSongRepository(isBroken = true, text = "Words")

        assertFailsWith<IllegalStateException> { deleteSong(songs).invoke("a.cho") }
        assertEquals(0, recentlyDeleted.entries.value?.size)
        assertEquals(listOf("a.cho", "b.cho"), setlists.entriesOf("first.setlist.json"))
        assertEquals(mapOf("a.cho" to 2, "b.cho" to 1), preferences.transpositions)
        assertEquals(emptyList(), sharedLinks.noted)
    }

    @Test
    fun `a rename answers the name the file moved to and whether the references followed it`() = runTest {
        val songs = FakeSongRepository(renamedTo = "c.cho")
        val rename = RenameSongFileUseCaseImpl(songs, recentlyDeleted, setlists, preferences, sharedLinks, Logger.Standard).invoke(testSong("a.cho"))

        assertEquals(SongFileRename(fileName = "c.cho", haveReferencesFollowed = true), rename)
        assertEquals(listOf("c.cho", "b.cho"), setlists.entriesOf("first.setlist.json"))
        assertEquals(listOf("followRename(song, a.cho, c.cho)"), sharedLinks.noted)
        assertEquals(listOf("a.cho" to false), songs.finished)
    }

    @Test
    fun `a deleted setlist follows a rename so that a restore brings it back with the song`() = runTest {
        recentlyDeleted.addSetlist(testSetlist("gone.setlist.json", entries = listOf("a.cho", "b.cho")))

        RenameSongFileUseCaseImpl(FakeSongRepository(renamedTo = "c.cho"), recentlyDeleted, setlists, preferences, sharedLinks, Logger.Standard).invoke(testSong("a.cho"))

        val setlist = recentlyDeleted.entries.value.orEmpty().filterIsInstance<RecentlyDeleted.Setlist>().single().setlist
        assertEquals(listOf("c.cho", "b.cho"), setlist.entries.map { it.songFileName })
    }

    @Test
    fun `a rename whose references did not all follow keeps the old file`() = runTest {
        setlists.unwritable = setOf("first.setlist.json")
        val songs = FakeSongRepository(renamedTo = "c.cho")

        val rename = RenameSongFileUseCaseImpl(songs, recentlyDeleted, setlists, preferences, sharedLinks, Logger.Standard).invoke(testSong("a.cho"))

        assertEquals(SongFileRename(fileName = "c.cho", haveReferencesFollowed = false), rename)
        assertEquals(listOf("a.cho" to true), songs.finished)
    }

    @Test
    fun `a file that did not move leaves every reference where it was`() = runTest {
        val rename = RenameSongFileUseCaseImpl(FakeSongRepository(renamedTo = null), recentlyDeleted, setlists, preferences, sharedLinks, Logger.Standard).invoke(testSong("a.cho"))

        assertNull(rename)
        assertEquals(listOf("a.cho", "b.cho"), setlists.entriesOf("first.setlist.json"))
        assertEquals(mapOf("a.cho" to 2, "b.cho" to 1), preferences.transpositions)
        assertEquals(emptyList(), sharedLinks.noted)
    }

    private fun deleteSong(songs: SongRepository) =
        DeleteSongUseCaseImpl(songs, recentlyDeleted, setlists, preferences, sharedLinks, Logger.Standard)

    private suspend fun follow(newFileName: String?, fileName: String = "a.cho") = followSongReferences(
        setlistRepository = setlists,
        logger = Logger.Standard,
        userPreferencesRepository = preferences,
        fileName = fileName,
        newFileName = newFileName,
    )

    private class FakeSetlistRepository(setlists: List<Setlist>) : SetlistRepositoryStub() {
        private val files = setlists.associateByTo(mutableMapOf()) { it.fileName }
        var isListingBroken = false
        var unwritable = emptySet<String>()

        /** Listed, but deleted by the time the walk asks to change them. */
        var gone = emptySet<String>()

        fun entriesOf(fileName: String) = files.getValue(fileName).entries.map { it.songFileName }

        fun add(setlist: Setlist) {
            files[setlist.fileName] = setlist
        }

        override suspend fun loadSetlistsNaming(songFileName: String): List<Setlist> {
            if (isListingBroken) throw IllegalStateException("The setlists could not be listed.")
            return files.values.filter { setlist -> setlist.entries.any { LibraryFiles.isSameLibraryName(it.songFileName, songFileName) } }
        }

        override suspend fun updateSetlist(fileName: String, transform: (Setlist) -> Setlist): Setlist? {
            if (fileName in unwritable) throw IllegalStateException("The setlist could not be written.")
            if (fileName in gone) return null
            return files[fileName]?.let(transform)?.also { files[fileName] = it }
        }
    }

    private class FakeUserPreferencesRepository(
        var transpositions: Map<String, Int>,
        var foldedSections: Map<String, Set<String>> = emptyMap(),
    ) : UserPreferencesRepositoryStub() {
        override suspend fun loadUserPreferencesIfNeeded() = TEST_PREFERENCES.copy(transpositions = transpositions, foldedSections = foldedSections)

        override suspend fun updateUserPreferences(transform: (UserPreferences) -> UserPreferences) {
            transform(loadUserPreferencesIfNeeded()).let { updated ->
                transpositions = updated.transpositions
                foldedSections = updated.foldedSections
            }
        }
    }

    /**
     * @param renamedTo Where a rename moves a song, null for a file that could not be moved.
     * @param text What a deleted file held, null for one that could not be read.
     */
    private class FakeSongRepository(
        private val isBroken: Boolean = false,
        private val renamedTo: String? = null,
        private val text: String? = null,
    ) : SongRepositoryStub() {
        val deleted = mutableListOf<String>()

        override suspend fun deleteSong(fileName: String, onBeforeDeletion: suspend (text: String) -> Unit) {
            text?.let { onBeforeDeletion(it) }
            if (isBroken) throw IllegalStateException("The file could not be deleted.")
            deleted += fileName
        }

        override suspend fun loadSongFileSizes() = mapOf("a.cho" to 1L) - deleted.toSet()

        /** Every [finishSongRename], as the old name and whether its file was kept. */
        val finished = mutableListOf<Pair<String, Boolean>>()

        override suspend fun copySongToItsName(song: Song) = renamedTo?.let { SongCopy(testSong(it), text = "") }

        override suspend fun finishSongRename(fileName: String, copy: SongCopy, shouldKeepOldFile: Boolean) {
            finished += fileName to shouldKeepOldFile
        }
    }
}
