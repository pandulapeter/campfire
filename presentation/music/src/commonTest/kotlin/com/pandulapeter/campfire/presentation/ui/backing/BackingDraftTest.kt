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
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame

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

    @Test
    fun `an undo restores the text before the edit and a redo the one after`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        draft.update { it + "a" }
        assertEquals("stored", draft.undo())
        assertEquals("stored", draft.text.value)
        assertEquals(false, draft.canUndo.value)
        assertEquals("storeda", draft.redo())
        assertEquals("storeda", draft.text.value)
        assertEquals(false, draft.canRedo.value)
    }

    @Test
    fun `a new edit clears what could be redone`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        draft.update { it + "a" }
        draft.undo()
        draft.update { it + "b" }
        assertEquals(false, draft.canRedo.value)
        assertNull(draft.redo())
        assertEquals("storedb", draft.text.value)
    }

    @Test
    fun `tempo steps in a row are undone as one`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        repeat(3) { draft.update(merge = "tempo") { it + "+" } }
        assertEquals("stored", draft.undo())
        assertNull(draft.undo())
    }

    @Test
    fun `an undo ends a merge so the next tempo step is undone alone`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        draft.update { it + "a" }
        draft.update(merge = "tempo") { it + "+" }
        draft.undo()
        draft.update(merge = "tempo") { it + "-" }
        assertEquals("storeda", draft.undo())
        assertEquals("stored", draft.undo())
    }

    @Test
    fun `the stack keeps the last fifty edits`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        repeat(BackingDraft.MAX_UNDO_STEPS + 5) { index -> draft.update { "edit $index" } }
        var undone = 0
        while (draft.undo() != null) undone++
        assertEquals(BackingDraft.MAX_UNDO_STEPS, undone)
        assertEquals("edit 4", draft.text.value)
    }

    @Test
    fun `the reading of every text the draft writes is kept for the screen and a new one is read for another text`() = runTest(UnconfinedTestDispatcher()) {
        val draft = storedDraft()
        val edited = draft.update { it + "a" }!!
        val read = draft.readingOf(edited)
        assertSame(read, draft.readingOf(edited))
        val undone = draft.undo()!!
        assertSame(draft.readingOf(undone), draft.readingOf("stored"))
        val redone = draft.redo()!!
        val redoneReading = draft.readingOf(redone)
        assertSame(redoneReading, draft.readingOf("storeda"))
        assertNotSame(redoneReading, draft.readingOf("other"))
    }

    @Test
    fun `a draft naming no key keeps the reading of the text its first edit wrote with the key named`() = runTest(UnconfinedTestDispatcher()) {
        val draft = BackingDraft(backgroundScope, preferences, preference, ::read)
        val unnamed = BackingDraftText.of(bpm = 120, style = strum).replace("{key: G}\n", "")
        preferences.value = testPreferences().copy(backingDraft = unnamed)
        val written = draft.update { BackingDraftText.withTempo(it, 130) }!!
        val reading = draft.readingOf(written)
        assertEquals("G", reading.namedKey)
        assertSame(reading, draft.readingOf(written))
    }

    private fun TestScope.storedDraft() = BackingDraft(backgroundScope, preferences, preference, ::read).also {
        preferences.value = testPreferences().copy(backingDraft = "stored")
    }
}
