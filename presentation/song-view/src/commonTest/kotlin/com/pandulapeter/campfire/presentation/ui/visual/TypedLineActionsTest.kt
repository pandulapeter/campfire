/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TypedLineActionsTest {

    @Test
    fun `Chord and Add are named in words only where the row has room for both names on one line`() {
        assertTrue(areLineActionLabelsShown(available = 600.dp, labelsWidth = 80.dp))
        assertFalse(areLineActionLabelsShown(available = 328.dp, labelsWidth = 80.dp))
        assertFalse(areLineActionLabelsShown(available = 400.dp, labelsWidth = 200.dp))
    }
}
