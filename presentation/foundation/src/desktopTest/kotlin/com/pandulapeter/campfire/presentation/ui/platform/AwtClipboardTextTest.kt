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
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class AwtClipboardTextTest {

    @Test
    fun `a clipboard whose owner changes it while it is read is read again`() = runTest {
        listOf(IllegalStateException(), IOException(), UnsupportedFlavorException(DataFlavor.stringFlavor)).forEach { failure ->
            var reads = 0
            assertEquals("Lyrics", awtClipboardText { if (++reads == 1) throw failure else "Lyrics" })
        }
    }

    @Test
    fun `a clipboard that never answers reads as empty`() = runTest {
        assertNull(awtClipboardText { throw IOException("Owner timed out") })
    }
}
