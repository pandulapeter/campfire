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
import com.pandulapeter.campfire.presentation.ui.chart.SungSectionSheet
import com.pandulapeter.campfire.presentation.ui.chart.sungBackingOf
import com.pandulapeter.campfire.presentation.ui.chart.sungChoicesOf
import com.pandulapeter.campfire.presentation.ui.chart.sungPartLabelOf
import com.pandulapeter.campfire.presentation.ui.chart.sungPartTitleOf

/**
 * The sheet of the lyric section [opened] ([LyricSection.section]) on the editor's Backing chart, and its groove picker
 * ([SungGroovePicker]). Every pick is written into the draft's text as it is when the edit runs ([changeText]), the
 * section found again by its index there. Bars of its own writes a grid before the section, which then stands one place
 * further among the song's sections, so the sheet is moved along with it ([onOpened]); a dismissal is [onOpened] null.
 */
@Composable
internal fun SungSectionSheetHost(
    lane: ChordLane,
    reading: BackingDraftReading,
    songParts: SongChartParts,
    opened: Int?,
    grooves: BackingGrooves,
    session: BackingSession,
    changeText: (edit: (String) -> String) -> Unit,
    onOpened: (Int?) -> Unit,
) {
    var isPickingGroove by remember { mutableStateOf(false) }
    val lyric = opened?.let { section -> reading.lyricSections.firstOrNull { it.section == section && !it.isRecall } } ?: return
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
    SungSectionSheet(
        title = sungPartTitleOf(songParts, lyric.section),
        choices = remember(lyric, lane, reading) { sungChoicesOf(lyric, lane, reading.gridNames) },
        grid = backing.grid?.let { lane.sections[it].environment },
        times = backing.times,
        groove = backing.groove,
        canHaveOwnBars = lyric.lines.isNotEmpty(),
        onSungOver = { choice ->
            println("Backing part sung over: ${if (choice == null) "none" else if (choice.matchingTimes != null) "matching" else "other"}")
            changeText { current -> withSungOver(current, lyric, choice, backing.times) }
        },
        onTimesChanged = { times ->
            if (ordinal != null) {
                println("Backing part played $times times")
                changeText { current -> ChordProSungSections.withSungTimes(current, ordinal, times) }
            }
        },
        onGrooveClicked = { if (ordinal != null) isPickingGroove = true },
        onOwnBars = {
            val sections = ChordProOwnGrids.sharingChordsWith(reading.lyricSections, lyric)
            println("Backing part given bars of its own: ${sections.size} parts sung over them")
            val grid = ChordProChartFromChords.sectionOf(label, lyric.lines.map { line -> line.map { ChartChord(name = it, bars = 1) } })
            changeText { current -> ChordProOwnGrids.withOwnGrids(current, listOf(OwnGrid(grid, sections))) }
            onOpened(lyric.section + 1)
        },
        onDismiss = { onOpened(null) },
    )
}

/**
 * [text] with [lyric] sung over [choice], or over nothing where that is null; a grid its chords match played as many
 * times as the match needs, any other as many as it played before ([times]), the groove its directive named kept.
 */
private fun withSungOver(text: String, lyric: LyricSection, choice: SungChoice?, times: Int) =
    ChordProSungSections.withSungOver(text, lyric.section, choice?.name, lyric.sungOver?.groove, choice?.matchingTimes ?: times)
