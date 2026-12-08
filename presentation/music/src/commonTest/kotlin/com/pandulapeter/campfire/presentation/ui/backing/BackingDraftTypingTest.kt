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

import com.pandulapeter.campfire.data.model.groove.StoredBackingDraft
import com.pandulapeter.campfire.presentation.ui.state.DebouncedWrite
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The Text side's typing: the draft at once, read and heard once typing rests, a run of it one undo step. */
class BackingDraftTypingTest {

    private val written = mutableListOf<String>()
    private val storedWrite = DebouncedWrite<StoredBackingDraft> { written += it.text }
    private val heard = mutableListOf<String>()

    @Test
    fun `typing is the draft at once and is read and heard only once it rests`() = runTest {
        val draft = storedDraft()
        draft.type("storeda", onSettled = heard::add)
        draft.type("storedab", onSettled = heard::add)
        assertEquals("storedab", draft.text.value)
        storedWrite.takeWaiting()()
        assertEquals(listOf("storedab"), written)
        advanceTimeBy(BackingDraft.TYPING_REST_MILLIS - 1)
        assertEquals("stored", draft.settled.value)
        assertEquals(emptyList(), heard)
        advanceTimeBy(2)
        assertEquals("storedab", draft.settled.value)
        assertEquals(listOf("storedab"), heard)
    }

    @Test
    fun `a run of typing is one undo step and a rest ends it`() = runTest {
        val draft = storedDraft()
        draft.type("storeda", onSettled = heard::add)
        draft.type("storedab", onSettled = heard::add)
        advanceTimeBy(BackingDraft.TYPING_REST_MILLIS + 1)
        draft.type("storedabc", onSettled = heard::add)
        assertEquals("storedab", draft.undo())
        assertEquals("stored", draft.undo())
        assertNull(draft.undo())
    }

    @Test
    fun `a rest held back ends the run of typing only once let go of`() = runTest {
        val draft = storedDraft()
        draft.isTypingRestAllowed.value = false
        draft.type("storeda", onSettled = heard::add)
        advanceTimeBy(BackingDraft.TYPING_REST_MILLIS * 3)
        draft.type("storedab", onSettled = heard::add)
        advanceTimeBy(BackingDraft.TYPING_REST_MILLIS * 3)
        assertEquals("stored", draft.settled.value)
        draft.isTypingRestAllowed.value = true
        runCurrent()
        assertEquals(listOf("storedab"), heard)
        assertEquals("stored", draft.undo())
    }

    @Test
    fun `an undo while typing settles at once and the typing is never heard after it`() = runTest {
        val draft = storedDraft()
        draft.type("storeda", onSettled = heard::add)
        assertEquals("stored", draft.undo())
        assertEquals("stored", draft.settled.value)
        advanceTimeBy(BackingDraft.TYPING_REST_MILLIS + 1)
        assertEquals(emptyList(), heard)
        assertEquals("storeda", draft.redo())
        assertEquals("storeda", draft.settled.value)
    }

    @Test
    fun `an edit while typing starts from the typed text and settles it at once as a step of its own`() = runTest {
        val draft = storedDraft()
        draft.type("storeda", onSettled = heard::add)
        assertEquals("storedab", draft.update { it + "b" })
        assertEquals("storedab", draft.settled.value)
        advanceTimeBy(BackingDraft.TYPING_REST_MILLIS + 1)
        assertEquals(emptyList(), heard)
        assertEquals("storeda", draft.undo())
    }

    @Test
    fun `typing the draft’s own text changes nothing`() = runTest {
        val draft = storedDraft()
        draft.type("stored", onSettled = heard::add)
        advanceTimeBy(BackingDraft.TYPING_REST_MILLIS + 1)
        assertEquals(false, draft.canUndo.value)
        assertEquals(emptyList(), heard)
    }

    private fun TestScope.storedDraft() = BackingDraft(backgroundScope, { StoredBackingDraft(text = "stored", origin = null) }, storedWrite::set, { null }).also { runCurrent() }
}
