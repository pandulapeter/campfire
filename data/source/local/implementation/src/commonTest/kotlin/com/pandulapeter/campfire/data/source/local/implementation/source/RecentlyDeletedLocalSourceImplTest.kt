/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.source

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.EditorDraft
import com.pandulapeter.campfire.data.source.local.implementation.InMemoryFileStorage
import com.pandulapeter.campfire.data.source.local.implementation.storage.file.StorageDirectory
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class RecentlyDeletedLocalSourceImplTest {

    private val storage = InMemoryFileStorage()
    private val localSource = RecentlyDeletedLocalSourceImpl(storage, Logger.Standard)

    @Test
    fun `a deleted song is read back whole with its place in every setlist and all its settings`() = runTest {
        val song = DeletedSong(
            fileName = "катюша.cho",
            text = "{title: Катюша}\n{artist: Блантер}\n[Am]100% \"груши\"\r\n\n",
            setlists = listOf(
                DeletedSong.Place(
                    setlistFileName = "gig.setlist.json",
                    entries = listOf(
                        Setlist.Entry("a.cho", transposition = -2, tempo = 90, capo = 0, unknownFields = """{"solo":["Eva",2]}"""),
                        Setlist.Entry("катюша.cho"),
                    ),
                ),
                DeletedSong.Place(setlistFileName = "gig.setlist.json", entries = listOf(Setlist.Entry("катюша.cho", capo = 1)), since = 9),
            ),
            overrides = SongOverrides(
                transposition = 3,
                tempo = 120,
                capo = 0,
                autoScrollSpeed = 4,
                beatLevels = mapOf("4/4" to listOf("ACCENT", "NORMAL")),
                foldedSections = setOf("chorus#1"),
                midiNumbers = mapOf("synth" to listOf(17, null, 3)),
            ),
            unsavedTexts = listOf(EditorDraft(fileName = "катюша.cho", text = "{title: Катюша}\n[Am]Typed", startingTextHash = "1")),
        )

        val saved = localSource.saveSong(id = "1", deletedAt = 5, song = song)

        assertEquals(song, saved.song)
        assertEquals("Катюша", saved.title)
        assertEquals("Блантер", saved.artist)
        assertEquals(listOf(saved), localSource.loadRecords().readable)
        assertEquals(storage.list(StorageDirectory.DELETED).single().size, saved.size)
    }

    @Test
    fun `a record naming no setlist that moved is read`() = runTest {
        storage.writeText(StorageDirectory.DELETED, "1.json", """{"deletedAt":5,"song":{"fileName":"a.cho","text":"","setlists":{"gig.setlist.json":"{\"songs\":[{\"file\":\"a.cho\"}]}"}}}""")

        val song = localSource.loadRecords().readable.filterIsInstance<RecentlyDeleted.Song>().single().song
        assertEquals(listOf(DeletedSong.Place("gig.setlist.json", listOf(Setlist.Entry("a.cho")))), song.setlists)
    }

    @Test
    fun `a deleted song says which pictures and attachments it names`() = runTest {
        val song = SONG.copy(text = "{image: src=0123456789abcdef.png}\n{meta: attachment fedcba9876543210.m4a Take.m4a}", unsavedTexts = listOf(EditorDraft(fileName = "some_song.cho", text = "{image: src=00000000000000aa.png}")))

        assertEquals(setOf("0123456789abcdef.png", "fedcba9876543210.m4a", "00000000000000aa.png"), localSource.saveSong(id = "1", deletedAt = 5, song = song).libraryFileNames)
        assertEquals(localSource.loadRecords().readable, listOf(localSource.saveSong(id = "1", deletedAt = 5, song = song)))
    }

    @Test
    fun `a song naming no title is called after its file`() = runTest {
        assertEquals("some_song", localSource.saveSong(id = "1", deletedAt = 5, song = SONG).title)
    }

    @Test
    fun `a deleted setlist is read back whole with the fields a later version added`() = runTest {
        val setlist = Setlist(
            fileName = "gig.setlist.json",
            title = "Gig",
            description = "By the fire",
            date = LocalDate(2026, 12, 24),
            isCountdownShown = true,
            isArchived = true,
            entries = listOf(Setlist.Entry("a.cho", capo = 2, unknownFields = """{"key":"value"}""")),
            size = 0,
            unknownFields = """{"venue":{"name":"Barn"}}""",
        )

        val saved = localSource.saveSetlist(id = "2", deletedAt = 7, setlist = setlist)

        assertEquals(setlist, saved.setlist)
        assertEquals(listOf(saved), localSource.loadRecords().readable)
    }

    @Test
    fun `a record that is damaged or empty or from a later version is told apart from the ones that read`() = runTest {
        val saved = localSource.saveSong(id = "1", deletedAt = 5, song = SONG)
        storage.writeText(StorageDirectory.DELETED, "damaged.json", "{?}\n")
        storage.writeText(StorageDirectory.DELETED, "empty.json", """{"deletedAt":5}""" + "\n")
        storage.writeText(StorageDirectory.DELETED, "later.json", """{"version":2,"deletedAt":5,"song":{"fileName":"a.cho","text":""}}""" + "\n")

        val records = localSource.loadRecords()

        assertEquals(listOf(saved), records.readable)
        assertEquals(setOf("damaged", "empty", "later"), records.unreadable.keys)
        localSource.deleteRecord("damaged")
        assertEquals(setOf("empty", "later"), localSource.loadRecords().unreadable.keys)
    }

    @Test
    fun `a record whose write was cut off is deleted and is not taken for one that may name any file`() = runTest {
        localSource.saveSong(id = "1", deletedAt = 5, song = SONG.copy(text = "{title: x}\nWords"))
        val whole = storage.readText(StorageDirectory.DELETED, "1.json").orEmpty()
        listOf("", "\u0000\u0000", whole.take(whole.length / 2), whole.substringBefore("}") + "}").forEachIndexed { index, text -> storage.writeText(StorageDirectory.DELETED, "cut$index.json", text) }

        val records = localSource.loadRecords()

        assertEquals(listOf("1"), records.readable.map { it.id })
        assertEquals(emptySet(), records.unreadable.keys)
        assertEquals(listOf("1.json"), storage.list(StorageDirectory.DELETED).map { it.name })
    }

    private companion object {
        val SONG = DeletedSong(fileName = "some_song.cho", text = "Words", setlists = emptyList(), overrides = SongOverrides())
    }
}
