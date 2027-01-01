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

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import com.pandulapeter.campfire.presentation.ui.visual.LyricChordPlace
import com.pandulapeter.campfire.presentation.ui.visual.PickedChordPlace
import kotlinx.coroutines.flow.collectLatest

/**
 * The sheets of the Visual pane that name what they edit by its place in the text: a part's ([part], its block), a
 * note's ([note]), a change's ([change], its written line), a picture's ([picture], its `{image}` line), and a lyric chord's ([chord]), with where the chord sheet's top stands on the screen ([chordSheetTop]) for the line it is
 * open on to stay above it ([pickedPlace]), and how much of the window's bottom it covers ([chordSheetCovered], in
 * pixels, 0 while it is closed), which the pane makes room for under its content.
 */
@Stable
internal class OpenedLyricSheets {
    var part by mutableStateOf<Int?>(null)
    var note by mutableStateOf<OpenedNote?>(null)
    var change by mutableStateOf<Int?>(null)
    var picture by mutableStateOf<Int?>(null)
    var chord by mutableStateOf<LyricChordPlace?>(null)
        private set

    /** Whether any of the sheets is open, each at a place on the page that is to be there as it closes. */
    val isAnyOpen get() = part != null || note != null || change != null || picture != null || chord != null

    /** Whether [chord] was removed by its sheet, which is sliding out: its place then names the next chord of the line, or none. */
    var isChordRemoved by mutableStateOf(false)
        private set
    var chordSheetTop by mutableStateOf<Float?>(null)
    var chordSheetCovered by mutableFloatStateOf(0f)
        private set

    /** The place of the chord opened, or being added, from the line typed into (its Chord), where typing goes on as the sheet closes. */
    private var typedAt: LyricChordPlace? = null

    /**
     * The chord sheet opened on [place], or closed where it is null. The first chord picked for a line not yet written
     * writes it, and typing then goes on in the line written.
     */
    fun chordOpened(place: LyricChordPlace?) {
        if (place != null && typedAt?.pending != null) typedAt = place
        chord = place
        isChordRemoved = false
        if (place == null) {
            chordSheetTop = null
            chordSheetCovered = 0f
        }
    }

    /** The chord sheet opened on [place] from the line typed into, at its caret. */
    fun chordOpenedWhileTyping(place: LyricChordPlace) {
        chordOpened(place)
        typedAt = place
    }

    /** The chord the sheet is open on removed by it, the sheet closing, and its line with it where it held nothing else ([isLineRemoved]). */
    fun chordRemoved(isLineRemoved: Boolean) {
        if (isLineRemoved) typedAt = null
        isChordRemoved = true
    }

    /** The chord sheet closed: the place typing goes on at, where it was opened from the line typed into. */
    fun chordClosed(): LyricChordPlace? {
        chordOpened(null)
        return typedAt.also { typedAt = null }
    }

    /** The place the chord sheet is open on, for its line to mark, null once its chord is removed. */
    fun pickedPlace() = chord?.takeUnless { isChordRemoved }?.let { place ->
        PickedChordPlace(place = place, readSheetTop = { chordSheetTop }, onCovered = { chordSheetCovered = it })
    }

    /** The sheet of [item] opened: a note's on a comment, a change's on a change, a picture's on an `{image}` line. */
    fun itemOpened(item: SongBlockContent) {
        when (item) {
            is SongBlockContent.Comment -> note = OpenedNote.Written(item)
            is SongBlockContent.Change -> change = item.line
            is SongBlockContent.Other -> if (item.kind == SongBlockContent.Kind.PICTURE) picture = item.line
            else -> Unit
        }
    }

    fun close() {
        part = null
        note = null
        change = null
        picture = null
        typedAt = null
        chordOpened(null)
    }
}

/**
 * The [OpenedLyricSheets] of a draft moved [draftMoves] times from outside the pane (`BackingSession.moves`: an undo or a
 * redo of the editor's field, a sync the editor followed, typing on Text), closed at every move after the first count
 * seen, which may have moved what they name by its line or block, so that a pick never lands on another chord or part.
 * Whatever the pane writes itself (a style picked in a part's sheet, a section added, a line typed) is no move and
 * closes nothing.
 */
@Composable
internal fun rememberOpenedLyricSheets(draftMoves: Int): OpenedLyricSheets {
    val sheets = remember { OpenedLyricSheets() }
    val opening = remember { draftMoves }
    LaunchedEffect(draftMoves) { if (draftMoves != opening) sheets.close() }
    return sheets
}

/**
 * The room under the Visual pane's content for a chord sheet covering [covered] pixels of the window's bottom: made at
 * once, below what is shown, so the line can be scrolled above the sheet, and taken back gliding as the sheet closes,
 * so a pane scrolled into it settles rather than jumps.
 */
@Composable
internal fun rememberSheetRoom(covered: Float): Dp {
    val room = remember { Animatable(0f) }
    LaunchedEffect(covered) { if (covered >= room.value) room.snapTo(covered) else room.animateTo(covered) }
    return with(LocalDensity.current) { room.value.toDp() }
}

/**
 * Takes the page back to where it stood as the chord sheet opened, once that closes, so that what is pressed next stands
 * where it stood before the page was scrolled to keep the line above the sheet.
 */
@Composable
internal fun ScrollBackAfterChordSheet(sheets: OpenedLyricSheets, sectionDragScroll: SectionDragScroll) = LaunchedEffect(sheets, sectionDragScroll) {
    var openedAt: Int? = null
    snapshotFlow { sheets.chord != null }.collectLatest { isOpen ->
        if (isOpen) {
            openedAt = sectionDragScroll.offset
        } else {
            openedAt?.let { offset ->
                openedAt = null
                sectionDragScroll.glideTo(offset)
            }
        }
    }
}
