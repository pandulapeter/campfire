/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.deletion.RecentlyDeleted
import com.pandulapeter.campfire.domain.api.deletion.RecentlyDeletedItems
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import com.pandulapeter.campfire.domain.api.deletion.GetRecentlyDeletedUseCase
import com.pandulapeter.campfire.domain.api.setlists.UpdateDeletedSetlistsUseCase
import com.pandulapeter.campfire.presentation.ui.messages.MessageSink
import com.pandulapeter.campfire.presentation.ui.state.PendingWrites
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Steps of the transposition over a store whose writes take a while, and which the screens hear of later still. */
@OptIn(ExperimentalCoroutinesApi::class)
class TranspositionStepsTest {

    /** The preferences and the setlist as they are stored, and as the screens have them until [showStored]. */
    private val stored = MutableStateFlow(testPreferences())
    private val shown = MutableStateFlow<UserPreferences?>(stored.value)
    private val storedSetlists = MutableStateFlow(listOf(setlist()))
    private val shownSetlists = MutableStateFlow(storedSetlists.value)

    /** Completed once the writes under way are to end. */
    private var written = CompletableDeferred<Unit>()

    /** How many writes are to land before the storage is full. */
    private var writesLeft = Int.MAX_VALUE

    @Test
    fun `an export asked for right after the last step waits for it and reads it before the screens do`() = runTest {
        listOf(null, SETLIST).forEach { setlistFileName ->
            written = CompletableDeferred()
            val overrides = overrides()
            repeat(2) { overrides.stepTransposition(SONG, setlistFileName, 1) }
            val exported = async { overrides.awaitTranspositions()[SONG, setlistFileName] }
            runCurrent()
            assertFalse(exported.isCompleted)
            written.complete(Unit)
            assertEquals(2, exported.await())
            assertEquals(0, overrides.transpositions.value[SONG, setlistFileName])
            showStored()
            assertEquals(2, overrides.transpositions.value[SONG, setlistFileName])
        }
    }

    @Test
    fun `a step that fails leaves the export and the page with what the store holds`() = runTest {
        written.complete(Unit)
        listOf(null, SETLIST).forEach { setlistFileName ->
            val overrides = overrides()
            writesLeft = 1
            repeat(2) { overrides.stepTransposition(SONG, setlistFileName, 1) }
            runCurrent()
            assertEquals(1, overrides.awaitTranspositions()[SONG, setlistFileName])
            showStored()
            assertEquals(1, overrides.transpositions.value[SONG, setlistFileName])
            assertEquals(1, overrides.awaitTranspositions()[SONG, setlistFileName])
        }
    }

    @Test
    fun `a step in an archived setlist changes neither the export nor the page`() = runTest {
        written.complete(Unit)
        val overrides = overrides()
        overrides.stepTransposition(SONG, SETLIST, 1)
        runCurrent()
        storedSetlists.update { all -> all.map { it.copy(isArchived = true) } }
        overrides.stepTransposition(SONG, SETLIST, 1)
        runCurrent()
        assertEquals(1, overrides.awaitTranspositions()[SONG, SETLIST])
        showStored()
        assertEquals(1, overrides.transpositions.value[SONG, SETLIST])
    }

    private fun TestScope.showStored() {
        runCurrent()
        shown.value = stored.value
        shownSetlists.value = storedSetlists.value
        runCurrent()
    }

    private suspend fun write() {
        written.await()
        check(writesLeft-- > 0) { "The disk is full." }
    }

    private fun TestScope.overrides() = PlayingOverrides(
        scope = backgroundScope,
        userPreferences = shown,
        setlists = shownSetlists,
        songsByFileName = MutableStateFlow(emptyMap()),
        songFiles = object : SongFileTexts {
            override val songTexts = MutableStateFlow(emptyMap<String, String>())

            override suspend fun readSongText(fileName: String) = null

            override suspend fun replaceSongText(fileName: String, expectedText: String, text: String, beforeShown: () -> Unit) = false

            override fun following(fileName: String) = { fileName }

            override suspend fun <T> inTurn(file: () -> String?, block: suspend (fileName: String?) -> T) = block(file())
        },
        stores = OverrideStores(
            setlists = shownSetlists,
            songsByFileName = MutableStateFlow(emptyMap()),
            storedPreferences = stored.map { DataState.Idle(it) },
            storedSetlists = storedSetlists.map { DataState.Idle(it) },
            updateUserPreferences = object : UpdateUserPreferencesUseCase {
                override suspend fun invoke(update: (UserPreferences) -> UserPreferences) {
                    write()
                    stored.update(update)
                }
            },
            updateSetlist = { fileName, transform ->
                write()
                storedSetlists.value.firstOrNull { it.fileName == fileName }?.let(transform)?.also { storedSetlists.value = listOf(it) }
            },
        ),
        updateDeletedSetlists = object : UpdateDeletedSetlistsUseCase {
            override suspend fun invoke(songFileName: String, ids: Set<String>?, transform: (Setlist.Entry) -> Setlist.Entry) = emptyList<RecentlyDeleted.Setlist>()
        },
        getRecentlyDeleted = object : GetRecentlyDeletedUseCase {
            override fun invoke() = flowOf(RecentlyDeletedItems(entries = emptyList()))
        },
        messageSink = MessageSink(backgroundScope),
        pendingWrites = PendingWrites(backgroundScope, delayMillis = 0, writePreferences = {}, storePreferences = {}, awaitLaunchedWrites = {}),
    ).also { runCurrent() }

    private fun setlist() = Setlist(
        fileName = SETLIST,
        title = "Set",
        description = "",
        date = LocalDate(2026, 1, 1),
        isArchived = false,
        entries = listOf(Setlist.Entry(songFileName = SONG)),
        size = 0L,
    )

    private companion object {
        const val SONG = "song.cho"
        const val SETLIST = "set.setlist.json"
    }
}
