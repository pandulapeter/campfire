/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.tuner

import kotlin.test.Test
import kotlin.test.assertEquals

class TunerFrequencyTest {

    @Test
    fun `a frequency is written to a tenth after the language’s own separator`() {
        assertEquals("82,4", oneDecimal(82.41f, decimalSeparator = ","))
        assertEquals("440.0", oneDecimal(440f, decimalSeparator = "."))
    }
}
