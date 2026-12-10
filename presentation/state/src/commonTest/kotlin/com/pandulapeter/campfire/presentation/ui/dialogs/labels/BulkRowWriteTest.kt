/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.labels

import androidx.compose.ui.state.ToggleableState
import kotlin.test.Test
import kotlin.test.assertEquals

class BulkRowWriteTest {

    private val fileNames = listOf("a.cho", "b.cho", "c.cho")
    private val originalKeys = mapOf("a.cho" to setOf("rock"), "b.cho" to setOf("rock", "folk"), "c.cho" to emptySet())

    @Test
    fun `a ticked row puts the label on every song`() {
        assertEquals(BulkRowWrite(addTo = fileNames, removeFrom = emptyList()), BulkRowWrite.of(ToggleableState.On, "rock", fileNames, originalKeys))
    }

    @Test
    fun `an emptied row takes the label off every song`() {
        assertEquals(BulkRowWrite(addTo = emptyList(), removeFrom = fileNames), BulkRowWrite.of(ToggleableState.Off, "rock", fileNames, originalKeys))
    }

    @Test
    fun `a row back to half ticked puts every song back as it was when the sheet opened`() {
        assertEquals(
            BulkRowWrite(addTo = listOf("a.cho", "b.cho"), removeFrom = listOf("c.cho")),
            BulkRowWrite.of(ToggleableState.Indeterminate, "rock", fileNames, originalKeys),
        )
    }
}
