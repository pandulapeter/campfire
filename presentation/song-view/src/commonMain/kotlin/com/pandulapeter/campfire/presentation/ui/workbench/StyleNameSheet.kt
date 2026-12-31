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
import androidx.compose.runtime.remember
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
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_style_name_taken_title
import com.pandulapeter.campfire.presentation.resources.backing_section_name_reserved
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsUnsavedForm
import com.pandulapeter.campfire.presentation.ui.components.changedTo
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.components.FieldLabel
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester

/**
 * A name asked for the style (Save as new…), for the song the draft becomes (Save as song…), or for a song's style
 * renamed in a song's style sheet: one field, its caret in it, the [name] offered selected so that a key typed
 * replaces it, and [confirmLabel] in the header, disabled while the name is blank, reserved ([isNameReserved]: `none`,
 * which names no style), or not free ([isNameFree]: another style's of the song), the field then in its error state,
 * saying under it why. The name is handed over only once the sheet has slid away
 * ([onNamed]), so that a question it leads to (a name taken) never stands over a sheet still closing; closed otherwise, it
 * is [onDismiss].
 */
@Composable
internal fun StyleNameSheet(
    title: String,
    label: String,
    name: String,
    confirmLabel: String,
    isNameFree: (String) -> Boolean,
    isNameReserved: (String) -> Boolean,
    onNamed: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = name, selection = TextRange(0, name.length))) }
    var confirmed by remember { mutableStateOf<String?>(null) }
    val focusRequester = rememberFirstFieldFocusRequester(isFocused = true)
    val isReserved = value.text.isNotBlank() && isNameReserved(value.text.trim())
    val isTaken = value.text.isNotBlank() && !isReserved && !isNameFree(value.text.trim())
    val isNamed = value.text.isNotBlank() && !isReserved && !isTaken
    CountAsOverlay()
    CountAsUnsavedForm(confirmed == null && value.text.trim() != name.trim())
    TextFieldBottomSheet(
        onDismissRequest = { confirmed?.let(onNamed) ?: onDismiss() },
        title = title,
        text = { contentPadding ->
            val sheet = this
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth().padding(contentPadding).focusRequester(focusRequester),
                value = value,
                onValueChange = { changed -> value = value.changedTo(changed, maxOf(MAX_NAME_LENGTH, name.length), clean = ChordProDirectiveValues::typed) },
                label = { FieldLabel(label) },
                trailingIcon = rememberClearTextButton(isVisible = value.text.isNotEmpty(), focusRequester = focusRequester, onClear = { value = TextFieldValue() }),
                singleLine = true,
                textStyle = LocalTextStyle.current.forSingleLineField(),
                isError = isReserved || isTaken,
                // A blank name only keeps Done off, which says enough; a reserved or a taken one says why it is refused.
                supportingText = when {
                    isReserved -> {
                        { Text(stringResource(Res.string.backing_section_name_reserved)) }
                    }
                    isTaken -> {
                        { Text(textResource(Res.string.backing_style_name_taken_title, value.text.trim())) }
                    }
                    else -> null
                },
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

/** As long as a style's or a song's name may be here: a title, not a sentence. */
private const val MAX_NAME_LENGTH = 80
