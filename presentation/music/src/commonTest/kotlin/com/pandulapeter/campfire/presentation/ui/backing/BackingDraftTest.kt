/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingRole
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import com.pandulapeter.campfire.presentation.ui.state.DebouncedPreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BackingDraftTest {

    private val preferences = MutableStateFlow<UserPreferences?>(null)
    private val preference = DebouncedPreference<String> { copy(backingDraft = it) }
    private val strum = BackingStyle(
        name = "Strum",
        tracks = listOf(BackingTrack(name = null, instrument = "guitar", pattern = BackingPattern.Strum)),
    )
    private val waltz = BackingStyle(
        name = "Waltz",
        tracks = listOf(BackingTrack(name = null, instrument = "bass", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Note(BackingRole.ROOT)))))),
        beats = 3,
    )

    /** The first two built-ins unreadable or of another meter, so that the first one of 4/4 that reads is the start. */
    private suspend fun read(id: String) = when (id) {
        BuiltInBackingStyles.ids[0] -> error("unreadable")
        BuiltInBackingStyles.ids[1] -> waltz
        else -> strum
    }

    @Test
    fun `nothing is shown before the preferences are read and then the first readable built in of 4 4 is the start`() = runTest(UnconfinedTestDispatcher()) {
        val draft = BackingDraft(backgroundScope, preferences, preference, ::read)
        assertNull(draft.text.value)
        preferences.value = testPreferences()
        assertEquals(BackingDraftText.of(bpm = 120, style = strum), draft.text.value)
    }

    @Test
    fun `a stored draft wins over the start and an edit not yet written wins over both`() = runTest(UnconfinedTestDispatcher()) {
        val draft = BackingDraft(backgroundScope, preferences, preference, ::read)
        preferences.value = testPreferences().copy(backingDraft = "stored")
        assertEquals("stored", draft.text.value)
        draft.update { "edited" }
        assertEquals("edited", draft.text.value)
    }

    @Test
    fun `two edits made before the draft is read again both reach it`() = runTest {
        val draft = BackingDraft(backgroundScope, preferences, preference, ::read)
        preferences.value = testPreferences().copy(backingDraft = "stored")
        runCurrent()
        // Nothing runs between the two, so the draft's text does not emit the first edit before the second is made.
        draft.update { it + "a" }
        draft.update { it + "b" }
        assertEquals("storedab", preference.pending.value)
    }

    @Test
    fun `an edit that changes nothing writes nothing`() = runTest(UnconfinedTestDispatcher()) {
        val draft = BackingDraft(backgroundScope, preferences, preference, ::read)
        preferences.value = testPreferences().copy(backingDraft = "stored")
        assertNull(draft.update { it })
        assertNull(preference.pending.value)
    }
}
