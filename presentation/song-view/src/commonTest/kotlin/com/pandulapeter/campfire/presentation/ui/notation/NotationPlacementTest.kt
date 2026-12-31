/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.notation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NotationPlacementTest {

    private val first = AbcTune("X:1\nK:C\nCDEF|", 0)
    private val second = AbcTune("X:2\nK:G\nGABc|", 0)
    private val tunes = setOf(first, second)

    private fun NotationPlacement.width(rememberedWidth: Int? = null, availableWidth: Int = 2_000, unitSize: Float = 2f, widestWidth: Int = 2_000) =
        widthFor(tunes, narrowestWidth = 300, widestWidth = widestWidth, availableWidth = availableWidth, unitSize = unitSize, remembered = rememberedWidth?.let { PlacedNotationWidth(it, isSettled = false) })

    @Test
    fun `tunes not yet placed are engraved for the narrowest column or for where the song was placed before`() {
        assertEquals(300, NotationPlacement().width())
        assertEquals(450, NotationPlacement().width(rememberedWidth = 450))
    }

    @Test
    fun `tunes are engraved for the narrowest column any of them was placed in - in units`() {
        val placement = NotationPlacement()
        placement.width()
        placement.place(first, widthPx = 1_000)
        placement.place(second, widthPx = 900)

        assertEquals(450, placement.width())
    }

    @Test
    fun `a layout swinging back to a width the tunes were engraved for settles on the narrowest width of the swing`() {
        val placement = NotationPlacement()
        placement.width()
        placement.place(first, widthPx = 1_000)
        assertEquals(500, placement.width())
        placement.place(first, widthPx = 800)
        assertEquals(400, placement.width())
        placement.place(first, widthPx = 1_000)

        assertEquals(400, placement.width())
        placement.place(first, widthPx = 800)
        assertEquals(400, placement.width())
    }

    @Test
    fun `a swing whose placements say what they were engraved for settles on the widest width that still fits`() {
        val placement = NotationPlacement()
        // The grid gives a tune engraved up to 470 units a column 500 units wide, and a wider one a column of 400.
        fun placeEngraving(engraved: Int) = placement.place(first, widthPx = if (engraved <= 470) 1_000 else 800, engravedFor = engraved)
        var width = placement.width()
        val engraved = mutableListOf(width)
        repeat(MAX_BOUNDARY_PROBES + 4) {
            placeEngraving(width)
            width = placement.width()
            if (width != engraved.last()) engraved += width
        }

        assertEquals(listOf(300, 500, 400, 450, 475, 462, 468, 471, 468), engraved)
        // A placement of a probe the layout has not yet replaced does not take the settled width down.
        placement.place(first, widthPx = 800, engravedFor = 471)
        assertEquals(468, placement.width())
        placeEngraving(468)
        assertEquals(468, placement.width())
    }

    @Test
    fun `a swing that passes a width twice settles on the narrowest it passed since`() {
        val placement = NotationPlacement()
        placement.width()
        listOf(1_705, 536, 315).forEach { units ->
            placement.place(first, widthPx = units * 2)
            assertEquals(units, placement.width())
        }
        placement.place(first, widthPx = 536 * 2)

        assertEquals(315, placement.width())
    }

    @Test
    fun `a settled width follows a narrower column down and never back up`() {
        val placement = NotationPlacement()
        placement.width()
        placement.place(first, widthPx = 1_000)
        placement.width()
        placement.place(first, widthPx = 800)
        placement.width()
        placement.place(first, widthPx = 1_000)
        assertEquals(400, placement.width())

        placement.place(first, widthPx = 700, engravedFor = 400)
        assertEquals(350, placement.width())
        placement.place(first, widthPx = 1_000, engravedFor = 350)
        assertEquals(350, placement.width())
        placement.place(first, widthPx = 100, engravedFor = 350)
        assertEquals(300, placement.width())
    }

    @Test
    fun `a placement wider than the widest column is engraved for the widest`() {
        val placement = NotationPlacement()
        placement.width(widestWidth = 600)
        placement.place(first, widthPx = 5_000)

        assertEquals(600, placement.width(widestWidth = 600))
        assertEquals(600, NotationPlacement().width(rememberedWidth = 900, widestWidth = 600))
    }

    @Test
    fun `a song opened again stays at the width it had settled on whatever wider column it is placed in`() {
        val placement = NotationPlacement()
        val remembered = PlacedNotationWidth(400, isSettled = true)
        fun width() = placement.widthFor(tunes, narrowestWidth = 300, widestWidth = 2_000, availableWidth = 2_000, unitSize = 2f, remembered = remembered)
        assertEquals(400, width())
        // Drawn as its text first, where its engraving is no longer kept, in a narrower column than its staff is given.
        placement.place(first, widthPx = 700)
        assertEquals(400, width())
        placement.place(first, widthPx = 1_000, engravedFor = 400)
        assertEquals(400, width())
        assertFalse(placement.isFollowingDown)

        placement.place(first, widthPx = 700, engravedFor = 400)
        assertEquals(350, width())
        assertTrue(placement.isFollowingDown)
    }

    @Test
    fun `a new page width follows the placement again`() {
        val placement = NotationPlacement()
        placement.width()
        placement.place(first, widthPx = 1_000)
        placement.width()
        placement.place(first, widthPx = 800)
        placement.width()
        placement.place(first, widthPx = 1_000)
        assertEquals(400, placement.width())

        assertEquals(500, placement.width(availableWidth = 2_100))
    }

    @Test
    fun `another arrangement of the page starts from the narrowest column whatever the one before placed`() {
        val placement = NotationPlacement()
        fun widthIn(arrangement: String, rememberedWidth: Int? = null) =
            placement.widthFor(tunes, narrowestWidth = 300, widestWidth = 2_000, availableWidth = 2_000, unitSize = 2f, remembered = rememberedWidth?.let { PlacedNotationWidth(it, isSettled = false) }, arrangement = arrangement)
        widthIn("one column")
        placement.place(first, widthPx = 1_600, engravedFor = 300)
        assertEquals(800, widthIn("one column"))
        placement.place(first, widthPx = 1_600, engravedFor = 800)
        assertEquals(800, widthIn("one column"))

        assertEquals(300, widthIn("pages"))
        assertEquals(300, widthIn("pages"))
        placement.place(first, widthPx = 700, engravedFor = 300)
        assertEquals(350, widthIn("pages"))
        assertEquals(800, widthIn("one column", rememberedWidth = 800))
    }

    @Test
    fun `a page resized before its new arrangement placed anything waits for the width it now asks for`() {
        val placement = NotationPlacement()
        fun widthIn(arrangement: String, narrowestWidth: Int, rememberedWidth: Int? = null) =
            placement.widthFor(tunes, narrowestWidth, widestWidth = narrowestWidth * 2, availableWidth = 2_000, unitSize = 2f, remembered = rememberedWidth?.let { PlacedNotationWidth(it, isSettled = false) }, arrangement = arrangement)
        widthIn("one column", narrowestWidth = 300)
        placement.place(first, widthPx = 1_000, engravedFor = 300)
        assertEquals(600, widthIn("pages", narrowestWidth = 300, rememberedWidth = 600))

        assertEquals(200, widthIn("pages", narrowestWidth = 200))
        placement.place(first, widthPx = 700, engravedFor = 200)
        assertEquals(350, widthIn("pages", narrowestWidth = 200))
    }

    @Test
    fun `a column narrower than the narrowest is engraved for the narrowest`() {
        val placement = NotationPlacement()
        placement.place(first, widthPx = 100)

        assertEquals(300, placement.width())
    }
}
