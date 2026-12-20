/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.chordpro.grid.BackingAddition
import com.pandulapeter.campfire.chordpro.grid.ChordProAddedBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading

/**
 * [text] with the lyric section [section] given backing (`ChordProAddedBacking`: a grid matching its chords, else a
 * hidden grid of them labelled [label], played by every section of its chords that plays nothing), its bars counted in
 * the meter in force at the section, which a grid sung over is heard in; [text] itself where nothing was written. The
 * Visual pane's Add backing chip and a part's sheet alike.
 */
internal fun withBackingAdded(text: String, section: Int, label: String): String =
    writtenOf(text, ChordProAddedBacking.withBackingAdded(text, section, label, sectionBeatsPerBarOf(text, section)), everywhere = false)

/**
 * [text] with the lyric section [section] played over new bars of its own chords (`ChordProAddedBacking.withNewBars`: a
 * hidden grid labelled [label], for that section alone, whatever it plays now), its bars counted as [withBackingAdded]
 * counts them; [text] itself where nothing was written. A part's sheet's New bars.
 */
internal fun withNewBars(text: String, section: Int, label: String): String =
    when (val addition = ChordProAddedBacking.withNewBars(text, section, label, sectionBeatsPerBarOf(text, section))) {
        is BackingAddition.Written -> addition.text.also { println("Visual backing added: new bars for a part") }
        is BackingAddition.Refused -> text.also { println("Visual backing not added: ${addition.reason.breadcrumb}") }
    }

/** The beats of a bar the chords of the lyric section [section] of [text] are counted in: the meter in force at it. */
private fun sectionBeatsPerBarOf(text: String, section: Int): Int {
    val reading = BackingDraftReading(text)
    val block = reading.blocks.indexOfFirst { it.section == section }
    return chartBeatsPerBarOf(timeSignatureOf(reading.blockTimings.getOrNull(block)?.time) ?: reading.timeSignature)
}

/**
 * The draft with the lyric section [section] given backing ([withBackingAdded], labelled [label]), one undo step of the
 * editor's field: how many blocks were written before it, which a grid written for it adds and none other does (a grid
 * goes before the first section to use it, and the part asked for is one of them), so that the caller can find the part
 * at its new place.
 */
internal fun LaneEdits.backingAdded(section: Int, label: String): Int {
    var inserted = 0
    changeText { current ->
        withBackingAdded(current, section, label).also { written ->
            inserted = ChordProSongBlocks.blocksOf(written).size - ChordProSongBlocks.blocksOf(current).size
        }
    }
    return inserted
}

/**
 * The draft with the lyric section [section] played over new bars of its own chords ([withNewBars], labelled [label]), one
 * undo step of the editor's field: how many blocks were written before it, as [backingAdded] answers.
 */
internal fun LaneEdits.newBarsAdded(section: Int, label: String): Int {
    var inserted = 0
    changeText { current ->
        withNewBars(current, section, label).also { written ->
            inserted = ChordProSongBlocks.blocksOf(written).size - ChordProSongBlocks.blocksOf(current).size
        }
    }
    return inserted
}

/**
 * The draft with the lyric section [section] played over the bars of the grid at [environment], which its chords match or
 * come close to (`ChordProAddedBacking.withBarsOf`), one undo step of the editor's field; nothing is written before it,
 * so the part stays where it stands.
 */
internal fun LaneEdits.barsTaken(section: Int, environment: Int) {
    changeText { current ->
        when (val addition = ChordProAddedBacking.withBarsOf(current, section, environment)) {
            is BackingAddition.Written -> addition.text.also { println("Visual backing added: bars the song holds") }
            is BackingAddition.Refused -> current.also { println("Visual backing not added: ${addition.reason.breadcrumb}") }
        }
    }
}

/**
 * [text] with every lyric section holding chords that plays nothing given backing as [withBackingAdded] gives it, each
 * grid written labelled by [labels] the section's place among the lyric sections that are no recall; [text] itself where
 * nothing was written. The editor's Add backing to every section, its bars counted in the song's meter, since one grid may
 * serve sections of several.
 */
fun withBackingAddedEverywhere(text: String, labels: List<String>): String {
    val beatsPerBar = chartBeatsPerBarOf(BackingDraftReading(text).timeSignature)
    val addition = ChordProAddedBacking.withBackingAddedEverywhere(text, labelOf = { labels.getOrNull(it) ?: labels.lastOrNull().orEmpty() }, beatsPerBar)
    return writtenOf(text, addition, everywhere = true)
}

/**
 * The beats a chart's chord lengths are counted in for a bar of [timeSignature]: its beats, but a compound meter's
 * groups of three (6/8 is two beats, 12/8 four), so that half a bar of 6/8 is a dotted quarter, never three eighths of
 * the six counted alone.
 */
internal fun chartBeatsPerBarOf(timeSignature: TimeSignature) = if (timeSignature.isCompound) timeSignature.beats / 3 else timeSignature.beats

/** The text [addition] wrote, else [text], its breadcrumb left either way. */
private fun writtenOf(text: String, addition: BackingAddition, everywhere: Boolean): String {
    val scope = if (everywhere) " to every section" else ""
    return when (addition) {
        is BackingAddition.Written -> {
            val bars = if (addition.newGrids == 0) "shared bars" else if (everywhere) "${addition.newGrids} new bars" else "new bars"
            println("Visual backing added$scope: $bars, ${addition.parts} parts")
            addition.text
        }
        is BackingAddition.Refused -> {
            println("Visual backing not added$scope: ${addition.reason.breadcrumb}")
            text
        }
    }
}
