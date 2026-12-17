/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.visual.PendingLine
import kotlin.test.Test
import kotlin.test.assertEquals

class LineEmptiedTest {

    private fun assertEmptied(before: String, after: String, isPartKept: Boolean, block: Int = 0) {
        var text = before
        val edits = LaneEdits(
            readingOf = ::BackingDraftReading,
            onDraftChanged = { _, change -> text = change(text) },
            isInert = { false },
            keepsStyles = true,
        )
        assertEquals(isPartKept, edits.lineEmptied(PendingLine(block = block, at = 0), merge = null), before)
        assertEquals(after, text)
    }

    private val verse = "{start_of_verse}\nTwo\n{end_of_verse}\n"

    @Test
    fun `typing goes on in a part that stays`() {
        assertEmptied("{start_of_verse}\nOne\n{end_of_verse}\n\n$verse", "{start_of_verse}\n{end_of_verse}\n\n$verse", isPartKept = true)
        assertEmptied("One\nMore\n\n$verse", "More\n\n$verse", isPartKept = true)
        val tab = "{start_of_tab}\ne|--1--|\n{end_of_tab}"
        assertEmptied("One\n$tab\n\n$verse", "$tab\n\n$verse", isPartKept = true)
    }

    @Test
    fun `typing ends where the paragraph goes though what stood before it stays`() {
        assertEmptied("One\n\n$verse", verse, isPartKept = false)
        assertEmptied("{image: a.png}\n\nOne\n\n$verse", "{image: a.png}\n\n$verse", isPartKept = false)
        assertEmptied("$verse\n# My note\nOne\n\n$verse", "$verse\n# My note\n\n$verse", isPartKept = false, block = 1)
    }
}
