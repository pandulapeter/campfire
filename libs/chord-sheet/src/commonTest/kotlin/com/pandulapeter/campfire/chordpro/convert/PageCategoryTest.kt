/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PageCategoryTest {

    @Test
    fun `a shelf of songs is no artist and a name beside one is`() {
        listOf("Christmas Carols", "Népdalok", "Piosenki harcerskie", "Kolędy i pastorałki", "Misc Soundtrack", "Unknown Artist", "Cântece de munte", "Українські народні пісні").forEach {
            assertNull(PageCategory.withoutCategory(it), it)
        }
        listOf("The Invented Band", "Traditional", "Songs of Dana", "Shiri Levi", "The Kids").forEach { assertEquals(it, PageCategory.withoutCategory(it)) }
        assertNull(PageCategory.withoutCategory("Unknown - Example Tabs"))
        assertNull(PageCategory.withoutCategory("Folk Songs - Ukulele Tabs"))
        assertEquals("Silent River" to null, ChordSheetTitles.split("Silent River - Autor nieznany"))
        assertEquals("Dana Levi", PageCategory.withoutCategory("Christmas Carols - Dana Levi"))
        assertEquals("Dana Levi", PageCategory.withoutCategory("Dana Levi - Irish folk songs"))
        assertEquals("The Invented Band", PageCategory.withoutCategory("Misc Soundtrack/The Invented Band"))
    }

    @Test
    fun `the part of a service a song is sung at is no artist`() {
        listOf("Comunión", "Canto de Entrada", "Ofertorio", "Canto a la Virgen", "Postcomunión. Semana Santa", "Áldozásra", "Na wejście", "Einzug").forEach { assertNull(PageCategory.withoutCategory(it), it) }
        assertEquals("Lanterna do rio" to null, ChordSheetTitles.split("Lanterna do rio - Comunhão"))
        assertEquals("Alleluia" to "The Invented Band", ChordSheetTitles.split("The Invented Band - Alleluia"))
        listOf("Gloria", "Santo", "Dana Entrada", "The Communion").forEach { assertEquals(it, PageCategory.withoutCategory(it)) }
    }

    @Test
    fun `a heading of a title and a shelf names the title whichever comes first`() {
        assertEquals("Latarnie nad rzeką" to null, ChordSheetTitles.split("Latarnie nad rzeką - Piosenki harcerskie"))
        assertEquals("Lámpások" to null, ChordSheetTitles.split("Gyerekdalok - Lámpások"))
    }

    @Test
    fun `a song keeps no shelf as its artist`() {
        val song = ChordSheetConverter.convert(ChordSheet.ofPlainText("Artist: Misc Christmas\n\nG      C\nLanterns on the hill")).single()
        assertEquals(false, "{artist" in song, song)
    }
}
