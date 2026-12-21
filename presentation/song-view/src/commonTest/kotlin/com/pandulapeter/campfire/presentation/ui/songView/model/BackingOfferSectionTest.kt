/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BackingOfferSectionTest {

    private val labels = DefaultSectionLabels(
        verse = "Verse",
        chorus = "Chorus",
        bridge = "Bridge",
        tab = "Tab",
        grid = "Grid",
        intro = "Intro",
        preChorus = "Pre-chorus",
        solo = "Solo",
        outro = "Outro",
        abc = "ABC",
        lilyPond = "LilyPond",
        svg = "SVG",
    )
    private val verse = "{start_of_verse}\n[C]One [G]two\n{end_of_verse}\n"
    private val intro = "{start_of_grid: label=\"Intro\"}\n| C | G |\n{end_of_grid}\n\n"

    private fun model(text: String, offersBacking: Boolean = true, shouldShowChords: Boolean = true, showsTiming: Boolean = true) = prepareSongLyrics(
        song = ChordProParser.parse(text),
        shouldShowChords = shouldShowChords,
        labels = labels,
        showsTiming = showsTiming,
        backingText = text,
        offersBacking = offersBacking,
    )

    private fun offerOf(text: String, offersBacking: Boolean = true, shouldShowChords: Boolean = true) =
        model(text, offersBacking, shouldShowChords).sections.filterIsInstance<RenderSection.BackingOffer>()

    @Test
    fun `a song with chords and no backing opens with the card`() {
        val sections = model("{title: Song}\n$verse").sections

        assertEquals(RenderSection.BackingOffer(isPartial = false), sections.first())
        assertEquals(1, sections.count { it is RenderSection.BackingOffer })
    }

    @Test
    fun `a song whose backing leaves a section out opens with the card saying so`() {
        assertEquals(listOf(RenderSection.BackingOffer(isPartial = true)), offerOf("{title: Song}\n$intro$verse"))
    }

    @Test
    fun `a song with nothing to add opens with no card`() {
        assertTrue(offerOf("{title: Song}\n{start_of_verse}\nNo chords here\n{end_of_verse}\n").isEmpty())
        assertTrue(offerOf("{title: Song}\n$intro").isEmpty())
        assertTrue(offerOf("{title: Song}\n$intro{start_of_verse}\n{x_campfire_over: Intro}\n[C]One [G]two\n{end_of_verse}\n").isEmpty())
    }

    @Test
    fun `no card where the screen offers none or the chords are hidden`() {
        assertTrue(offerOf("{title: Song}\n$verse", offersBacking = false).isEmpty())
        assertTrue(offerOf("{title: Song}\n$verse", shouldShowChords = false).isEmpty())
    }

    @Test
    fun `a change of tempo joined over is still in force from its own section under the card`() {
        val text = "{title: Song}\n{tempo: 100}\n$verse\n{tempo: 140}\n{start_of_chorus}\n[F]Three [G]four\n{end_of_chorus}\n"
        val offered = model(text, showsTiming = false)
        val plain = model(text, offersBacking = false, showsTiming = false)

        assertEquals(1, plain.joinedTimings.size)
        assertEquals(plain.joinedTimings.map { it.section + 1 }, offered.joinedTimings.map { it.section })
        assertIs<RenderSection.Lines>(offered.sections[offered.joinedTimings.single().section])
        assertEquals(plain.sections, offered.sections.drop(1))
    }
}
