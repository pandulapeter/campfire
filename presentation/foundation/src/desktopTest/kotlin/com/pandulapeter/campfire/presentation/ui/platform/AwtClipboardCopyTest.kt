/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class AwtClipboardCopyTest {

    @Test
    fun `a clipboard busy for a moment is written again`() = runTest {
        var writes = 0
        assertTrue(awtClipboardCopy { if (++writes == 1) throw IllegalStateException("cannot open system clipboard") })
    }

    @Test
    fun `a clipboard that stays busy is a copy not made`() = runTest {
        assertFalse(awtClipboardCopy { throw IllegalStateException("cannot open system clipboard") })
    }
}
