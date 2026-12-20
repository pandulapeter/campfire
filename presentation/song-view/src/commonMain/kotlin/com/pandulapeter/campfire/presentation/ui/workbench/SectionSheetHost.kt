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

import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.LocalPartJumps
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.sectionTitleOf
import com.pandulapeter.campfire.presentation.ui.chart.BackingSectionSheet
import com.pandulapeter.campfire.presentation.ui.chart.SectionTiming
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.pandulapeter.campfire.chordpro.grid.ChordProGridLengths
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.chordpro.grid.GridSection
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.visual.VisualPartPlayers
import kotlinx.coroutines.launch

/**
 * The sheet of the section at [openedSection] of [lane], moved where [onMoved] is given (by its caller, which has the
 * sheet follow it) as far as [canMove] lets it; on a song who the grid is for ([VisualPartPlayers], written at once on its
 * start line); its timing whatever the Backing tracks switch says, which the dock and the metronome read without the
 * backing too, and Show in the song only with the backing ([isBackingShown]). It offers no style, nor on the Backing
 * screen a meter: that draft plays the one style its Style part picks in the one time signature of its pill, a section
 * naming others keeping them as written, and a song's part picks its own style from the style chip on its head. Once Remove is pressed it shows the section as it was until it
 * has slid out, every control inert, as the bar's sheet does: the index then names the next section, or none. It is titled
 * as the section's head is ([sectionTitleOf] with [gridTitles]). A section whose chords were made half or twice as long
 * flashes on the page once the sheet those close has slid out
 * ([com.pandulapeter.campfire.presentation.ui.chart.PartJumps.flash]).
 */
@Composable
internal fun SectionSheetHost(
    lane: ChordLane,
    reading: BackingDraftReading,
    openedSection: Int?,
    gridTitles: Map<Int, String>,
    styles: BackingStyles,
    change: (merge: Any?, edit: ChordLane.(String) -> String) -> Unit,
    isSong: Boolean,
    isBackingShown: Boolean,
    onMoved: ((index: Int, offset: Int) -> Unit)?,
    canMove: (index: Int, offset: Int) -> Boolean,
    onDismiss: () -> Unit,
) {
    var removed by remember { mutableStateOf<Pair<Int, GridSection>?>(null) }
    var timeOpening by remember { mutableStateOf<Pair<Any, SectionTimeSignatureOpening>?>(null) }
    // The section's place among the lane's, which a length changed keeps however many lines it rewrites.
    var lengthChanged by remember { mutableStateOf<Int?>(null) }
    val jumps = LocalPartJumps.current
    val scope = rememberCoroutineScope()
    val index = removed?.first ?: openedSection ?: return
    val section = removed?.second ?: lane.sections.getOrNull(index) ?: return
    val isRemoved = removed != null
    val editMerged = { merge: Any?, action: ChordLane.(String) -> String -> if (!isRemoved) change(merge, action) }
    val edit = { action: ChordLane.(String) -> String -> editMerged(null, action) }
    val refusals = remember(reading.text, section.environment) {
        ChordProGridLengths.shorterRefusalOf(reading.text, section.environment) to ChordProGridLengths.longerRefusalOf(reading.text, section.environment)
    }
    BackingSectionSheet(
        title = sectionTitleOf(section, index, gridTitles[section.environment]),
        label = section.label,
        passes = section.passes,
        isShown = (!section.isHidden).takeIf { isSong && isBackingShown },
        timing = sectionTimingOf(reading, section.environment),
        canMoveUp = canMove(index, -1),
        canMoveDown = canMove(index, 1),
        canRemove = isRemoved || lane.sections.size > 1,
        shorterRefusal = refusals.first,
        longerRefusal = refusals.second,
        onLabelChanged = { label ->
            println("Backing section renamed")
            edit { current -> withLabel(current, index, label) }
        },
        // A run of typing into one section's name is one undo step, as a typed line is.
        onLabelTyped = { label -> editMerged(SectionNameEdit(section.environment)) { current -> withLabel(current, index, label) } },
        onPassesChanged = { passes ->
            println("Backing section played $passes times")
            edit { current -> withPasses(current, index, passes) }
        },
        onShownChanged = { isShown ->
            println(if (isShown) "Backing section shown in the song" else "Backing section hidden from the song")
            edit { current -> withShown(current, index, isShown) }
        },
        onTempoChanged = { bpm ->
            println(if (bpm == null) "Backing section tempo reset" else "Backing section tempo set")
            // A run of steps, taps, and typed values on one section's stepper is one undo step, as the song's tempo is.
            editMerged(SectionTempoEdit(section.environment)) { current -> withTempo(current, index, bpm) }
        },
        // The Backing screen's chart has one meter, picked on its own pill, as it plays one style: a section given another
        // could only ever play the automatic style there.
        onTimeSignatureChanged = if (isSong) {
            { timeSignature, sheet ->
                println("Backing section time signature set: $timeSignature")
                val opening = timeOpening?.takeIf { it.first === sheet }?.second ?: SectionTimeSignatureOpening(reading.text).also { timeOpening = sheet to it }
                editMerged(opening) { _ ->
                    opening.picked(index, timeSignature) { id -> styles.builtIns.value?.firstOrNull { it.first == id }?.second }
                }
            }
        } else {
            null
        },
        onShorter = {
            println("Backing section chords made half as long")
            edit { current -> ChordProGridLengths.withChordsShorter(current, section.environment) }
            if (!isRemoved) lengthChanged = index
        },
        onLonger = {
            println("Backing section chords made twice as long")
            edit { current -> ChordProGridLengths.withChordsLonger(current, section.environment) }
            if (!isRemoved) lengthChanged = index
        },
        onDuplicate = {
            println("Backing section duplicated")
            edit { current -> withSectionDuplicated(current, index) }
        },
        onMoved = if (onMoved == null) null else { offset ->
            println("Backing section moved")
            if (!isRemoved) onMoved(index, offset)
        },
        onRemove = {
            if (!isRemoved) {
                println("Backing section removed")
                edit { current -> withSectionRemoved(current, index) }
                removed = index to section
            }
        },
        onDismiss = {
            lengthChanged?.let { changed -> scope.launch { jumps?.flash(PartJump.Grid(changed)) } }
            lengthChanged = null
            removed = null
            onDismiss()
        },
        players = if (isSong) {
            {
                VisualPartPlayers(written = section.selector) { selector ->
                    if (!isRemoved) {
                        println("Backing section players set: ${selector ?: "any instrument"}")
                        edit { current -> ChordProGridSections.startLineOf(current, section.environment)?.let { ChordProConditionals.withSelectorOnLine(current, it, selector) } ?: current }
                    }
                }
            }
        } else {
            null
        },
    )
}

/** What a section's tempo edits merge by: its grid, so a run of them on one section is undone as one. */
private data class SectionTempoEdit(val environment: Int)

/** What merges the names typed into one section's field into one undo step. */
private data class SectionNameEdit(val environment: Int)

/** The tempo and time signature of the grid [environment] as its sheet shows them. */
private fun sectionTimingOf(reading: BackingDraftReading, environment: Int): SectionTiming {
    val timing = reading.sectionTimings.getOrNull(environment)
    return SectionTiming(
        bpm = reading.tempoOf(environment),
        timeSignature = reading.timeSignatureOf(environment),
        isOwnTempo = timing?.hasOwnTempo == true,
        isOwnTime = timing?.hasOwnTime == true,
        isOpening = timing?.isOpening != false,
    )
}
