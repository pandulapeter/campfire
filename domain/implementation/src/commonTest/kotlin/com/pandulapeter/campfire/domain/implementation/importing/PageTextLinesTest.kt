/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.importing

import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.data.model.importing.PageLineMarks
import com.pandulapeter.campfire.domain.api.importing.pageLineDirectionsOf
import com.pandulapeter.campfire.domain.api.importing.pageTextLinesOf
import kotlin.test.Test
import kotlin.test.assertEquals

class PageTextLinesTest {

    @Test
    fun `each line has the direction its page marked and a blank or unmarked one has none`() {
        val directions = pageLineDirectionsOf("Lantern song\n\nAm   C\nשלום עולם", listOf(marks(false), null, marks(null), marks(true)))

        assertEquals(listOf(WritingDirection.LEFT_TO_RIGHT, null, null, WritingDirection.RIGHT_TO_LEFT), directions)
    }

    @Test
    fun `a line parted on its way gives its direction to each printed part so the directions are the lines’ own`() {
        val text = "Am   C\r\nשלום\r\rעולם\nend"
        val marks = listOf(marks(true), marks(true), marks(false))

        assertEquals(
            listOf("Am   C" to true, "שלום" to true, "" to null, "עולם" to true, "end" to false),
            pageTextLinesOf(text, marks).map { it.text }.zip(pageLineDirectionsOf(text, marks).map { it?.let { direction -> direction == WritingDirection.RIGHT_TO_LEFT } }),
        )
    }

    @Test
    fun `a paste and a text whose lines are not the marked ones say no direction`() {
        val text = "Am   C\nשלום עולם"

        assertEquals(listOf(null, null), pageLineDirectionsOf(text, null))
        assertEquals(listOf(null, null), pageLineDirectionsOf(text, listOf(marks(true))))
    }

    @Test
    fun `the page model is given the same lines whatever direction they are marked with`() {
        val text = "Am   C\nשלום עולם"

        assertEquals(pageTextLinesOf(text, listOf(marks(null), marks(null))), pageTextLinesOf(text, listOf(marks(true), marks(false))))
    }

    private fun marks(isRightToLeft: Boolean?) = PageLineMarks(
        size = 1f,
        isBold = false,
        isItalic = false,
        isMonospace = false,
        isHeading = false,
        isLink = false,
        isNewBlock = false,
        isLandmark = false,
        isRightToLeft = isRightToLeft,
    )
}
