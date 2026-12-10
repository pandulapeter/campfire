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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.chordpro.grid.ChartChord
import com.pandulapeter.campfire.chordpro.grid.ChordProChartFromChords
import com.pandulapeter.campfire.chordpro.grid.ChordProOwnGrids
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.grid.LyricSection
import com.pandulapeter.campfire.chordpro.grid.OwnGrid
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.SungChoice
import com.pandulapeter.campfire.presentation.ui.chart.SungSectionContent
import com.pandulapeter.campfire.presentation.ui.chart.sungBackingOf
import com.pandulapeter.campfire.presentation.ui.chart.sungChoicesOf
import com.pandulapeter.campfire.presentation.ui.chart.sungPartLabelOf

/**
 * What plays under the lyric section [lyric] on its Visual sheet ([SungSectionContent]), and its groove picker
 * ([SungGroovePicker]). Every pick is written into the draft's text as it is when the edit runs ([changeText]), the
 * section found again by its index there. Bars of its own writes a grid before the section, which then stands one part
 * further on, so the sheet is moved along with it ([onOwnBars]).
 */
@Composable
internal fun SungSectionBacking(
    lane: ChordLane,
    reading: BackingDraftReading,
    songParts: SongChartParts,
    lyric: LyricSection,
    grooves: BackingGrooves,
    session: BackingSession,
    changeText: (edit: (String) -> String) -> Unit,
    onOwnBars: () -> Unit,
) {
    var isPickingGroove by remember { mutableStateOf(false) }
    val backing = sungBackingOf(lyric, lane)
    val ordinal = backing.ordinal
    if (isPickingGroove && ordinal != null) {
        SungGroovePicker(
            ordinal = ordinal,
            groove = backing.groove,
            timeSignature = reading.timeSignatureOf(lyric.grid),
            reading = reading,
            grooves = grooves,
            session = session,
            onDismiss = { isPickingGroove = false },
        )
    }
    val label = sungPartLabelOf(songParts, lyric.section)
    SungSectionContent(
        choices = remember(lyric, lane, reading, songParts) { sungChoicesOf(lyric, lane, reading.gridNames, songParts.gridTitles) },
        grid = backing.grid?.let { lane.sections[it].environment },
        times = backing.times,
        writtenTimes = backing.writtenTimes,
        groove = backing.groove,
        canHaveOwnBars = lyric.lines.isNotEmpty(),
        onSungOver = { choice ->
            println("Backing part sung over: ${if (choice == null) "none" else if (choice.matchingTimes != null) "matching" else "other"}")
            changeText { current -> withSungOver(current, lyric, choice, backing.writtenTimes) }
        },
        onTimesChanged = { times ->
            if (ordinal != null) {
                println("Backing part played ${times ?: "automatic"} times")
                changeText { current -> ChordProSungSections.withSungTimes(current, ordinal, times) }
            }
        },
        onGrooveClicked = { if (ordinal != null) isPickingGroove = true },
        onOwnBars = {
            val sections = ChordProOwnGrids.sharingChordsWith(reading.lyricSections, lyric)
            println("Backing part given bars of its own: ${sections.size} parts sung over them")
            val grid = ChordProChartFromChords.sectionOf(label, lyric.lines.map { line -> line.map { ChartChord(name = it, beats = 1) } }, beatsPerBar = 1)
            changeText { current -> ChordProOwnGrids.withOwnGrids(current, listOf(OwnGrid(grid, sections))) }
            onOwnBars()
        },
    )
}

/**
 * [text] with [lyric] sung over [choice], or over nothing where that is null ([ChordProSungSections.withoutBacking], which
 * writes `none` where a hidden grid's label would bind it otherwise); a grid its chords match written with no `times`, so
 * it plays as many passes as the match needs, any other with the `times` its directive wrote ([times], none where null),
 * the groove its directive named kept.
 */
private fun withSungOver(text: String, lyric: LyricSection, choice: SungChoice?, times: Int?) = if (choice == null) {
    ChordProSungSections.withoutBacking(text, lyric.section)
} else {
    ChordProSungSections.withSungOver(text, lyric.section, choice.name, lyric.sungOver?.groove, if (choice.matchingTimes != null) null else times)
}
