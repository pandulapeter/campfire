/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.forms

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import com.pandulapeter.campfire.chordpro.text.asSingleLine
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.setlists_note
import com.pandulapeter.campfire.presentation.resources.setlists_note_hint
import com.pandulapeter.campfire.presentation.ui.components.FieldLabel
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.changedTo
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsUnsavedForm
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.rememberSingleConfirmation
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistBreakEditing

/** The note on a song's place in a setlist: one line of text however it wraps, as the song's page has one line for it. Saved empty, it is taken away. */
@Composable
fun SetlistNoteDialog(
    breakEditing: SetlistBreakEditing,
    dialog: DialogType.SetlistNote,
    onDismiss: () -> Unit,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    var note by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(dialog.note, selection = TextRange(dialog.note.length))) }
    val hasChanges = note.text.trim() != dialog.note.trim()
    val confirmOnce = rememberSingleConfirmation()
    CountAsUnsavedForm(hasChanges && !confirmOnce.isConfirmed)
    val scrollState = rememberScrollState()
    val focusRequester = rememberFirstFieldFocusRequester(isFocused = true)
    TextFieldBottomSheet(
        onDismissRequest = onDismiss,
        confirmation = confirmOnce,
        title = stringResource(Res.string.setlists_note),
        subtitle = dialog.songTitle,
        text = { contentPadding ->
            Column(modifier = Modifier.fadingTopEdge(scrollState, sheetContainerColor()).bounceVerticalScroll(scrollState).padding(contentPadding)) {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    value = note,
                    onValueChange = { note = note.changedTo(it, maxOf(MAX_NOTE_LENGTH, dialog.note.length), clean = String::asSingleLine) },
                    label = { FieldLabel(stringResource(Res.string.setlists_note)) },
                    supportingText = { Text(stringResource(Res.string.setlists_note_hint)) },
                    trailingIcon = rememberClearTextButton(isVisible = note.text.isNotEmpty(), focusRequester = focusRequester, onClear = { note = TextFieldValue() }),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
                    maxLines = NOTE_LINES,
                )
            }
        },
        confirmButton = { close ->
            BottomSheetConfirmButton(
                enabled = hasChanges,
                onClick = { confirmOnce(close) { breakEditing.setSongNote(dialog.setlistFileName, dialog.songFileName, note.text) } },
            ) { Text(stringResource(Res.string.save)) }
        },
    )
}

private const val MAX_NOTE_LENGTH = 200

private const val NOTE_LINES = 4
