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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_add_line
import com.pandulapeter.campfire.presentation.resources.visual_line_words
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester

/**
 * Add line on the Visual pane: one field, its caret in it, for the new line's words, and Add in the header, disabled
 * while they are blank. The words are handed over only once the sheet has slid away ([onAdded]); closed otherwise, it is
 * [onDismiss]. Chords are added over the line once it is drawn, and words changed on Text.
 */
@Composable
internal fun AddLineSheet(
    onAdded: (words: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var words by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf<String?>(null) }
    val focusRequester = rememberFirstFieldFocusRequester(isFocused = true)
    val isTyped = words.isNotBlank()
    CountAsOverlay()
    TextFieldBottomSheet(
        onDismissRequest = { confirmed?.let(onAdded) ?: onDismiss() },
        title = stringResource(Res.string.visual_add_line),
        text = { contentPadding ->
            val sheet = this
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth().padding(contentPadding).focusRequester(focusRequester),
                value = words,
                onValueChange = { changed -> words = changed.filterNot { it == '\n' || it == '\r' } },
                label = { Text(stringResource(Res.string.visual_line_words)) },
                trailingIcon = rememberClearTextButton(isVisible = words.isNotEmpty(), focusRequester = focusRequester, onClear = { words = "" }),
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    if (isTyped) {
                        confirmed = words.trim()
                        sheet.close()
                    }
                }),
            )
        },
        confirmButton = { close ->
            BottomSheetConfirmButton(
                enabled = isTyped,
                onClick = {
                    confirmed = words.trim()
                    close()
                },
            ) { Text(stringResource(Res.string.visual_add_line)) }
        },
    )
}
