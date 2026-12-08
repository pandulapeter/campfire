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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_name
import com.pandulapeter.campfire.presentation.resources.backing_section_name_title
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet

/**
 * A section's name typed, for one the usual names do not cover: [name] selected to be typed over, Done (or the
 * keyboard's) naming it. A name is one line, as a `{start_of_grid}` label is; a blank one names nothing.
 */
@Composable
internal fun SectionNameSheet(
    name: String,
    onNamed: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember { mutableStateOf(TextFieldValue(text = name, selection = TextRange(0, name.length))) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(focusRequester) { focusRequester.requestFocus() }
    val named = { onNamed(value.text.trim().takeIf { it.isNotEmpty() }) }
    CountAsOverlay()
    TextFieldBottomSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.backing_section_name_title),
        text = { contentPadding ->
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).padding(contentPadding),
                value = value,
                onValueChange = { changed -> value = changed.copy(text = changed.text.replace("\n", "").take(MAX_NAME_LENGTH)) },
                label = { Text(stringResource(Res.string.backing_section_name)) },
                trailingIcon = rememberClearTextButton(isVisible = value.text.isNotEmpty(), focusRequester = focusRequester, onClear = { value = TextFieldValue() }),
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    named()
                    close()
                }),
            )
        },
        confirmButton = { close ->
            BottomSheetConfirmButton(
                onClick = {
                    named()
                    close()
                },
            ) { Text(stringResource(Res.string.done)) }
        },
    )
}

/** As long as a section's name may be: a chart's heading, not a sentence. */
private const val MAX_NAME_LENGTH = 40
