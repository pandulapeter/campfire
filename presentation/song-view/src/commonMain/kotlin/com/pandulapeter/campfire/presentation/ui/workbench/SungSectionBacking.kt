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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.chordpro.grid.ChordProGridFolds
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.grid.LyricSection
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.SungChoice
import com.pandulapeter.campfire.presentation.ui.chart.SungSectionContent
import com.pandulapeter.campfire.presentation.ui.chart.sungBackingOf
import com.pandulapeter.campfire.presentation.ui.chart.sungChoicesOf
import com.pandulapeter.campfire.presentation.ui.chart.sungPartLabelOf
import com.pandulapeter.campfire.presentation.ui.chart.sungTabChoicesOf
import com.pandulapeter.campfire.presentation.ui.chart.sungTuneChoicesOf

/**
 * What plays under the lyric section [lyric] on its Visual sheet ([SungSectionContent]), its style picked from the
 * style chip on its head. Every pick is written into the draft's text as
 * it is when the edit runs ([changeText]), the section found again by its index there. Add backing, where it plays
 * nothing, is the head's chip's ([addBacking], answering how many parts it wrote before the section, which then stands
 * that much further on, so the sheet is moved along with it, [onMoved]); New bars, where it plays something, gives it
 * bars of its own chords the same way ([addNewBars]).
 */
@Composable
internal fun SungSectionBacking(
    lane: ChordLane,
    reading: BackingDraftReading,
    songParts: SongChartParts,
    lyric: LyricSection,
    changeText: (edit: (String) -> String) -> Unit,
    addBacking: (section: Int, label: String) -> Int,
    addNewBars: (section: Int, label: String) -> Int,
    onMoved: (by: Int) -> Unit,
) {
    val backing = sungBackingOf(lyric, lane, reading.tuneNames)
    val ordinal = backing.ordinal
    val label = sungPartLabelOf(songParts.namedPartOf(lyric.section))
    SungSectionContent(
        choices = remember(lyric, lane, reading, songParts) {
            val matched = reading.matchedSectionOf(lyric)
            sungChoicesOf(matched, lane, reading.gridNames, songParts.gridTitles) + sungTabChoicesOf(matched, reading.tabNames) +
                sungTuneChoicesOf(reading.tuneNames)
        },
        sungOver = backing.targetOn(lane),
        times = backing.times,
        writtenTimes = backing.writtenTimes,
        hasChords = lyric.lines.isNotEmpty(),
        name = label,
        onSungOver = { choice ->
            println("Backing part sung over: ${if (choice == null) "none" else if (choice.isTune) "tune" else if (choice.matchingTimes != null) "matching" else "other"}")
            changeText { current -> withSungOver(current, lyric, choice, backing.writtenTimes) }
        },
        onTimesChanged = { times ->
            if (ordinal != null) {
                println("Backing part played ${times ?: "automatic"} times")
                changeText { current -> ChordProSungSections.withSungTimes(current, ordinal, times) }
            }
        },
        onBackingAdded = { named -> addBacking(lyric.section, named).takeIf { it != 0 }?.let(onMoved) },
        onNewBars = { named -> addNewBars(lyric.section, named).takeIf { it != 0 }?.let(onMoved) },
    )
}

/**
 * [text] with [lyric] sung over [choice], or over nothing where that is null ([ChordProSungSections.withoutBacking], which
 * writes `none` where a hidden grid's label would bind it otherwise); a grid its chords match written with no `times`, so
 * it plays as many passes as the match needs, one they come close to, for a part playing nothing yet, with the passes
 * coming closest, any other with the `times` its directive wrote ([times], none where null), the style its directive
 * named kept.
 */
private fun withSungOver(text: String, lyric: LyricSection, choice: SungChoice?, times: Int?) = if (choice == null) {
    ChordProSungSections.withoutBacking(text, lyric.section)
} else {
    val written = when {
        choice.matchingTimes != null -> null
        choice.closestTimes != null && lyric.grid == null -> choice.closestTimes.takeIf { it > 1 }
        else -> times
    }
    // A tab or a tune is never folded: its repeats are read from its own signs.
    val folded = if (choice.isTab || choice.isTune) text else ChordProGridFolds.withFoldFor(text, lyric.section, choice.environment)
    ChordProSungSections.withSungOver(folded, lyric.section, choice.name, lyric.sungOver?.styleName, written)
}
