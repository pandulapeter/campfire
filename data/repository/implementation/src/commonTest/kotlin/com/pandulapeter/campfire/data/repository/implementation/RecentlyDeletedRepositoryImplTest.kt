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
import com.pandulapeter.campfire.data.repository.implementation.base.TEST_NOW
import com.pandulapeter.campfire.data.repository.implementation.base.testEnvironment
import com.pandulapeter.campfire.data.source.local.api.LibraryStorageException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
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
    fun `a song’s files are held from before it goes until its deletion does`() = runTest {
        val repository = repository()
        repository.holdFiles(setOf(PICTURE))
        repository.holdFiles(setOf(PICTURE))
        assertEquals(setOf(PICTURE), repository.heldFileNames())

        // Another deletion holding the same file is still under way.
        repository.delete(repository.addSong(SONG).id)
        assertEquals(setOf(PICTURE), repository.heldFileNames())

        repository.delete(repository.addSong(SONG).id)
        assertEquals(emptySet<String>(), repository.heldFileNames())
    }

    @Test
    fun `a deletion that could not be recorded is not listed and can still be undone`() = runTest {
        local.isFull = true
        val repository = repository()

        val added = repository.addSong(SONG)

        assertFalse(added.isKept)
        assertEquals(0, repository.entries.value?.size)
        assertEquals(setOf(PICTURE), repository.heldFileNames())
        assertEquals("back", repository.restoring(added.id) { "back" })
        assertEquals(emptySet<String>(), repository.heldFileNames())
    }

    @Test
    fun `two restores of one deletion at once run once`() = runTest {
        val repository = repository()
        val id = repository.addSong(SONG).id
        var restores = 0

        val answers = listOf(async { repository.restoring(id) { ++restores } }, async { repository.restoring(id) { ++restores } }).awaitAll()

        assertEquals(1, restores)
        assertEquals(listOf(1, null), answers)
        assertTrue(local.records.isEmpty())
    }

    @Test
    fun `a restore that fails keeps the deletion and one that cannot be deleted stays listed`() = runTest {
        val repository = repository()
        val id = repository.addSong(SONG).id

        assertFailsWith<IllegalStateException> { repository.restoring<Unit>(id) { error("No room.") } }
        assertEquals(1, repository.entries.value?.size)

        local.isUndeletable = true
        assertFailsWith<LibraryStorageException> { repository.delete(id) }
        assertFailsWith<LibraryStorageException> { repository.deleteAll() }
        assertEquals(1, repository.entries.value?.size)
        assertEquals(setOf(PICTURE), repository.heldFileNames())
    }

    private fun TestScope.repository() = RecentlyDeletedRepositoryImpl(localSource = local, environment = testEnvironment())

    private fun record(id: String, deletedAt: Long) =
        RecentlyDeleted.Song(id = id, deletedAt = deletedAt, title = id, artist = "", size = 1, song = SONG.copy(text = "Words"))

    private companion object {
        const val PICTURE = "0123456789abcdef.png"
        val SONG = DeletedSong(fileName = "a.cho", text = "{image: src=$PICTURE}", setlists = emptyMap(), overrides = SongOverrides())
    }
}
