/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretChords
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretSections
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretTracks
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretWrites
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.presentation.ui.chordProField.TypingRequest

/**
 * What the second row's buttons do where the caret stands in a backing directive, a chord, or a grid's start line
 * ([EditorCaretContext]), each read from the field as it is when pressed, one undo step, logged by its kind alone. A
 * value or a step picked writes it and moves the caret past it, so the row falls back to the line's buttons; a part
 * selected or added leaves its value to type, so the keyboard comes up for it.
 */
internal class CaretActions(private val textFieldState: TextFieldState, private val typingRequest: TypingRequest) {

    private val text get() = textFieldState.text.toString()
    private val caret get() = textFieldState.selection.max

    /** [value] for the part the caret is in: a groove's name, a grid's name, a number of passes, a meter. */
    fun onValue(value: String) {
        val written = ChordProCaretWrites.valueWritten(text, caret, value) ?: return println("Editor: shortcut value found no part at the caret")
        textFieldState.writeChanged(written)
        println("Editor: shortcut value picked")
    }

    /** The attribute [name] taken off the line at the caret, for what it sets to fall back to its default ([ChordProCaretWrites.attributeRemoved]). */
    fun onAttributeRemoved(name: String) {
        val written = ChordProCaretWrites.attributeRemoved(text, caret, name) ?: return println("Editor: shortcut removal found no attribute")
        textFieldState.writeChanged(written)
        println("Editor: shortcut attribute removed: $name")
    }

    /** The groove line under the caret taken out, for what it named to fall back to its default ([ChordProCaretWrites.grooveRemoved]). */
    fun onGrooveRemoved() {
        val written = ChordProCaretWrites.grooveRemoved(text, caret) ?: return println("Editor: shortcut removal found no groove line")
        textFieldState.writeChanged(written)
        println("Editor: shortcut section's groove removed")
    }

    /** The groove line of the grid or lyric section at the caret selected, or one added ([selectSectionGroove]). */
    fun onGroove() {
        if (textFieldState.selectSectionGroove()) typingRequest.request()
    }

    fun onChord(name: String) {
        val chord = ChordProCaretChords.at(text, caret) ?: return println("Editor: shortcut chord found no chord at the caret")
        textFieldState.writeChanged(ChordProCaretChords.chordWritten(text, chord, name))
        println("Editor: shortcut chord picked")
    }

    /** A step's [token] (or a bar line) written into the track's steps where the selection stands ([ChordProCaretTracks.stepWritten]). */
    fun onStep(token: String) {
        val selection = textFieldState.selection
        val written = ChordProCaretTracks.stepWritten(text, selection.min, selection.max, token) ?: return println("Editor: shortcut step found no track")
        textFieldState.writeChanged(written)
        println("Editor: shortcut step written")
    }

    /** The attribute [name] of the line's directive selected, or added holding [default] ([ChordProCaretWrites.attributeSelected]). */
    fun onAttribute(name: String, default: String = "") {
        val written = ChordProCaretWrites.attributeSelected(text, caret, name, default) ?: return println("Editor: shortcut attribute found no directive")
        textFieldState.writeChanged(written)
        typingRequest.request()
        println("Editor: shortcut attribute selected: $name")
    }

    /** A track of the instrument [id] under the track or groove line at the caret ([ChordProCaretTracks.trackAdded]). */
    fun onAddTrack(id: String) {
        val written = ChordProCaretTracks.trackAdded(text, caret, id) ?: return println("Editor: shortcut track found no groove")
        textFieldState.writeChanged(written)
        typingRequest.reveal()
        println("Editor: shortcut track added: $id")
    }

    fun onFill() {
        val written = ChordProCaretTracks.fillOf(text, caret) ?: return println("Editor: shortcut fill found no track")
        val isAdded = written.text != text
        textFieldState.writeChanged(written)
        typingRequest.reveal()
        println(if (isAdded) "Editor: shortcut fill added" else "Editor: shortcut fill found")
    }

    /** The grid at the caret played [passes] times by its repeat signs ([ChordProGridSections.withPasses]). */
    fun onPasses(passes: Int) {
        val environment = ChordProCaretSections.gridAt(text, caret)?.environment ?: return println("Editor: shortcut passes found no grid")
        textFieldState.writeKeepingSelection(ChordProGridSections.withPasses(text, environment, passes))
        println("Editor: shortcut grid passes set: $passes")
    }

    fun onHidden() = textFieldState.toggleGridHidden()
}

@Composable
internal fun rememberCaretActions(textFieldState: TextFieldState, typingRequest: TypingRequest) =
    remember(textFieldState, typingRequest) { CaretActions(textFieldState, typingRequest) }
