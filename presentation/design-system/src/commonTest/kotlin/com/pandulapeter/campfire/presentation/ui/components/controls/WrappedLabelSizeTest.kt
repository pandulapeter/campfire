/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.controls

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WrappedLabelSizeTest {

    private fun size(oneLineUpTo: Float, wrappedUpTo: Float) = wrappedLabelSize(
        smallest = 21f,
        largest = 28f,
        floor = 10.5f,
        step = 0.5f,
        fitsOneLine = { it <= oneLineUpTo },
        fitsWrapped = { it <= wrappedUpTo },
    )

    @Test
    fun `labels that fit on one line made smaller do not wrap`() {
        assertNull(size(oneLineUpTo = 21f, wrappedUpTo = 28f))
    }

    @Test
    fun `labels too long for one line are as large as two lines allow`() {
        assertEquals(28f, size(oneLineUpTo = 20f, wrappedUpTo = 30f))
        assertEquals(24.5f, size(oneLineUpTo = 20f, wrappedUpTo = 24.6f))
    }

    @Test
    fun `a word too long for its segment goes down to the ordinary text size and no further`() {
        assertEquals(15f, size(oneLineUpTo = 8f, wrappedUpTo = 15f))
        assertNull(size(oneLineUpTo = 8f, wrappedUpTo = 10f))
    }
}
