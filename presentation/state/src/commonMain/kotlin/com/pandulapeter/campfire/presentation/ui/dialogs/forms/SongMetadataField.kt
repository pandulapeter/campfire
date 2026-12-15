/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.forms

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.optional_field_label
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.platform.numericPlatformImeOptions
import com.pandulapeter.campfire.presentation.ui.songInfo.DurationDigitsTransformation
import com.pandulapeter.campfire.presentation.ui.songInfo.SONG_METADATA_FIELDS
import com.pandulapeter.campfire.presentation.ui.songInfo.durationDigitsTyped
import com.pandulapeter.campfire.presentation.ui.songInfo.typedDigits
import com.pandulapeter.campfire.presentation.ui.songInfo.label

@Composable
internal fun SongMetadataField(
    modifier: Modifier = Modifier,
    field: Field,
    value: String,
    onValueChange: (String) -> Unit,
    isOptional: Boolean = false,
    maxLength: Int = Int.MAX_VALUE,
    onDone: (() -> Unit)? = null,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    // The value based text field, whose VisualTransformation Compose 1.13 deprecates for TextFieldState's
    // OutputTransformation, which this has not moved to yet.
    @Suppress("DEPRECATION")
    OutlinedTextField(
        modifier = modifier.focusRequester(focusRequester),
        value = value,
        onValueChange = { newValue ->
            onValueChange(
                when (field) {
                    Field.YEAR -> typedDigits(newValue).take(YEAR_LENGTH)
                    Field.DURATION -> durationDigitsTyped(newValue)
                    else -> ChordProDirectiveValues.typed(newValue).take(maxLength)
                },
            )
        },
        label = {
            val label = stringResource(field.label)
            Text(
                text = if (isOptional) stringResource(Res.string.optional_field_label, label) else label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingIcon = rememberClearTextButton(isVisible = value.isNotEmpty(), focusRequester = focusRequester, onClear = { onValueChange("") }),
        singleLine = true,
        textStyle = LocalTextStyle.current.forSingleLineField(),
        visualTransformation = if (field == Field.DURATION) DurationDigitsTransformation else VisualTransformation.None,
        // Next walks the form; the final Done confirms creation or puts the editing form's keyboard away.
        keyboardActions = KeyboardActions(onDone = { if (onDone != null) onDone() else keyboardController?.hide() }),
        keyboardOptions = KeyboardOptions(
            capitalization = if (field.isNumeric) KeyboardCapitalization.None else KeyboardCapitalization.Sentences,
            keyboardType = if (field.isNumeric) KeyboardType.Number else KeyboardType.Text,
            imeAction = if (field == SONG_METADATA_FIELDS.last()) ImeAction.Done else ImeAction.Next,
            platformImeOptions = numericPlatformImeOptions.takeIf { field.isNumeric },
        ),
    )
}

/** The fields typed as digits alone: a year, and a duration through [DurationDigitsTransformation]. */
private val Field.isNumeric get() = this == Field.YEAR || this == Field.DURATION

private const val YEAR_LENGTH = 4
