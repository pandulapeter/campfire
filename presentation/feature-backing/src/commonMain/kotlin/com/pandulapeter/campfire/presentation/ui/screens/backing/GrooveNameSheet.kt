/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester

/**
 * A name asked for the groove (Save as new…) or for the song the draft becomes (Save as song…): one field, its caret in
 * it, the [name] offered selected so that a key typed replaces it, and [confirmLabel] in the header, disabled while the
 * name is blank. The name is handed over only once the sheet has slid away ([onNamed]), so that a question it leads to
 * (a name taken) never stands over a sheet still closing; closed otherwise, it is [onDismiss].
 */
@Composable
internal fun GrooveNameSheet(
    title: String,
    label: String,
    name: String,
    confirmLabel: String,
    onNamed: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(TextFieldValue(text = name, selection = TextRange(0, name.length))) }
    var confirmed by remember { mutableStateOf<String?>(null) }
    val focusRequester = rememberFirstFieldFocusRequester(isFocused = true)
    val isNamed = value.text.isNotBlank()
    CountAsOverlay()
    TextFieldBottomSheet(
        onDismissRequest = { confirmed?.let(onNamed) ?: onDismiss() },
        title = title,
        text = { contentPadding ->
            val sheet = this
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth().padding(contentPadding).focusRequester(focusRequester),
                value = value,
                onValueChange = { changed -> value = changed.copy(text = ChordProDirectiveValues.typed(changed.text).take(MAX_NAME_LENGTH)) },
                label = { Text(label) },
                trailingIcon = rememberClearTextButton(isVisible = value.text.isNotEmpty(), focusRequester = focusRequester, onClear = { value = TextFieldValue() }),
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (isNamed) {
                        confirmed = value.text.trim()
                        sheet.close()
                    }
                }),
            )
        },
        confirmButton = { close ->
            BottomSheetConfirmButton(
                enabled = isNamed,
                onClick = {
                    confirmed = value.text.trim()
                    close()
                },
            ) { Text(confirmLabel) }
        },
    )
}

/** As long as a groove's or a song's name may be here: a title, not a sentence. */
private const val MAX_NAME_LENGTH = 80
