/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.library

import com.pandulapeter.campfire.domain.api.deletion.ForgetDeletedUseCase
import com.pandulapeter.campfire.domain.implementation.FollowedRepositoryStub
import com.pandulapeter.campfire.domain.implementation.StyleRepositoryStub
import com.pandulapeter.campfire.domain.implementation.RecordingSharedLinksRepository
import com.pandulapeter.campfire.domain.implementation.SetlistRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SongRepositoryStub
import com.pandulapeter.campfire.domain.implementation.SyncRepositoryStub
import com.pandulapeter.campfire.domain.implementation.TEST_PREFERENCES
import com.pandulapeter.campfire.domain.implementation.UserPreferencesRepositoryStub
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.sync.SyncDeletionPolicy
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/**
 * The deletion's own sync run carries the answer the user typed, and a run that is already going would keep it from
 * starting, so the order of what the use case asks for is what is pinned here.
 */
class DeleteLibraryUseCaseImplTest {

    private val events = mutableListOf<String>()
    private var savedPreferences: UserPreferences? = null

    @Test
    fun `stops the run going before deleting and notes every share stopped and starts one with the deletions allowed after`() = runTest {
        useCase().invoke()

        assertEquals(
            listOf(
                "cancelSynchronization",
                "deleteAllSongs",
                "deleteAllSetlists",
                "deleteAllStyles",
                "forgetDeleted(null)",
                "updateUserPreferences",
                "stopSharingEverything",
                "synchronize(DELETE_REMOTELY)",
            ),
            events,
        )
    }

    @Test
    fun `starts the run and throws when a song could not be deleted`() = runTest {
        val failure = IllegalStateException("The songs could not be deleted.")

        val thrown = assertFailsWith<IllegalStateException> { useCase(songsFailure = failure).invoke() }

        // Compared by message, since the coroutine machinery may hand back a copy that carries the stack it crossed.
        assertEquals(failure.message, thrown.message)
        assertEquals(
            listOf(
                "cancelSynchronization",
                "deleteAllSetlists",
                "deleteAllStyles",
                "forgetDeleted(null)",
                "updateUserPreferences",
                "stopSharingEverything",
                "synchronize(DELETE_REMOTELY)",
            ),
            events,
        )
    }

    @Test
    fun `clears the transpositions and the folded sections`() = runTest {
        useCase().invoke()

        assertEquals(emptyMap(), savedPreferences?.transpositions)
        assertEquals(emptyMap(), savedPreferences?.foldedSections)
    }

    private fun useCase(songsFailure: Exception? = null) = DeleteLibraryUseCaseImpl(
        songRepository = object : SongRepositoryStub() {
            override suspend fun deleteAllSongs() {
                songsFailure?.let { throw it }
                events += "deleteAllSongs"
            }
        },
        setlistRepository = object : SetlistRepositoryStub() {
            override suspend fun deleteAllSetlists() {
                events += "deleteAllSetlists"
            }
        },
        styleRepository = object : StyleRepositoryStub() {
            override suspend fun deleteAllStyles() {
                events += "deleteAllStyles"
            }
        },
        userPreferencesRepository = object : UserPreferencesRepositoryStub() {
            override suspend fun updateUserPreferences(transform: (UserPreferences) -> UserPreferences) {
                events += "updateUserPreferences"
                savedPreferences = transform(
                    TEST_PREFERENCES.copy(transpositions = mapOf("foo.cho" to 2), foldedSections = mapOf("foo.cho" to setOf("Chorus"))),
                )
            }
        },
        syncRepository = object : SyncRepositoryStub() {
            override fun synchronize(deletionPolicy: SyncDeletionPolicy): Boolean {
                events += "synchronize($deletionPolicy)"
                return true
            }

            override fun cancelSynchronization() {
                events += "cancelSynchronization"
            }
        },
        sharedLinksRepository = RecordingSharedLinksRepository(events),
        followedRepository = FollowedRepositoryStub(),
        forgetDeleted = object : ForgetDeletedUseCase {
            override suspend fun invoke(id: String?) {
                events += "forgetDeleted($id)"
            }
        },
        logger = Logger.Standard,
    )
}
