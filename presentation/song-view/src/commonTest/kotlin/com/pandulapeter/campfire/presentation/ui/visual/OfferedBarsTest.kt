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

import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.ui.chart.OfferedBars
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf
import kotlin.test.Test
import kotlin.test.assertEquals

class OfferedBarsTest {

    /** House of the Rising Sun's shape: an intro a few chords off the verse, a solo of the verse's bars, then a verse. */
    private val song = listOf(
        "{title: Song}",
        "",
        "{start_of_intro: Intro}",
        "{start_of_grid}",
        "| Am | C  | D  | F  |",
        "| Am | E7 | Am | E7 |",
        "{end_of_grid}",
        "{end_of_intro}",
        "",
        "{start_of_solo: Organ solo}",
        "{start_of_grid}",
        "|: Am | C  | D  | F   |",
        "|  Am | C  | E7 | E7  |",
        "|  Am | C  | D  | F   |",
        "|  Am | E7 | Am | Am :| x2",
        "{end_of_grid}",
        "{end_of_solo}",
        "",
        "{start_of_verse: Verse}",
        "There [Am]is a [C]house in [D]New Or[F]leans",
        "You [Am]call the [C]Rising [E7]Sun",
        "It's [Am]been the [C]ruin of [D]many a poor [F]soul",
        "And [Am]me, oh [E7]God, I'm [Am]one",
        "{end_of_verse}",
    ).joinToString("\n", postfix = "\n")

    @Test
    fun `the bars the part’s chords match are offered before an intro they come close to`() {
        val verse = ChordProSungSections.sectionsOf(song).single()
        val offered = offeredBarsOf(verse, chordLaneOf(song)!!, ChordProSungSections.gridNamesOf(song), emptyMap())
        assertEquals(listOf(OfferedBars(1, "Organ solo", differences = null), OfferedBars(0, "Intro", differences = 3)), offered)
    }

    @Test
    fun `bars no name finds are not offered`() {
        val verse = ChordProSungSections.sectionsOf(song).single()
        assertEquals(emptyList(), offeredBarsOf(verse, chordLaneOf(song)!!, names = emptyMap(), gridTitles = emptyMap()))
    }
}
