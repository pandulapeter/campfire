/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_name
import com.pandulapeter.campfire.presentation.resources.backing_section_name_reserved
import com.pandulapeter.campfire.presentation.ui.components.changedTo
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.components.FieldLabel
import com.pandulapeter.campfire.presentation.ui.sections.SECTION_NAME_MAX_LENGTH

/**
 * A part's own name as the first control of its sheet, typed into in place: [name] as the part's head reads it, every
 * change handed over at once ([onTyped], a blank name as null), which the host merges into one undo step, as a line's
 * typing is. A reserved name (`none`, [ChordProSungSections.isReservedName]) is marked and not handed over. [placeholder]
 * stands in the empty field: the kind a lyric part is headed by while it has no name of its own.
 *
 * A name changed from elsewhere (a kind's chip, an undo) is taken into the field, but never one this field handed over
 * itself: the draft is read again after each keystroke, and a name arriving a keystroke late would otherwise take back
 * the letter typed since. A kind's own name typed into a lyric part's field writes the kind with no label, its [name]
 * then empty, which the field keeps as typed, the placeholder saying the same.
 */
@Composable
internal fun SectionNameField(
    modifier: Modifier = Modifier,
    name: String,
    placeholder: String?,
    breadcrumb: String,
    onTyped: (String?) -> Unit,
) {
    var value by remember { mutableStateOf(TextFieldValue(text = name, selection = TextRange(name.length))) }
    val longest = remember { maxOf(SECTION_NAME_MAX_LENGTH, name.length) }
    val handed = remember { mutableSetOf<String>() }
    LaunchedEffect(name) {
        val typed = value.text.trim()
        val isOwn = name in handed || name == typed || (name.isEmpty() && typed == placeholder)
        if (!isOwn) value = TextFieldValue(text = name, selection = TextRange(name.length))
    }
    val isReserved = ChordProSungSections.isReservedName(value.text)
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val hand = { changed: TextFieldValue ->
        val before = value.text
        value = value.changedTo(changed, longest, clean = ChordProDirectiveValues::typed)
        val text = value.text
        val isChanged = text != before
        val typed = text.trim()
        if (isChanged && !ChordProSungSections.isReservedName(text)) {
            if (handed.isEmpty()) println(breadcrumb)
            handed += typed
            onTyped(typed.takeIf { it.isNotEmpty() })
        }
    }
    OutlinedTextField(
        modifier = modifier.fillMaxWidth().focusRequester(focusRequester),
        value = value,
        onValueChange = hand,
        label = { FieldLabel(stringResource(Res.string.backing_section_name)) },
        placeholder = placeholder?.let { { Text(it) } },
        trailingIcon = rememberClearTextButton(isVisible = value.text.isNotEmpty(), focusRequester = focusRequester, onClear = { hand(TextFieldValue()) }),
        isError = isReserved,
        supportingText = if (isReserved) ({ Text(stringResource(Res.string.backing_section_name_reserved)) }) else null,
        singleLine = true,
        textStyle = LocalTextStyle.current.forSingleLineField(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
    )
}
