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
import androidx.compose.ui.focus.onFocusChanged
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.ui.state.online.isPlaceholderArtist
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.new_song_placeholder_title
import com.pandulapeter.campfire.presentation.resources.optional_field_label
import com.pandulapeter.campfire.presentation.ui.components.changedTo
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.components.rememberFieldValue
import com.pandulapeter.campfire.presentation.ui.components.FieldLabel
import com.pandulapeter.campfire.presentation.ui.platform.numericPlatformImeOptions
import com.pandulapeter.campfire.presentation.ui.songInfo.DurationDigitsTransformation
import com.pandulapeter.campfire.presentation.ui.songInfo.durationDigitsTyped
import com.pandulapeter.campfire.presentation.ui.songInfo.typedDigits
import com.pandulapeter.campfire.presentation.ui.songInfo.label

/** One [field] of a form of what a song is. The keyboard goes on to the next one from it, but from the form's last ([isLast]), whose Done calls [onDone]. The one the form opens on ([isOpenedOn]) is typed on from its end, or over the title of a song nobody named. */
@Composable
internal fun SongMetadataField(
    modifier: Modifier = Modifier,
    field: Field,
    value: String,
    onValueChange: (String) -> Unit,
    isLast: Boolean,
    isOpenedOn: Boolean = false,
    isOptional: Boolean = false,
    maxLength: Int = Int.MAX_VALUE,
    onDone: (() -> Unit)? = null,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val isPlaceholderTitle = field == Field.TITLE && value == stringResource(Res.string.new_song_placeholder_title)
    var held by rememberFieldValue(
        value = value,
        selection = when {
            isOpenedOn && isPlaceholderTitle -> TextRange(0, value.length)
            isOpenedOn || field == Field.DURATION -> TextRange(value.length)
            else -> TextRange.Zero
        },
    )
    val longest = remember { maxOf(maxLength, value.length) }
    // The value based text field, whose VisualTransformation Compose 1.13 deprecates for TextFieldState's
    // OutputTransformation, which this has not moved to yet.
    @Suppress("DEPRECATION")
    OutlinedTextField(
        modifier = modifier
            .focusRequester(focusRequester)
            // What a new song says of an artist nobody named is typed over rather than typed before. A press still puts the
            // caret where it lands, as it is heard after the focus.
            .onFocusChanged { if (it.isFocused && field == Field.ARTIST && value.isPlaceholderArtist()) held = held.copy(selection = TextRange(0, held.text.length)) },
        value = held,
        onValueChange = { typed ->
            val before = held.text
            held = when (field) {
                // A date the file has there is its year once it is typed into.
                Field.YEAR -> held.changedTo(typed, YEAR_LENGTH, keepsLonger = false, clean = ::typedDigits)
                Field.DURATION -> held.changedTo(typed, clean = ::durationDigitsTyped).withCaretAtEnd()
                else -> held.changedTo(typed, longest, clean = ChordProDirectiveValues::typed)
            }
            if (held.text != before) onValueChange(held.text)
        },
        label = {
            val label = stringResource(field.label)
            FieldLabel(if (isOptional) stringResource(Res.string.optional_field_label, label) else label)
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
            imeAction = if (isLast) ImeAction.Done else ImeAction.Next,
            platformImeOptions = numericPlatformImeOptions.takeIf { field.isNumeric },
        ),
    )
}

/** With the caret where [DurationDigitsTransformation] draws it wherever it is, unless the whole is selected to be typed over. */
private fun TextFieldValue.withCaretAtEnd() = if (selection.length < text.length) copy(selection = TextRange(text.length)) else this

/** The fields typed as digits alone: a year, and a duration through [DurationDigitsTransformation]. */
private val Field.isNumeric get() = this == Field.YEAR || this == Field.DURATION

private const val YEAR_LENGTH = 4
