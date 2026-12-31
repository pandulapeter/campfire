/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import com.pandulapeter.campfire.presentation.ui.chordProField.LONG_DOCUMENT_LENGTH
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.coerceIn

/**
 * The editor's field, and what became of it on the way back from a saved state.
 *
 * @param isDraftLost True where the field held unsaved text too long to be saved and the process that held it
 * is gone: the field starts from the file then, and the user is told so rather than left to find out.
 * @param showsCaretOnOpen Whether the field was opened with its caret on the line song details was reading, which the
 * Text pane scrolls into view ([takeCaretReveal]) and the Visual pane takes the page to ([takeCaretPart]), each the first
 * time it is shown; each does so again as it takes the other's place ([revealCaretWhenShown], [showCaretPartWhenShown]).
 */
internal class EditorField(
    val textFieldState: TextFieldState,
    val isDraftLost: Boolean = false,
    showsCaretOnOpen: Boolean = false,
) {
    private var isCaretRevealPending = showsCaretOnOpen
    private var isCaretPartPending = showsCaretOnOpen

    /** Whether the Text pane is still to scroll the caret into view, true once. */
    fun takeCaretReveal() = isCaretRevealPending.also { isCaretRevealPending = false }

    /** Whether the Visual pane is still to take its page to the part holding the caret, true once. */
    fun takeCaretPart() = isCaretPartPending.also { isCaretPartPending = false }

    /** Has the Text pane shown next scroll the caret into view, as the panes change places. */
    fun revealCaretWhenShown() {
        isCaretRevealPending = true
    }

    /** Has the Visual pane shown next take its page to the part holding the caret, as the panes change places. */
    fun showCaretPartWhenShown() {
        isCaretPartPending = true
    }

    /**
     * How many times the field's history has been stepped by the editor's Undo and Redo, which the Visual pane tells from
     * typing by (`EditorBacking.follow`): only a step of the history keeps the backing's track mix in step with the tracks.
     */
    var historyMoves = 0
        private set

    /** Undoes the field's last edit, from the title row's button or its keys. */
    @OptIn(ExperimentalFoundationApi::class)
    fun undo() {
        historyMoves++
        textFieldState.undoState.undo()
    }

    /** Makes the field's last undone edit again, from the title row's button or its keys. */
    @OptIn(ExperimentalFoundationApi::class)
    fun redo() {
        historyMoves++
        textFieldState.undoState.redo()
    }
}

/**
 * Saves the field as its text and its selection, and the text only while it is not long.
 *
 * What is saved here crosses to the system in one Binder transaction, together with everything else the Activity
 * saves and out of about a megabyte for the whole process; past that Android kills the app as it goes to the
 * background. The field's own saver also writes the undo history, in which every rewrite of the whole document (a
 * transposition, a revert) is the whole text twice, so a dozen taps on a long song add up to that megabyte.
 *
 * What this gives up is only ever wanted after a configuration change - a change of language or dark mode restores
 * through here as well - and the view model lives through those, so the field itself is handed to it ([retain]) and
 * taken back as it is, undo history included and however long. A new process gets the text and the caret, or the draft
 * on the device where that is newer, or for a long document that draft ([recovered]), or failing that the file, which is
 * also what it gets where nothing was typed in the text, or it was saved or discarded after the state was ([isSettled]).
 *
 * @param recovered The draft the last process left, null where it is the one the mark names.
 * @param draftMark What names the draft on the device now, saved beside the text to tell which of the two is newer.
 * @param isUnsaved Whether anything would be lost with a text, saved beside it.
 * @param isSettled Whether nothing is certain to be lost by showing the file in place of the text saved beside a mark.
 */
internal class EditorFieldSaver(
    private val retain: (TextFieldState) -> Unit,
    private val retained: () -> TextFieldState?,
    private val recovered: (savedMark: Int?) -> TextFieldState?,
    private val draftMark: () -> Int,
    private val isUnsaved: (text: String) -> Boolean,
    private val isSettled: (text: String, savedMark: Int?, wasUnsaved: Boolean) -> Boolean,
    private val fileText: () -> String,
) : Saver<EditorField, Any> {

    override fun SaverScope.save(value: EditorField): Any {
        val textFieldState = value.textFieldState
        retain(textFieldState)
        val text = textFieldState.text.toString()
        return if (text.length <= LONG_DOCUMENT_LENGTH) {
            listOf(text, textFieldState.selection.start, textFieldState.selection.end, draftMark(), isUnsaved(text))
        } else {
            // Whether there was anything to lose, so that an untouched long file does not come back with an apology.
            listOf(isUnsaved(text))
        }
    }

    override fun restore(value: Any): EditorField {
        retained()?.let { return EditorField(it) }
        val saved = value as List<*>
        return if (saved.size == 1) {
            recovered(null)?.let { EditorField(it) }
                ?: EditorField(textFieldState = TextFieldState(initialText = fileText()), isDraftLost = saved[0] as Boolean)
        } else {
            val savedText = saved[0] as String
            val savedMark = saved.getOrNull(3) as Int?
            val text = recovered(savedMark)?.text?.toString() ?: if (isSettled(savedText, savedMark, saved.getOrNull(4) as Boolean? ?: true)) {
                println("Editor: the text of the saved state was never typed in, or was saved or discarded since, the file is shown")
                fileText()
            } else {
                savedText
            }
            EditorField(
                TextFieldState(
                    initialText = text,
                    initialSelection = TextRange(start = saved[1] as Int, end = saved[2] as Int).coerceIn(0, text.length),
                )
            )
        }
    }
}
