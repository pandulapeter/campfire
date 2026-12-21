/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue

class HighlightedCardLayoutTest {

    @Test
    fun `the painting takes a corner of a phone card and a strip of a wide one`() {
        assertTrue(highlightedCardLayout(344.dp).textWidth > 344.dp / 2)
        assertTrue(highlightedCardLayout(1200.dp).textWidth < 1200.dp / 2)
    }

    @Test
    fun `a dialog card on a phone gives the words a larger share than a card as wide as the phone`() {
        val dialogCard = highlightedCardLayout(264.dp)
        val phoneCard = highlightedCardLayout(344.dp)
        assertTrue(dialogCard.textWidth / 264.dp > phoneCard.textWidth / 344.dp)
        assertTrue(dialogCard.textWidth <= phoneCard.textWidth)
    }

    @Test
    fun `the painting is opaque only past the words and within the card`() {
        listOf(232.dp, 264.dp, 280.dp, 344.dp, 599.dp, 600.dp, 800.dp, 2400.dp).forEach { width ->
            val layout = highlightedCardLayout(width)
            assertTrue(layout.paintingStart + layout.fade >= layout.textWidth, "At $width")
            assertTrue(layout.paintingStart + layout.fade <= width, "At $width")
        }
    }
}
