/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.MatchMode
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.LabelSortingMode
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.playing.PendingOverrides
import com.pandulapeter.campfire.presentation.ui.playing.SongOverrides
import com.pandulapeter.campfire.presentation.ui.playing.SongPlace
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PendingWritesTest {

    private var stored = preferences()
    private val events = mutableListOf<String>()
    private val write: PreferencesWrite = { update ->
        events += "preferences"
        stored = update(stored)
    }
    private var storeAttempts = 0
    private val store: suspend () -> Unit = { storeAttempts++ }

    @Test
    fun `a preference made by it saves once it holds still`() = runTest {
        val fontScale = PendingWrites(backgroundScope, DELAY, write, store, awaitLaunchedWrites = {}).preference<Float> { copy(fontScale = it) }
        fontScale.set(1.3f)
        runCurrent()
        assertEquals(emptyList(), events)
        advanceTimeBy(DELAY + 1)
        assertEquals(listOf("preferences"), events)
        assertEquals(1.3f, stored.fontScale)
        assertNull(fontScale.pending.value)
    }

    @Test
    fun `flushAll writes every waiting preference in one write and the overrides after it`() = runTest {
        val pendingWrites = PendingWrites(backgroundScope, DELAY, write, store, awaitLaunchedWrites = {})
        val fontScale = pendingWrites.preference<Float> { copy(fontScale = it) }
        val numbering = pendingWrites.preference<Boolean> { copy(shouldNumberSections = it) }
        val tempos = PendingOverrides(
            scope = backgroundScope,
            pendingWrites = pendingWrites,
            stored = MutableStateFlow(SongOverrides<Int>()),
            name = "tempo",
            launchWrite = { backgroundScope.launch { it() } },
            write = { _, value ->
                events += "override $value"
                true
            },
            onFailed = {},
        )
        fontScale.set(1.4f)
        numbering.set(false)
        tempos.set(SongPlace("a.cho", null), 90)
        pendingWrites.flushAll()
        assertEquals(listOf("preferences", "override 90"), events)
        assertEquals(1.4f, stored.fontScale)
        assertEquals(false, stored.shouldNumberSections)
        advanceTimeBy(DELAY * 2)
        assertEquals(listOf("preferences", "override 90"), events)
    }

    @Test
    fun `what a screen holds is written by every flush until the screen lets go of it`() = runTest {
        val pendingWrites = PendingWrites(backgroundScope, DELAY, write, store, awaitLaunchedWrites = {})
        var isUnwritten = false
        val release = pendingWrites.hold(isUnwritten = { isUnwritten }) { events += "held" }
        assertFalse(pendingWrites.isHoldingUnwritten)
        isUnwritten = true
        assertTrue(pendingWrites.isHoldingUnwritten)
        pendingWrites.flushAll()
        pendingWrites.flushAll()
        assertEquals(listOf("held", "held"), events.filter { it == "held" })
        release()
        assertFalse(pendingWrites.isHoldingUnwritten)
        pendingWrites.flushAll()
        assertEquals(2, events.count { it == "held" })
    }

    @Test
    fun `a value set after the flush was read is kept waiting`() = runTest {
        val pendingWrites = PendingWrites(
            scope = backgroundScope,
            delayMillis = DELAY,
            writePreferences = { update ->
                fontScale.set(1.5f)
                write(update)
            },
            storePreferences = store,
            awaitLaunchedWrites = {},
        )
        fontScale = pendingWrites.preference { copy(fontScale = it) }
        val numbering = pendingWrites.preference<Boolean> { copy(shouldNumberSections = it) }
        fontScale.set(1.4f)
        numbering.set(false)
        pendingWrites.flushAll()
        assertEquals(1.4f, stored.fontScale)
        assertEquals(1.5f, fontScale.pending.value)
        assertNull(numbering.pending.value)
    }

    @Test
    fun `a write made by it saves the last value once it holds still`() = runTest {
        val draft = PendingWrites(backgroundScope, DELAY, write, store, awaitLaunchedWrites = {}).write<String> { events += "file $it" }
        draft.set("a")
        advanceTimeBy(DELAY / 2)
        draft.set("ab")
        runCurrent()
        assertEquals(emptyList(), events)
        advanceTimeBy(DELAY + 1)
        assertEquals(listOf("file ab"), events)
    }

    @Test
    fun `a write made by it saves what never holds still every so often`() = runTest {
        val draft = PendingWrites(backgroundScope, DELAY, write, store, awaitLaunchedWrites = {}).write<String> { events += "file $it" }
        repeat(50) {
            draft.set("a$it")
            advanceTimeBy(DELAY / 2)
        }
        assertEquals(1, events.size)
    }

    @Test
    fun `flushAll writes a waiting file after the preferences and nothing is written twice`() = runTest {
        val pendingWrites = PendingWrites(backgroundScope, DELAY, write, store, awaitLaunchedWrites = {})
        val fontScale = pendingWrites.preference<Float> { copy(fontScale = it) }
        val draft = pendingWrites.write<String> { events += "file $it" }
        fontScale.set(1.4f)
        draft.set("text")
        pendingWrites.flushAll()
        assertEquals(listOf("preferences", "file text"), events)
        advanceTimeBy(DELAY * 2)
        assertEquals(listOf("preferences", "file text"), events)
    }

    @Test
    fun `preferences whose write failed are tried again as the app leaves the front and as it comes back`() = runTest {
        val pendingWrites = PendingWrites(backgroundScope, DELAY, write, store, awaitLaunchedWrites = {})
        pendingWrites.preference<Float> { copy(fontScale = it) }.set(1.4f)
        advanceTimeBy(DELAY * 2)
        assertEquals(0, storeAttempts)
        pendingWrites.flushAll()
        assertEquals(1, storeAttempts)
        pendingWrites.onAppStarted()
        runCurrent()
        assertEquals(2, storeAttempts)
    }

    private lateinit var fontScale: DebouncedPreference<Float>

    private companion object {
        const val DELAY = 500L

        fun preferences() = UserPreferences(
            isPerformanceModeEnabled = false,
            shouldShowArchivedSetlists = false,
            areChordsEnabled = true,
            areSetlistsEnabled = true,
            isMetronomeEnabled = true,
            fontScale = UserPreferences.DEFAULT_FONT_SCALE,
            sortingMode = SortingMode.BY_TITLE,
            setlistSortingMode = SetlistSortingMode.BY_DATE,
            uiMode = UiMode.SYSTEM_DEFAULT,
            themeColor = UserPreferences.ThemeColor.CAMPFIRE,
            isAppIconThemed = true,
            isCoverArtEnabled = true,
            shouldNumberSections = true,
            language = AppLanguage.SYSTEM_DEFAULT,
            chordSpelling = UserPreferences.ChordSpelling.Default,
            transpositions = emptyMap(),
            foldedSections = emptyMap(),
            tagMatchMode = MatchMode.ANY,
            languageMatchMode = MatchMode.ANY,
            tagSortingMode = LabelSortingMode.BY_USAGE,
            languageSortingMode = LabelSortingMode.BY_USAGE,
        )
    }
}
