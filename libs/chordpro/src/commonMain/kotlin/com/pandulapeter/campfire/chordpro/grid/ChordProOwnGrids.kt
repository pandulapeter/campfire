/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.ChordProParser

/**
 * Hidden grids written for lyric sections to be sung over, by Add backing ([ChordProAddedBacking]). A grid a section is sung over must be found by its name, so each is named as asked, made unique among the
 * song's grids ("Verse 2" where a grid is called "Verse" already), and written directly before the first of its
 * sections, every one of them sung over it.
 */
public object ChordProOwnGrids {

    /**
     * [text] with each of [grids] written hidden directly before the first of its sections, that section's start line or
     * the directive heading it, and every one of its sections ([LyricSection.section]) sung over it once, a style a
     * section's style line named kept. A grid of no section, or of no name, is not written.
     */
    public fun withOwnGrids(text: String, grids: List<OwnGrid>): String {
        val taken = ChordProSungSections.gridNamesOf(text).values.mapTo(mutableSetOf(), SungOverDirectives::nameKeyOf)
        val named = grids.filter { it.sections.isNotEmpty() }.mapNotNull { own ->
            val wanted = own.grid.label?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val name = uniqueNameOf(wanted, taken)
            taken += SungOverDirectives.nameKeyOf(name)
            own to name
        }
        if (named.isEmpty()) return text
        val sung = named.fold(text) { written, (own, name) ->
            own.sections.distinct().fold(written) { current, section ->
                val styleName = ChordProParser.readAsWritten(current).groups.getOrNull(section)?.styleName
                ChordProSungSections.withSungOver(current, section, name, styleName, times = null)
            }
        }
        // The grids go in from the last up, so that the lines of the sections above each stay where they were read.
        val groups = ChordProParser.readAsWritten(sung).groups
        return named.mapNotNull { (own, name) ->
            groups.getOrNull(own.sections.min())?.let { it.firstLine to own.grid.copy(label = name, isHidden = true) }
        }.sortedByDescending { it.first }.fold(sung) { written, (line, grid) -> ChordProGridSections.withChartInserted(written, line, listOf(grid)) }
    }

    /**
     * The sections Add backing plays over the grid it writes for [section]: the section itself, then every other one
     * with no backing ([LyricSection.isBacked] false) whose chords, line breaks aside, are the same; a recall follows its
     * chorus and is never one of them. Empty where [section] has no chord.
     */
    public fun sharingChordsWith(sections: List<LyricSection>, section: LyricSection): List<Int> {
        if (section.lines.isEmpty()) return emptyList()
        val chords = section.lines.flatten()
        val others = sections.filter { other ->
            !other.isRecall && other.section != section.section && !other.isBacked && other.lines.flatten() == chords
        }
        return (listOf(section.section) + others.map { it.section }).distinct()
    }

    /**
     * [wanted], or it numbered from 2 on, whichever is no name of [taken] (by [SungOverDirectives.nameKeyOf]) and is not reserved
     * ([SungOverDirectives.isReserved]: `none` is written `none 2`).
     */
    internal fun uniqueNameOf(wanted: String, taken: Set<String>): String {
        fun isTaken(name: String) = SungOverDirectives.isReserved(name) || SungOverDirectives.nameKeyOf(name) in taken
        if (!isTaken(wanted)) return wanted
        return generateSequence(2) { it + 1 }.map { "$wanted $it" }.first { !isTaken(it) }
    }
}

/** A hidden grid to be written ([ChordProOwnGrids.withOwnGrids]): its bars and name, and the sections sung over it. */
public data class OwnGrid(val grid: NewGridSection, val sections: List<Int>)
