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
     * label numbered) of bars of [beatsPerBar] beats where no grid matches it, or why not.
     */
    public fun withBackingAdded(text: String, section: Int, label: String, beatsPerBar: Int): BackingAddition {
        val plan = BackingPlan(text)
        val place = plan.sections.indexOfFirst { it.section == section }
        return when {
            place < 0 -> BackingAddition.Refused(BackingAddition.Reason.NOT_A_LYRIC_SECTION)
            plan.sections[place].lines.isEmpty() -> BackingAddition.Refused(BackingAddition.Reason.NO_CHORDS)
            plan.isBacked(place) -> BackingAddition.Refused(BackingAddition.Reason.ALREADY_BACKED)
            else -> written(plan, listOf(place), { label }, beatsPerBar) ?: BackingAddition.Refused(BackingAddition.Reason.NO_FREE_NAME)
        }
    }

    /**
     * [text] with the lyric section [section] played over new bars of its own chords, a hidden grid labelled [label] (or the
     * label numbered) of bars of [beatsPerBar] beats written before it, whatever it plays now and whichever grid already
     * matches it, or why not: New bars, for that section alone, the style its directive names kept, the grid, tab, or tune
     * it played kept in the song, and its `times` dropped, since the new bars are its chords once through.
     */
    public fun withNewBars(text: String, section: Int, label: String, beatsPerBar: Int): BackingAddition {
        val plan = BackingPlan(text)
        val place = plan.sections.indexOfFirst { it.section == section }
        return when {
            place < 0 -> BackingAddition.Refused(BackingAddition.Reason.NOT_A_LYRIC_SECTION)
            plan.sections[place].lines.isEmpty() -> BackingAddition.Refused(BackingAddition.Reason.NO_CHORDS)
            !plan.giveNew(place, label, beatsPerBar) -> BackingAddition.Refused(BackingAddition.Reason.NO_FREE_NAME)
            else -> BackingAddition.Written(plan.applied(), newGrids = 1, parts = 1)
        }
    }

    /**
     * [text] with every lyric section that holds chords, plays nothing (no grid, tab, or tune), and does not say `none` given backing as
     * [withBackingAdded] gives it, in the order they are sung, each labelled by [labelOf] its place among the song's
     * lyric sections that are no recall (which no grid written moves, as a grid is no lyric section).
     */
    public fun withBackingAddedEverywhere(text: String, labelOf: (place: Int) -> String, beatsPerBar: Int): BackingAddition {
        val plan = BackingPlan(text)
        return written(plan, plan.sections.indices.filter(plan::isWaiting), labelOf, beatsPerBar) ?: BackingAddition.Refused(BackingAddition.Reason.NOTHING_TO_BACK)
    }

    /**
     * Whether [withBackingAddedEverywhere] has a section of [text] to give backing to: a lyric section that holds chords,
     * plays nothing, and does not say `none`. What song details offers a backing by, for a song with none as for one whose
     * backing leaves sections out.
     */
    public fun isAnySectionWaiting(text: String): Boolean = BackingPlan(text).let { plan -> plan.sections.indices.any(plan::isWaiting) }

    /** What giving each of [places] its backing writes, one sung over the grid of a section before it passed over; null where none was given any. */
    private fun written(start: BackingPlan, places: List<Int>, labelOf: (place: Int) -> String, beatsPerBar: Int): BackingAddition.Written? {
        var plan = start
        var newGrids = 0
        var parts = 0
        places.forEach { place ->
            if (plan.isBacked(place)) return@forEach
            if (plan.isFoldNeeded(place)) {
                newGrids += plan.newGridCount
                parts += plan.partCount
                plan = plan.foldedFor(place)
            }
            plan.give(place, labelOf(place), beatsPerBar)
        }
        parts += plan.partCount
        return if (parts == 0) null else BackingAddition.Written(plan.applied(), newGrids + plan.newGridCount, parts)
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
}
