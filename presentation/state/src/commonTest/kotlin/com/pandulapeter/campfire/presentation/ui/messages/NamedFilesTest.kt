/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.messages

import kotlin.test.Test
import kotlin.test.assertEquals

class NamedFilesTest {

    @Test
    fun `up to three files are all named`() {
        assertEquals("\u2068a.cho\u2069", namedFiles(listOf("a.cho")))
        assertEquals("\u2068a.cho\u2069, \u2068b.cho\u2069, \u2068c.cho\u2069", namedFiles(listOf("a.cho", "b.cho", "c.cho")))
    }

    @Test
    fun `of more than three the first ones are named and an ellipsis says there are others`() {
        assertEquals("\u2068a.cho\u2069, \u2068b.cho\u2069, \u2068c.cho\u2069, \u2068…\u2069", namedFiles(listOf("a.cho", "b.cho", "c.cho", "d.cho", "e.cho")))
    }
}
