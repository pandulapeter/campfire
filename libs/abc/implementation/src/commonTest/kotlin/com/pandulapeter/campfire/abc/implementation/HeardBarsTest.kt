/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.abc.implementation

import kotlin.test.Test
import kotlin.test.assertEquals

class HeardBarsTest {

    @Test
    fun `a tune played straight through is heard in its written bars`() {
        val bars = heardBarsOf(barLines = listOf(100, 400), symbols = listOf(HeardSymbol(0, 0, 100), HeardSymbol(100, 100, 300), HeardSymbol(400, 400, 200)))
        assertEquals(listOf(HeardBar(0, 0, 100), HeardBar(100, 100, 300), HeardBar(400, 400, 200)), bars)
    }

    @Test
    fun `a jump back starts a bar where it lands - and the stretch before ends there`() {
        val symbols = listOf(HeardSymbol(0, 0, 200), HeardSymbol(200, 200, 200), HeardSymbol(400, 0, 200), HeardSymbol(600, 200, 100))
        assertEquals(listOf(HeardBar(0, 0, 200), HeardBar(200, 200, 200), HeardBar(400, 0, 200), HeardBar(600, 200, 100)), heardBarsOf(listOf(200, 400), symbols))
    }

    @Test
    fun `a stretch starting with a rest still starts at it`() {
        val symbols = listOf(HeardSymbol(0, 0, 200), HeardSymbol(200, 0, 100), HeardSymbol(300, 100, 100))
        assertEquals(listOf(HeardBar(0, 0, 200), HeardBar(200, 0, 200)), heardBarsOf(listOf(200), symbols))
    }
}
