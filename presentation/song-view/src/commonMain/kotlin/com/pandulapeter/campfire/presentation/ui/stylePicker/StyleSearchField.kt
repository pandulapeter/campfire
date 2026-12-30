/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.stylePicker

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.text.Graphemes
import com.pandulapeter.campfire.chordpro.text.asSingleLine
import com.pandulapeter.campfire.presentation.ui.components.MAX_SEARCH_QUERY_LENGTH
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.components.FieldLabel
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester

/**
 * The search over a picker sheet's list (the style picker's, the Backing screen's Replace…'s), drawn and behaving as
 * the tag sheet's field: outlined under its [label], at that sheet's margin and text size, taking the caret as the sheet
 * opens where [isFocused].
 */
@Composable
internal fun StyleSearchField(query: String, label: String, isFocused: Boolean, onQueryChange: (String) -> Unit) {
    val focusRequester = rememberFirstFieldFocusRequester(isFocused = isFocused)
    val keyboardController = LocalSoftwareKeyboardController.current
    ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth().padding(horizontal = STYLE_PICKER_FIELD_MARGIN).padding(top = 8.dp).focusRequester(focusRequester),
            value = query,
            onValueChange = { onQueryChange(Graphemes.take(it.asSingleLine(), MAX_SEARCH_QUERY_LENGTH)) },
            label = { FieldLabel(label) },
            trailingIcon = rememberClearTextButton(isVisible = query.isNotEmpty(), onClear = { onQueryChange("") }),
            singleLine = true,
            textStyle = LocalTextStyle.current.forSingleLineField(),
            // A style's name or a song's title is as often no word of the keyboard's language, and autocorrect would make one of it.
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
        )
    }
}

/** What the tag sheet keeps at either side of its field (`TextFieldBottomSheet`), kept here beside this one's. */
internal val STYLE_PICKER_FIELD_MARGIN = 24.dp
