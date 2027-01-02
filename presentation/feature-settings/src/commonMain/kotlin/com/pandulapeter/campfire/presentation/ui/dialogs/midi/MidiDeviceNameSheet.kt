/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.midi

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.midi_device_name
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.ui.components.FieldLabel
import com.pandulapeter.campfire.presentation.ui.components.changedTo
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.components.FieldTextSaver
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester

/** What a MIDI device is called: an output is often named after the adapter in between rather than the instrument. */
@Composable
internal fun MidiDeviceNameSheet(
    name: String,
    onDismiss: () -> Unit,
    onNamed: (String) -> Unit,
) {
    var value by rememberSaveable(stateSaver = FieldTextSaver) { mutableStateOf(TextFieldValue(name, TextRange(name.length))) }
    val typed = value.text.trim()
    val isValid = typed.isNotEmpty() && typed != name
    val focusRequester = rememberFirstFieldFocusRequester()
    TextFieldBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.midi_device_name),
        text = { contentPadding ->
            OutlinedTextField(
                modifier = Modifier.padding(contentPadding).fillMaxWidth().focusRequester(focusRequester),
                value = value,
                onValueChange = { value = value.changedTo(it, maxOf(MAX_NAME_LENGTH, name.length)) },
                label = { FieldLabel(stringResource(Res.string.midi_device_name)) },
                singleLine = true,
                textStyle = LocalTextStyle.current.forSingleLineField(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (isValid) onNamed(typed)
                        close()
                    },
                ),
            )
        },
        confirmButton = { close ->
            BottomSheetConfirmButton(
                enabled = isValid,
                onClick = {
                    onNamed(typed)
                    close()
                },
            ) { Text(stringResource(Res.string.save)) }
        },
    )
}

private const val MAX_NAME_LENGTH = 100
