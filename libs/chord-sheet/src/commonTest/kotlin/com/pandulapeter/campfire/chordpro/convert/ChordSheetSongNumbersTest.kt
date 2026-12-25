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

class ChordSheetSongNumbersTest {
    private fun named(vararg titles: String) = titles.toList().let { list ->
        val lengths = ChordSheetSongNumbers.leading(list.indices.associateWith { list[it] })
        list.mapIndexed { index, title -> title.drop(lengths[index] ?: 0) }
    }

    @Test
    fun `a book’s number goes in any of its spellings with a song missing`() {
        assertEquals(
            listOf("Songs", "Alder", "Birch", "Cedar", "Elm", "Fir", "Ginkgo", "Hazel", "Ivy", "Juniper", "Larch", "Maple", "Rowan"),
            named("Songs", "001 - Alder", "002- Birch", "3) Cedar", "5. Elm", "6 | Fir", "7: Ginkgo", "8a. Hazel", "9 Ivy", "10. Juniper", "11. Larch", "12. Maple", "13. Rowan"),
        )
    }

    @Test
    fun `a lettered number goes on after the same one without its letter`() {
        assertEquals(listOf("Alder", "Birch", "Cedar", "Elm", "Fir"), named("1) Alder", "2) Birch", "2a) Cedar", "3) Elm", "4) Fir"))
    }

    @Test
    fun `a title starting with a number of its own keeps it`() {
        assertEquals(listOf("7 Years", "99 Balloons", "500 Miles"), named("7 Years", "99 Balloons", "500 Miles"))
        assertEquals(listOf("Alder", "Birch", "Cedar", "99 Balloons", "Elm", "Fir", "Ginkgo", "Hazel", "Ivy", "Juniper", "Larch", "Maple"), named("1. Alder", "2. Birch", "3. Cedar", "99 Balloons", "4. Elm", "5. Fir", "6. Ginkgo", "7. Hazel", "8. Ivy", "9. Juniper", "10. Larch", "11. Maple"))
    }

    @Test
    fun `a chain of numbers passes a lone number between and lines too near each other`() {
        val numbers = listOf(0 to 1, 10 to 2, 12 to 40, 20 to 3, 21 to 4, 30 to 5).map { (line, number) -> ChordSheetSongNumbers.Numbered(line, number, isStartedOver = false) }
        assertEquals(listOf(0, 1, 3, 4, 5), ChordSheetSongNumbers.longestChain(numbers, fewestLines = 4))
    }
}
