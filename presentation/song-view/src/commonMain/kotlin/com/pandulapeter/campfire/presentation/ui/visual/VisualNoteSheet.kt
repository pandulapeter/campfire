/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import com.pandulapeter.campfire.presentation.ui.chart.SectionAction
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.ic_move_up
import com.pandulapeter.campfire.presentation.resources.ic_move_down
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.visual_note
import com.pandulapeter.campfire.presentation.ui.chart.SheetRemoveButton
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsUnsavedForm
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.whileSheetIsOpen

/**
 * A note of the song (a comment among its lines) on the Visual pane: one field holding its [words], the caret at their
 * end, Save in the header, disabled while they are blank, and Remove beside it where the note is written already
 * ([onRemove]). The words are written as one line of a directive ([ChordProDirectiveValues.typed]). Saved, the words are
 * handed over at once with the look picked ([onSaved]); closed otherwise, nothing is written. Under the field its look,
 * the quick buttons' Comment menu's three as chips ([NoteStyleChips], [style] marked), a written note's changed at once
 * ([onStyled]), who the note is for ([players], a written one's), written at once as a part sheet's is, and a written
 * one's Move up and Move down ([onMoved], the part sheet's pills, disabled where it has nowhere to go), walking it past one line or item at a time, across
 * parts, the sheet staying open on it.
 */
@Composable
internal fun VisualNoteSheet(
    words: String,
    style: CommentStyle,
    onSaved: (words: String, style: CommentStyle) -> Unit,
    onStyled: ((CommentStyle) -> Unit)?,
    onRemove: (() -> Unit)?,
    onMoved: ((isUp: Boolean) -> Unit)?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    players: (@Composable () -> Unit)?,
    onDismiss: () -> Unit,
) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = words, selection = TextRange(words.length))) }
    val focusRequester = rememberFirstFieldFocusRequester(isFocused = true)
    var picked by rememberSaveable { mutableStateOf(style) }
    val isWritten = value.text.isNotBlank()
    val save = { close: () -> Unit ->
        if (isWritten) {
            onSaved(value.text.trim(), picked)
            close()
        }
    }
    CountAsOverlay()
    CountAsUnsavedForm(value.text.trim() != words.trim())
    TextFieldBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.visual_note),
        text = { contentPadding ->
            val sheet = this
            val whileOpen = whileSheetIsOpen()
            Column(modifier = Modifier.padding(contentPadding)) {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    value = value,
                    onValueChange = { changed -> value = changed.copy(text = ChordProDirectiveValues.typed(changed.text)) },
                    trailingIcon = rememberClearTextButton(isVisible = value.text.isNotEmpty(), focusRequester = focusRequester, onClear = { value = TextFieldValue() }),
                    singleLine = true,
                    textStyle = LocalTextStyle.current.forSingleLineField(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { whileOpen { save(sheet::close) } }),
                )
                NoteStyleChips(
                    modifier = Modifier.padding(top = 16.dp),
                    selected = picked,
                    onSelected = {
                        whileOpen {
                            picked = it
                            onStyled?.invoke(it)
                        }
                    },
                )
                players?.invoke()
                if (onMoved != null) NoteMoves(canMoveUp = canMoveUp, canMoveDown = canMoveDown, onMoved = onMoved)
            }
        },
        confirmButton = { close ->
            BottomSheetConfirmButton(enabled = isWritten, onClick = { save(close) }) { Text(stringResource(Res.string.save)) }
        },
        startButton = onRemove?.let { remove -> { close -> SheetRemoveButton(onRemove = remove, close = close) } },
    )
}

/** A written note's Move up and Move down, as a part's sheet has them. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NoteMoves(canMoveUp: Boolean, canMoveDown: Boolean, onMoved: (isUp: Boolean) -> Unit) = FlowRow(
    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    SectionAction(icon = Res.drawable.ic_move_up, label = Res.string.setlists_move_up, isEnabled = canMoveUp, onClick = { onMoved(true) })
    SectionAction(icon = Res.drawable.ic_move_down, label = Res.string.setlists_move_down, isEnabled = canMoveDown, onClick = { onMoved(false) })
}
