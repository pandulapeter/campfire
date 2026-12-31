/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField

/**
 * A single line field for a web address, which selects all of it whenever it gains the focus, however it gains it: an
 * address is pasted over far more often than it is edited by hand, so the first key typed or the first paste replaces
 * it. A drag or a double tap after that still picks out a part of it.
 *
 * A tap focuses the field and then places the caret where it landed, in the same pass, so the caret it places is let
 * through only after the frame the focus arrived in; a field focused from the keyboard has no such caret coming, and an
 * arrow key pressed in it later moves the caret as usual.
 *
 * An address has no line breaks, which a pasted one may bring, and grows no longer than [maxLength].
 */
@Composable
fun AddressTextField(
    modifier: Modifier = Modifier,
    value: String,
    onValueChange: (String) -> Unit,
    label: @Composable () -> Unit,
    trailingIcon: (@Composable () -> Unit)?,
    imeAction: ImeAction,
    keyboardActions: KeyboardActions,
    maxLength: Int = Int.MAX_VALUE,
    isError: Boolean = false,
    supportingText: (@Composable () -> Unit)? = null,
) {
    var fieldValue by rememberFieldValue(value)
    val longest = remember { maxOf(maxLength, value.length) }
    var isFocusArriving by remember { mutableStateOf(false) }
    LaunchedEffect(isFocusArriving) {
        if (isFocusArriving) {
            withFrameNanos { }
            isFocusArriving = false
        }
    }
    OutlinedTextField(
        modifier = modifier.onFocusChanged {
            if (it.isFocused) {
                fieldValue = TextFieldValue(fieldValue.text, TextRange(0, fieldValue.text.length))
                isFocusArriving = true
            }
        },
        value = fieldValue,
        onValueChange = { newValue ->
            val changed = fieldValue.changedTo(newValue, longest) { text -> text.filterNot { it == '\n' || it == '\r' } }
            val isEdited = changed.text != fieldValue.text
            if (!isFocusArriving || isEdited) fieldValue = changed
            if (isEdited) onValueChange(changed.text)
        },
        label = label,
        trailingIcon = trailingIcon,
        isError = isError,
        supportingText = supportingText,
        singleLine = true,
        textStyle = LocalTextStyle.current.forSingleLineField(),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = imeAction),
        keyboardActions = keyboardActions,
    )
}
