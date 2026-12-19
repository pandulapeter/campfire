/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.backing.SungHeard
import com.pandulapeter.campfire.presentation.ui.backing.SungWordPlace
import com.pandulapeter.campfire.presentation.ui.backing.songGridBackingOf
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A whole song walked from its first bar to its last, a twelfth of a bar at a time, as the page follows it: what is
 * dimmed of each line sung (the words before the place reached, the line once played, its section once played) never
 * comes back while the song plays on.
 */
class SungPlayedWalkTest {

    private val labels = DefaultSectionLabels(
        verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", intro = "Intro", preChorus = "Pre-chorus",
        solo = "Solo", outro = "Outro", abc = "ABC", lilyPond = "LilyPond", svg = "SVG",
    )

    // Lines ending in a chord with no word after it, a line of one chord, and a last chord held over two bars.
    private val text = listOf(
        "{time: 3/4}",
        "{start_of_grid: Verse}", "{x_campfire_hidden}",
        "| C  | C  | C | C  |", "| G7 | G7 | C | C7 |", "| F  | F  | C | C  |", "| F  | F  | C | C  |", "| G7 | G7 | C | Am |", "| C  | G7 | C | C  |",
        "{end_of_grid}", "",
        "{start_of_verse: Stille Nacht}", "{x_campfire_over: Verse}",
        "[C]Stille Nacht, heilige Nacht,", "[G7]Alles schläft, [C]einsam wacht [C7]", "[F]Nur das traute, hoch[C]heilige Paar.",
        "[F]Holder Knabe im [C]lockigen Haar,", "[G7]Schlaf in himmlischer [C]Ruh, [Am]", "[C]Schlaf in [G7]himmlischer [C]Ruh.",
        "{end_of_verse}", "",
        "{start_of_verse: Verse 1}", "{x_campfire_over: Verse}",
        "[C]Silent night, holy night,", "[G7]All is calm, [C]all is bright [C7]", "[F]Round yon Virgin [C]Mother and Child.",
        "[F]Holy Infant, so [C]tender and mild,", "[G7]Sleep in heavenly [C]peace, [Am]", "[C]Sleep in [G7]heavenly [C]peace.",
        "{end_of_verse}",
    ).joinToString("\n")
    private val song = ChordProParser.parse(text)
    private val grids = songGridBackingOf(song, text, builtIns = null, tabs = null)!!
    private val sections = prepareSongLyrics(song, shouldShowChords = true, labels = labels).sections
    private val order = SongPlayOrder(sections, grids.heard)

    /** Each line sung, where it is drawn, with the length of its words. */
    private val lines: Map<PlayedPart.Sung, Int> = buildMap {
        sections.forEachIndexed { index, section ->
            (section as? RenderSection.Lines)?.sectionItems?.forEach { item ->
                val line = item as? SectionItem.Line ?: return@forEach
                val sung = line.sung ?: return@forEach
                put(PlayedPart.Sung(index, sung), (line.line as ChordProLine.Lyrics).text.length)
            }
        }
    }

    /** How many characters of each line are dimmed at each step of the song, in order. */
    private fun walk(): List<Map<PlayedPart.Sung, Int>> {
        val places = mutableMapOf<PlayedPart.Sung, SungWordPlace?>()
        return grids.heard.indices.flatMap { at ->
            (0 until STEPS).map { step ->
                val heard = grids.sungHeardAt(grids.heard[at], fraction = step.toDouble() / STEPS, tabAlone = null)
                lines.mapValues { (line, length) ->
                    places[line] = sungPlaceOn(line, order, heard, places[line])
                    val isPlayed = line.isDimmed(order, at, heard) || PlayedPart.Section(line.section).isDimmed(order, at, heard)
                    if (isPlayed) length else places[line]?.position?.coerceAtMost(length) ?: 0
                }
            }
        }
    }

    @Test
    fun `every line of both verses is sung over the grid`() {
        assertEquals(12, lines.size)
        assertEquals(48, grids.heard.count { it.sung != null })
    }

    @Test
    fun `nothing dimmed of a line comes back while the song plays on`() {
        val steps = walk()
        lines.keys.forEach { line ->
            steps.zipWithNext().forEachIndexed { index, (before, after) ->
                assertTrue(after.getValue(line) >= before.getValue(line), "$line went from ${before.getValue(line)} to ${after.getValue(line)} at step ${index + 1}")
            }
        }
    }

    @Test
    fun `the words before each chord of a line are dimmed while that chord is heard`() {
        val steps = walk()
        lines.forEach { (line, length) ->
            val chords = (sections[line.section] as RenderSection.Lines).sectionItems.filterIsInstance<SectionItem.Line>()
                .first { it.sung == line.line }.let { it.line as ChordProLine.Lyrics }.chords.map { it.position }.filter { it > 0 }
            chords.forEach { position -> assertTrue(steps.any { it.getValue(line) == position.coerceAtMost(length) }, "$line never dimmed to $position") }
        }
    }

    @Test
    fun `every line is dimmed whole by the end`() {
        val last = walk().last()
        // The song's last line is still the one heard at its last step.
        assertEquals(1, lines.count { (line, length) -> last.getValue(line) < length })
    }

    @Test
    fun `a silence the grid holds on a line keeps the place reached there and no other line’s`() {
        val line = lines.keys.first { it.line.line == 1 }
        val reached = SungWordPlace(line = 1, chord = 1, position = 14)
        val silence = SungHeard(sung = line.line.ordinal, occurrence = 0, line = 1, chord = null)
        assertEquals(reached, sungPlaceOn(line, order, silence, current = reached))
        assertEquals(null, sungPlaceOn(lines.keys.first { it.line.line == 2 }, order, silence, current = reached))
        assertEquals(null, sungPlaceOn(line, order, heard = null, current = reached))
    }

    private companion object {
        const val STEPS = 12
    }
}
