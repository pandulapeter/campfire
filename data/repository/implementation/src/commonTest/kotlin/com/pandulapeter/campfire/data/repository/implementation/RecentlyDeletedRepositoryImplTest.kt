/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.deletion.DeletedSong
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.data.model.preferences.SongOverrides
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.repository.implementation.base.TEST_NOW
import com.pandulapeter.campfire.data.repository.implementation.base.testEnvironment
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class RecentlyDeletedRepositoryImplTest {

    private val local = FakeRecentlyDeletedLocalSource()
    private val now = TEST_NOW.toEpochMilliseconds()

    @Test
    fun `a deletion is listed first and is there after a restart`() = runTest {
        local.records["old"] = record("old", deletedAt = now - 1)
        val repository = repository()

        val added = repository.addSong(SONG)

        assertEquals(listOf(added.id, "old"), repository.entries.value?.map { it.id })
        assertEquals(now, added.deletedAt)
        assertTrue(added.isKept)
        assertEquals(listOf(added.id, "old"), repository().apply { loadIfNeeded() }.entries.value?.map { it.id })
    }

    @Test
    fun `what is thirty days old goes for good at the launch and what is newer or dated ahead stays`() = runTest {
        local.records["due"] = record("due", deletedAt = now - 30.days.inWholeMilliseconds)
        local.records["fresh"] = record("fresh", deletedAt = now - (30.days - 1.milliseconds).inWholeMilliseconds)
        local.records["ahead"] = record("ahead", deletedAt = now + 400.days.inWholeMilliseconds)

        val repository = repository().apply { loadIfNeeded() }

        assertEquals(listOf("ahead", "fresh"), repository.entries.value?.map { it.id })
        assertEquals(setOf("ahead", "fresh"), local.records.keys)
    }

    @Test
    fun `a record that cannot be read leaves unknown which files are held until its own thirty days are over`() = runTest {
        local.unreadable["damaged"] = now - 1
        local.unreadable["undated"] = 0
        local.unreadable["due"] = now - 30.days.inWholeMilliseconds
        val repository = repository()

        assertNull(repository.heldFileNames())
        assertEquals(0, repository.entries.value?.size)
        assertEquals(setOf("damaged", "undated"), local.unreadable.keys)

        repository.deleteAll()
        assertEquals(emptySet<String>(), repository.heldFileNames())
        assertTrue(local.unreadable.isEmpty())
    }

    @Test
    fun `records that cannot be listed are read again by the next one asking`() = runTest {
        local.records["old"] = record("old", deletedAt = now)
        local.isUnlistable = true
        val repository = repository()
        assertNull(repository.heldFileNames())
        assertNull(repository.entries.value)
        val added = repository.addSong(SONG)

        local.isUnlistable = false
        assertEquals(setOf(PICTURE), repository.heldFileNames())
        assertEquals(setOf("old", added.id), repository.entries.value.orEmpty().map { it.id }.toSet())
    }

    @Test
    fun `a song’s files are held until the last deletion naming them goes`() = runTest {
        val repository = repository()
        val first = repository.addSong(SONG)
        val second = repository.addSong(SONG)

        repository.delete(first.id)
        assertEquals(setOf(PICTURE), repository.heldFileNames())

        repository.delete(second.id)
        assertEquals(emptySet<String>(), repository.heldFileNames())
    }

    @Test
    fun `a deletion a full device kept no record of has one once there is room`() = runTest {
        val repository = repository()
        local.isFull = true
        val song = repository.addSong(SONG)
        val setlist = repository.addSetlist(testSetlist("gig.setlist.json", "a.cho"))
        assertFalse(repository.keepAgain(song).isKept)

        local.isFull = false
        assertTrue(repository.keepAgain(song).isKept)
        assertTrue(repository.keepAgain(setlist).isKept)

        assertEquals(setOf(song.id, setlist.id), repository.entries.value.orEmpty().map { it.id }.toSet())
        assertEquals(setOf(song.id, setlist.id), local.records.keys)
    }

    @Test
    fun `a deletion that failed takes its entry back and one that is gone is not kept again`() = runTest {
        val repository = repository()
        val unkept = repository.apply { local.isFull = true }.addSong(SONG)
        local.isFull = false
        val added = repository.addSong(SONG)

        repository.withdraw(added.id)
        repository.withdraw(unkept.id)
        repository.keepAgain(unkept)

        assertEquals(0, repository.entries.value?.size)
        assertTrue(local.records.isEmpty())
        assertEquals(emptySet<String>(), repository.heldFileNames())
    }

    @Test
    fun `the held files are the ones each deletion says it names with no text read again`() = runTest {
        local.records["old"] = record("old", deletedAt = now).copy(libraryFileNames = setOf(PICTURE))
        assertEquals(setOf(PICTURE), repository().heldFileNames())
    }

    @Test
    fun `a deletion that could not be recorded is not listed and can still be undone`() = runTest {
        local.isFull = true
        val repository = repository()

        val added = repository.addSong(SONG)

        assertFalse(added.isKept)
        assertEquals(0, repository.entries.value?.size)
        assertEquals(setOf(PICTURE), repository.heldFileNames())
        assertEquals("back", repository.restoring(added) { "back" })
        assertEquals(emptySet<String>(), repository.heldFileNames())
    }

    @Test
    fun `two restores of one deletion at once run once`() = runTest {
        val repository = repository()
        val added = repository.addSong(SONG)
        var restores = 0

        val answers = listOf(async { repository.restoring(added) { ++restores } }, async { repository.restoring(added) { ++restores } }).awaitAll()

        assertEquals(1, restores)
        assertEquals(listOf(1, null), answers)
        assertTrue(local.records.isEmpty())
    }

    @Test
    fun `a restore that fails keeps the deletion and one that cannot be deleted stays listed`() = runTest {
        val repository = repository()
        val added = repository.addSong(SONG)

        assertFailsWith<IllegalStateException> { repository.restoring(added) { error("No room.") } }
        assertEquals(1, repository.entries.value?.size)

        local.isUndeletable = true
        assertFailsWith<LibraryStorageException> { repository.delete(added.id) }
        assertFailsWith<LibraryStorageException> { repository.deleteAll() }
        assertEquals(1, repository.entries.value?.size)
        assertEquals(setOf(PICTURE), repository.heldFileNames())
    }

    @Test
    fun `the deletions naming a renamed song name it by its new name after a restart too`() = runTest {
        val repository = repository()
        val gig = repository.addSetlist(testSetlist("gig.setlist.json", "a.cho", "b.cho"))
        val neighbour = repository.addSong(DeletedSong("b.cho", "", setlists = listOf(DeletedSong.Place("other.setlist.json", entries("A.cho", "b.cho"))), overrides = SongOverrides()))

        repository.followRename("a.cho", "c.cho")

        listOf(repository, repository().apply { loadIfNeeded() }).forEach { read ->
            assertEquals(entries("c.cho", "b.cho"), read.setlist(gig.id).entries)
            assertEquals(entries("c.cho", "b.cho"), read.song(neighbour.id).setlists.single().entries)
        }
        // An Undo holds the deletion as it was.
        assertEquals(entries("c.cho", "b.cho"), repository.restoring(gig) { it.setlist.entries })
    }

    @Test
    fun `a song renamed to the name of a deleted one leaves how that one was played to its own deletion alone`() = runTest {
        val repository = repository()
        val played = Setlist.Entry("b.cho", transposition = 3)
        val deletedPlayed = Setlist.Entry("a.cho", transposition = 2, tempo = 140)
        val places = listOf(DeletedSong.Place("gig.setlist.json", listOf(played, deletedPlayed) + entries("c.cho")))
        val gig = repository.addSetlist(testSetlist("other.setlist.json").copy(entries = listOf(played, deletedPlayed)))
        val beside = repository.addSong(DeletedSong("c.cho", "", setlists = places, overrides = SongOverrides()))
        val deleted = repository.addSong(DeletedSong("a.cho", "", setlists = places, overrides = SongOverrides()))

        repository.followRename("b.cho", "A.cho")

        listOf(repository, repository().apply { loadIfNeeded() }).forEach { read ->
            assertEquals(listOf(deletedPlayed) + entries("c.cho"), read.song(deleted.id).setlists.single().entries)
            assertEquals(listOf(played.copy(songFileName = "A.cho")) + entries("c.cho"), read.song(beside.id).setlists.single().entries)
            assertEquals(listOf(played.copy(songFileName = "A.cho")), read.setlist(gig.id).entries)
        }
    }

    @Test
    fun `a record that cannot be written again fails no rename and is right until the process ends`() = runTest {
        val repository = repository()
        val gig = repository.addSetlist(testSetlist("gig.setlist.json", "a.cho"))
        local.isFull = true
        val unkept = repository.addSetlist(testSetlist("other.setlist.json", "a.cho"))

        repository.followRename("a.cho", "c.cho")

        assertEquals(entries("c.cho"), repository.setlist(gig.id).entries)
        assertEquals(entries("c.cho"), repository.restoring(unkept) { it.setlist.entries })
    }

    @Test
    fun `of the songs that had a name one after the other only the setlists of the one that moved follow it`() = runTest {
        local.records["before"] = RecentlyDeleted.Setlist(id = "before", deletedAt = now - 3, size = 1, setlist = testSetlist("before.setlist.json", "a.cho"))
        local.records["song"] = RecentlyDeleted.Song(id = "song", deletedAt = now - 2, title = "", artist = "", size = 1, song = SONG.copy(setlists = listOf(DeletedSong.Place("x", entries("a.cho")))), libraryFileNames = emptySet())
        local.records["after"] = RecentlyDeleted.Setlist(id = "after", deletedAt = now - 1, size = 1, setlist = testSetlist("after.setlist.json", "a.cho"))
        val repository = repository()

        repository.followRename("a.cho", "library.cho")
        repository.followRename("a.cho", "restored.cho", restoredId = "song")

        assertEquals(entries("restored.cho"), repository.setlist("before").entries)
        assertEquals(entries("library.cho"), repository.setlist("after").entries)
        // Restored again after a restore cut short, it is found under the name that one gave it.
        listOf(repository, repository().apply { loadIfNeeded() }).forEach {
            assertEquals("restored.cho", it.song("song").fileName)
            assertEquals(entries("restored.cho"), it.song("song").setlists.single().entries)
        }
    }

    @Test
    fun `a deleted setlist that is changed is so after a restart and without room until the process ends`() = runTest {
        val repository = repository()
        val gig = repository.addSetlist(testSetlist("gig.setlist.json", "b.cho"))

        assertNotNull(repository.updateSetlist("Gig.setlist.json", deletedSince = now) { it.copy(entries = entries("a.cho", "b.cho")) })
        assertEquals(entries("a.cho", "b.cho"), repository().apply { loadIfNeeded() }.setlist(gig.id).entries)

        local.isFull = true
        val unkept = repository.addSetlist(testSetlist("other.setlist.json", "b.cho"))
        listOf("gig.setlist.json", "other.setlist.json").forEach { name ->
            assertNotNull(repository.updateSetlist(name, deletedSince = now) { it.copy(entries = entries("c.cho")) })
        }
        assertEquals(entries("c.cho"), repository.setlist(gig.id).entries)
        assertEquals(entries("c.cho"), repository.restoring(unkept) { it.setlist.entries })
    }

    @Test
    fun `a change of how a song is played reaches the deleted setlists naming it as the library has it and back by their ids`() = runTest {
        fun setlist(id: String, age: Int, transposition: Int) =
            RecentlyDeleted.Setlist(id = id, deletedAt = now - age, size = 1, setlist = testSetlist("$id.setlist.json", "b.cho").let { it.copy(entries = it.entries + Setlist.Entry("A.cho", transposition = transposition)) })
        local.records["another’s"] = setlist("another’s", age = 3, transposition = 2)
        local.records["song"] = RecentlyDeleted.Song(id = "song", deletedAt = now - 2, title = "", artist = "", size = 1, song = SONG, libraryFileNames = emptySet())
        local.records["moved"] = setlist("moved", age = 1, transposition = 2)
        local.records["still"] = setlist("still", age = 1, transposition = 0)
        val repository = repository()
        fun RecentlyDeletedRepositoryImpl.transpositions() = listOf("another’s", "moved", "still").map { id -> setlist(id).entries.map { it.transposition } }

        val changed = repository.updateEntries("a.cho", ids = null) { if (it.transposition == 0) it else it.copy(transposition = it.transposition - 2) }

        assertEquals(listOf(repository.setlist("moved")), changed.map { it.setlist })
        listOf(repository, repository().apply { loadIfNeeded() }).forEach { assertEquals(listOf(listOf(0, 2), listOf(0, 0), listOf(0, 0)), it.transpositions()) }

        repository.updateEntries("a.cho", ids = setOf("moved")) { it.copy(transposition = it.transposition + 2) }
        listOf(repository, repository().apply { loadIfNeeded() }).forEach { assertEquals(listOf(listOf(0, 2), listOf(0, 2), listOf(0, 0)), it.transpositions()) }
    }

    @Test
    fun `of the setlists deleted under a name the first one since that the change is for is changed`() = runTest {
        listOf("before" to 4, "unrelated" to 2, "first" to 1, "second" to 0).forEach { (id, age) ->
            local.records[id] = RecentlyDeleted.Setlist(id = id, deletedAt = now - age, size = 1, setlist = testSetlist("gig.setlist.json", id))
        }
        val repository = repository()

        assertNotNull(repository.updateSetlist("gig.setlist.json", deletedSince = now - 3) { gig -> gig.copy(entries = entries("a.cho")).takeIf { gig.entries != entries("unrelated") } })
        assertNull(repository.updateSetlist("other.setlist.json", deletedSince = now - 3) { it.copy(entries = emptyList()) })
        assertNull(repository.updateSetlist("gig.setlist.json", deletedSince = now + 1) { it.copy(entries = emptyList()) })

        assertEquals(listOf("before", "unrelated", "a.cho", "second"), listOf("before", "unrelated", "first", "second").map { repository.setlist(it).entries.single().songFileName })
    }

    @Test
    fun `the places of deleted songs follow a setlist renamed twice and back after a restart too`() = runTest {
        val repository = repository()
        val song = repository.addSong(SONG.copy(setlists = listOf(DeletedSong.Place("gig.setlist.json", entries("a.cho")), DeletedSong.Place("other.setlist.json", entries("a.cho")))))

        listOf("Gig" to "gala", "gala" to "ball", "ball" to "gig").forEach { (from, to) ->
            repository.followSetlist("$from.setlist.json", "$to.setlist.json")

            listOf(repository, repository().apply { loadIfNeeded() }).forEach { assertEquals(listOf("$to.setlist.json", "other.setlist.json"), it.placesOf(song.id)) }
        }
    }

    @Test
    fun `of the setlists that had a name one after the other only the places in the one that moved follow it`() = runTest {
        local.records["song"] = songIn("song", age = 4, DeletedSong.Place("gig.setlist.json", entries("a.cho")))
        local.records["gig"] = RecentlyDeleted.Setlist(id = "gig", deletedAt = now - 3, size = 1, setlist = testSetlist("gig.setlist.json", "b.cho"))
        local.records["later song"] = songIn("later song", age = 2, DeletedSong.Place("gig.setlist.json", entries("c.cho")))
        val repository = repository()

        repository.followSetlist("gig.setlist.json", "library.setlist.json")
        repository.followSetlist("gig.setlist.json", "gig_(2).setlist.json", restoredId = "gig")

        assertEquals(listOf("gig_(2).setlist.json"), repository.placesOf("song"))
        assertEquals(listOf("library.setlist.json"), repository.placesOf("later song"))
    }

    @Test
    fun `a setlist that took the name of one deleted since is told apart from it`() = runTest {
        val places = arrayOf(DeletedSong.Place("gig.setlist.json", entries("a.cho")), DeletedSong.Place("gala.setlist.json", entries("a.cho", "b.cho")))
        local.records["song"] = songIn("song", age = 4, *places)
        local.records["gala"] = RecentlyDeleted.Setlist(id = "gala", deletedAt = now - 3, size = 1, setlist = testSetlist("gala.setlist.json", "b.cho"))
        val repository = repository()

        repository.followSetlist("gig.setlist.json", "gala.setlist.json")
        assertEquals(listOf("gala.setlist.json", "gala.setlist.json"), repository.placesOf("song"))
        repository.followSetlist("gala.setlist.json", "ball.setlist.json")

        assertEquals(listOf("ball.setlist.json", "gala.setlist.json"), repository.placesOf("song"))
        assertNull(repository.updateSetlist("ball.setlist.json", deletedSince = now) { it })
    }

    @Test
    fun `a setlist renamed to a name that a sync run freed takes no song that another one had`() = runTest {
        local.records["song"] = songIn("song", age = 4, DeletedSong.Place("gig.setlist.json", entries("a.cho")), DeletedSong.Place("gala.setlist.json", entries("a.cho")))
        val repository = repository()

        repository.followSetlist("ball.setlist.json", "gala.setlist.json")
        assertEquals(listOf("gig.setlist.json"), repository.placesOf("song"))
        repository.followSetlist("gig.setlist.json", "GIG.setlist.json")

        assertEquals(listOf("GIG.setlist.json"), repository.placesOf("song"))
    }

    @Test
    fun `a setlist restored under its own name is told apart from one deleted under it since`() = runTest {
        local.records["song"] = songIn("song", age = 4, DeletedSong.Place("gig.setlist.json", entries("a.cho")))
        local.records["first"] = RecentlyDeleted.Setlist(id = "first", deletedAt = now - 3, size = 1, setlist = testSetlist("gig.setlist.json"))
        local.records["second"] = RecentlyDeleted.Setlist(id = "second", deletedAt = now - 2, size = 1, setlist = testSetlist("gig.setlist.json"))
        val repository = repository()

        repository.restoring(local.records.getValue("first")) {
            repository.followSetlist("gig.setlist.json", "gig.setlist.json", restoredId = "first")
        }
        repository.followSetlist("gig.setlist.json", "gala.setlist.json")

        assertEquals(listOf("gala.setlist.json"), repository.placesOf("song"))
    }

    @Test
    fun `a setlist deleted for good takes the places songs deleted before it had in it and no others`() = runTest {
        val inGig = DeletedSong.Place("gig.setlist.json", entries("a.cho"))
        val inOther = DeletedSong.Place("other.setlist.json", entries("a.cho"))
        local.records["song"] = songIn("song", age = 4, inGig, inOther)
        local.records["gig"] = RecentlyDeleted.Setlist(id = "gig", deletedAt = now - 3, size = 1, setlist = testSetlist("gig.setlist.json"))
        local.records["later song"] = songIn("later song", age = 2, inGig)
        val repository = repository()

        repository.delete("gig")

        listOf(repository, repository().apply { loadIfNeeded() }).forEach {
            assertEquals(listOf("other.setlist.json"), it.placesOf("song"))
            assertEquals(listOf("gig.setlist.json"), it.placesOf("later song"))
        }
    }

    @Test
    fun `a setlist that cannot be deleted for good keeps the places songs had in it`() = runTest {
        local.records["song"] = songIn("song", age = 4, DeletedSong.Place("gig.setlist.json", entries("a.cho")))
        local.records["gig"] = RecentlyDeleted.Setlist(id = "gig", deletedAt = now - 3, size = 1, setlist = testSetlist("gig.setlist.json"))
        local.isUndeletable = true
        val repository = repository()

        assertFailsWith<LibraryStorageException> { repository.delete("gig") }

        assertEquals(listOf("gig.setlist.json"), repository.placesOf("song"))
    }

    @Test
    fun `what the deleted songs beside a restored one keep of its setlist takes it and nothing else does`() = runTest {
        val inGig = DeletedSong.Place("gig.setlist.json", entries("b.cho"))
        val place = inGig.copy(entries = entries("beside.cho", "in a namesake.cho", "b.cho"))
        local.records["restored"] = songIn("restored", age = 5, place)
        local.records["beside"] = songIn("beside", age = 4, inGig, DeletedSong.Place("other.setlist.json", entries("b.cho")))
        local.records["added later"] = songIn("added later", age = 4, inGig)
        local.records["gig"] = RecentlyDeleted.Setlist(id = "gig", deletedAt = now - 3, size = 1, setlist = testSetlist("gig.setlist.json"))
        local.records["in a namesake"] = songIn("in a namesake", age = 2, inGig)
        val repository = repository()

        repository.updatePlaces(place, restoredId = "restored") { entries("a.cho") + it }

        listOf(repository, repository().apply { loadIfNeeded() }).forEach {
            assertEquals(listOf(entries("a.cho", "b.cho"), entries("b.cho")), it.song("beside").setlists.map { place -> place.entries })
            assertEquals(entries("b.cho"), it.song("added later").setlists.single().entries)
            assertEquals(entries("b.cho"), it.song("in a namesake").setlists.single().entries)
            assertEquals(place.entries, it.song("restored").setlists.single().entries)
        }
    }

    private fun songIn(id: String, age: Int, vararg places: DeletedSong.Place) =
        RecentlyDeleted.Song(id = id, deletedAt = now - age, title = "", artist = "", size = 1, song = SONG.copy(fileName = "$id.cho", setlists = places.toList()), libraryFileNames = emptySet())

    private fun RecentlyDeletedRepositoryImpl.placesOf(id: String) = song(id).setlists.map { it.setlistFileName }

    private fun RecentlyDeletedRepositoryImpl.setlist(id: String) = entries.value.orEmpty().filterIsInstance<RecentlyDeleted.Setlist>().first { it.id == id }.setlist

    private fun RecentlyDeletedRepositoryImpl.song(id: String) = entries.value.orEmpty().filterIsInstance<RecentlyDeleted.Song>().first { it.id == id }.song

    private fun entries(vararg names: String) = names.map { Setlist.Entry(it) }

    private fun testSetlist(fileName: String, vararg songs: String) = Setlist(
        fileName = fileName,
        title = fileName,
        description = "",
        date = LocalDate(2026, 12, 24),
        isCountdownShown = false,
        isArchived = false,
        entries = entries(*songs),
        size = 0,
    )

    private fun TestScope.repository() = RecentlyDeletedRepositoryImpl(localSource = local, environment = testEnvironment())

    private fun record(id: String, deletedAt: Long) =
        RecentlyDeleted.Song(id = id, deletedAt = deletedAt, title = id, artist = "", size = 1, song = SONG.copy(text = "Words"), libraryFileNames = emptySet())

    private companion object {
        const val PICTURE = "0123456789abcdef.png"
        val SONG = DeletedSong(fileName = "a.cho", text = "{image: src=$PICTURE}", setlists = emptyList(), overrides = SongOverrides())
    }
}
