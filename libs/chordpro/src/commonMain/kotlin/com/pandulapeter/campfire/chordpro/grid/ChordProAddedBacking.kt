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
 * Add backing: a lyric section that holds chords and plays nothing given bars to be played over, in one write. A grid
 * the song already holds whose bars its chords match is used as it is; else a hidden grid of its chords
 * ([ChordProChartFromChords.sectionOf], the one default) is written before the first section to use it, and every other
 * section of the same chords that plays nothing is played over it too, so that one write backs all the verses. Only
 * `{x_campfire_over}` lines are written, never a style line: the song's style plays it. A section that says `none`
 * keeps saying it, unless it is the one asked for. A recall plays what its chorus plays, so it is never one of them.
 */
public object ChordProAddedBacking {

    /**
     * [text] with the lyric section [section] ([LyricSection.section]) given backing, a new grid labelled [label] (or the
     * label numbered, [ChordProOwnGrids]) of bars of [beatsPerBar] beats where no grid matches it, or why not.
     */
    public fun withBackingAdded(text: String, section: Int, label: String, beatsPerBar: Int): BackingAddition {
        val sections = ChordProSungSections.sectionsOf(text, SectionMatches.SUGGESTIONS)
        val lyric = sections.firstOrNull { it.section == section && !it.isRecall } ?: return BackingAddition.Refused(BackingAddition.Reason.NOT_A_LYRIC_SECTION)
        if (lyric.lines.isEmpty()) return BackingAddition.Refused(BackingAddition.Reason.NO_CHORDS)
        if (lyric.isBacked) return BackingAddition.Refused(BackingAddition.Reason.ALREADY_BACKED)
        val names = ChordProSungSections.gridNamesOf(text)
        lyric.matchingGrids.firstOrNull { it.environment in names }?.let { match ->
            return sungOver(ChordProGridFolds.withFoldFor(text, section, match.environment), section, names.getValue(match.environment), times = null)
        }
        val sung = ChordProOwnGrids.sharingChordsWith(sections, lyric).filter { index -> index == section || sections.none { it.section == index && it.isNone } }
        val grid = ChordProChartFromChords.sectionOf(label, lyric.lines, beatsPerBar)
        val written = labelsOf(label).firstNotNullOfOrNull { candidate ->
            ChordProOwnGrids.withOwnGrids(text, listOf(OwnGrid(grid.copy(label = candidate), sung))).takeUnless { capturesOthers(sections, it, sung) }
        } ?: return BackingAddition.Refused(BackingAddition.Reason.NO_FREE_NAME)
        return BackingAddition.Written(written, newGrids = 1, parts = sung.size)
    }

    /**
     * [text] with the lyric section [section] given the bars of the grid at [environment] rather than new ones, picked
     * among those its chords match ([LyricSection.matchingGrids]: no `times` written, the chords implying it) or come
     * close to ([LyricSection.similarGrids]: as many passes as come closest, none written where one), or why not. Only
     * that section: the others of its chords are its own to decide.
     */
    public fun withBarsOf(text: String, section: Int, environment: Int): BackingAddition {
        val lyric = ChordProSungSections.sectionsOf(text).firstOrNull { it.section == section && !it.isRecall }
            ?: return BackingAddition.Refused(BackingAddition.Reason.NOT_A_LYRIC_SECTION)
        if (lyric.isBacked) return BackingAddition.Refused(BackingAddition.Reason.ALREADY_BACKED)
        val times = when {
            lyric.matchingGrids.any { it.environment == environment } -> null
            else -> lyric.similarGrids.firstOrNull { it.environment == environment }?.times ?: return BackingAddition.Refused(BackingAddition.Reason.NOT_OFFERED)
        }
        val name = ChordProSungSections.gridNamesOf(text)[environment] ?: return BackingAddition.Refused(BackingAddition.Reason.NOT_OFFERED)
        return sungOver(ChordProGridFolds.withFoldFor(text, section, environment), section, name, times = times?.takeIf { it > 1 })
    }

    /** [text] with [section] played over the grid [name] finds, [times] passes, the style it names kept: one part, no grid. */
    private fun sungOver(text: String, section: Int, name: String, times: Int?): BackingAddition.Written {
        val styleName = ChordProParser.readAsWritten(text).groups.getOrNull(section)?.styleName
        return BackingAddition.Written(ChordProSungSections.withSungOver(text, section, name, styleName, times), newGrids = 0, parts = 1)
    }

    /**
     * [text] with every lyric section that holds chords, plays nothing (no grid, tab, or tune), and does not say `none` given backing as
     * [withBackingAdded] gives it, in the order they are sung, each labelled by [labelOf] its place among the song's
     * lyric sections that are no recall (which no grid written moves, as a grid is no lyric section). The song is read
     * once for as many of them as can be written together ([AddedBackingRound]), never once for each.
     */
    public fun withBackingAddedEverywhere(text: String, labelOf: (place: Int) -> String, beatsPerBar: Int): BackingAddition {
        var written = text
        var newGrids = 0
        var parts = 0
        while (true) {
            val round = AddedBackingRound(written).written(labelOf, beatsPerBar)
            written = round.text
            newGrids += round.newGrids
            parts += round.parts
            val place = round.next ?: break
            val section = ChordProSungSections.sectionsOf(written, SectionMatches.NONE).filterNot { it.isRecall }[place].section
            val added = withBackingAdded(written, section, labelOf(place), beatsPerBar) as? BackingAddition.Written ?: break
            if (added.text == written) break
            written = added.text
            newGrids += added.newGrids
            parts += added.parts
        }
        return if (parts == 0) BackingAddition.Refused(BackingAddition.Reason.NOTHING_TO_BACK) else BackingAddition.Written(written, newGrids, parts)
    }

    /** [label], then it numbered: a name the song's grids already answer to is numbered by [ChordProOwnGrids] too. */
    internal fun labelsOf(label: String) = sequenceOf(label) + (2..MAX_LABEL_NUMBER).asSequence().map { "$label $it" }

    /**
     * Whether a section of [before] other than [sung] that played nothing plays something in [after]: bound by its label
     * or kind's name to the grid just written ([SungOver.isImplicit]), which nobody asked for. A grid is no lyric section,
     * so the lyric sections keep their order and count.
     */
    private fun capturesOthers(before: List<LyricSection>, after: String, sung: List<Int>): Boolean {
        val shifted = ChordProSungSections.sectionsOf(after, SectionMatches.NONE)
        return before.zip(shifted).any { (was, now) -> !was.isRecall && was.section !in sung && !was.isBacked && now.grid != null }
    }

    /** How far a label is numbered before giving up; a song never holds that many grids of one name. */
    private const val MAX_LABEL_NUMBER = 64
}
