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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** A draft written into the song editor's field: the field's history is the one, and the draft follows the field. */
class BackingDraftFieldTest {

    private val writes = mutableListOf<Pair<String, Any?>>()

    @Test
    fun `an edit is written into the field with its merge and takes no step of the draft’s own`() = runTest(UnconfinedTestDispatcher()) {
        val draft = fieldDraft()
        draft.update(merge = "tempo") { "$it 1" }
        draft.update(merge = "tempo") { "$it 2" }
        assertEquals(listOf<Pair<String, Any?>>("song 1" to "tempo", "song 1 2" to "tempo"), writes)
        assertEquals("song 1 2", draft.settled.value)
        assertFalse(draft.canUndo.value)
        assertNull(draft.undo())
    }

    @Test
    fun `a text the field comes to hold otherwise is the draft at once and settled and writes nothing back`() = runTest(UnconfinedTestDispatcher()) {
        val draft = fieldDraft()
        assertEquals("undone", draft.follow("undone"))
        assertEquals("undone", draft.settled.value)
        assertNull(draft.follow("undone"))
        assertEquals(emptyList<Pair<String, Any?>>(), writes)
    }

    @Test
    fun `a text followed before the opened one is read is not overwritten by it`() = runTest(UnconfinedTestDispatcher()) {
        val opened = CompletableDeferred<StoredBackingDraft>()
        val draft = BackingDraft(backgroundScope, { opened.await() }, {}, { null }, namesKey = false, field = { text, merge -> writes += text to merge })
        draft.follow("newer")
        opened.complete(StoredBackingDraft(text = "older", origin = null))
        assertEquals("newer", draft.text.value)
    }

    private fun TestScope.fieldDraft() = BackingDraft(
        scope = backgroundScope,
        loadStored = { StoredBackingDraft(text = "song", origin = null) },
        storedWrite = {},
        readBuiltInStyle = { null },
        namesKey = false,
        field = { text, merge -> writes += text to merge },
    )
}
