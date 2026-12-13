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
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.visual_note
import com.pandulapeter.campfire.presentation.ui.chart.SheetRemoveButton
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester

/**
 * A note of the song (a comment among its lines) on the Visual pane: one field holding its [words], the caret at their
 * end, Save in the header, disabled while they are blank, and Remove beside it where the note is written already
 * ([onRemove]). The words are written as one line of a directive ([ChordProDirectiveValues.typed]); its style stays the
 * comment's own. Saved, the words are handed over at once ([onSaved]); closed otherwise, nothing is written. Who the
 * note is for ([players], a written one's) stands under the field, written at once as a part sheet's is.
 */
@Composable
internal fun VisualNoteSheet(
    words: String,
    onSaved: (String) -> Unit,
    onRemove: (() -> Unit)?,
    players: (@Composable () -> Unit)?,
    onDismiss: () -> Unit,
) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = words, selection = TextRange(words.length))) }
    val focusRequester = rememberFirstFieldFocusRequester(isFocused = true)
    val isWritten = value.text.isNotBlank()
    val save = { close: () -> Unit ->
        if (isWritten) {
            onSaved(value.text.trim())
            close()
        }
    }
    CountAsOverlay()
    TextFieldBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.visual_note),
        text = { contentPadding ->
            val sheet = this
            Column(modifier = Modifier.padding(contentPadding)) {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    value = value,
                    onValueChange = { changed -> value = changed.copy(text = ChordProDirectiveValues.typed(changed.text)) },
                    trailingIcon = rememberClearTextButton(isVisible = value.text.isNotEmpty(), focusRequester = focusRequester, onClear = { value = TextFieldValue() }),
                    singleLine = true,
                    textStyle = LocalTextStyle.current.forSingleLineField(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save(sheet::close) }),
                )
                players?.invoke()
            }
        },
        confirmButton = { close ->
            BottomSheetConfirmButton(enabled = isWritten, onClick = { save(close) }) { Text(stringResource(Res.string.save)) }
        },
        startButton = onRemove?.let { remove -> { close -> SheetRemoveButton(onRemove = remove, close = close) } },
    )
}
