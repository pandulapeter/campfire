/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.checklist

import kotlin.test.Test
import kotlin.test.assertEquals

class ChecklistHeadingTest {

    @Test
    fun `checked keys no listed item has are hidden`() = assertEquals(2, hiddenCountOf(setOf("a", "x", "y"), listOf("a", "b")) { it })

    @Test
    fun `a row listed but no longer checked does not make up for a hidden one`() = assertEquals(1, hiddenCountOf(setOf("x"), listOf("a", "b")) { it })

    @Test
    fun `an item listed twice counts once`() = assertEquals(1, hiddenCountOf(setOf("a", "x"), listOf("a", "a")) { it })

    @Test
    fun `nothing is hidden while everything checked is listed`() = assertEquals(0, hiddenCountOf(setOf("a"), listOf("a", "b")) { it })
}
