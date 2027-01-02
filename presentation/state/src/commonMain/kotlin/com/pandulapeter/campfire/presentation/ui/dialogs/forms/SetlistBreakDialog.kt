/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.forms

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field
import com.pandulapeter.campfire.chordpro.ChordProDuration
import com.pandulapeter.campfire.chordpro.text.asSingleLine
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_add
import com.pandulapeter.campfire.presentation.resources.optional_field_label
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.setlists_add_break
import com.pandulapeter.campfire.presentation.resources.setlists_break_name
import com.pandulapeter.campfire.presentation.resources.setlists_edit_break
import com.pandulapeter.campfire.presentation.ui.components.FieldLabel
import com.pandulapeter.campfire.presentation.ui.components.MAX_TITLE_LENGTH
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.changedTo
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsUnsavedForm
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.dialogs.DialogType
import com.pandulapeter.campfire.presentation.ui.dialogs.rememberSingleConfirmation
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.songInfo.durationDigitsOf
import com.pandulapeter.campfire.presentation.ui.songInfo.durationTextOf
import com.pandulapeter.campfire.presentation.ui.state.setlists.SetlistBreakEditing
import kotlinx.coroutines.Deferred

/** What a break of a setlist is called and how long it lasts, neither of which it needs: a new one is saved as it opens, one edited only once changed. */
@Composable
fun SetlistBreakDialog(
    breakEditing: SetlistBreakEditing,
    dialog: DialogType.SetlistBreak,
    onDismiss: () -> Unit,
) {
    val isNew = dialog.itemId == null
    val initialTitle = dialog.setlistBreak.title
    val initialDigits = durationDigitsOf(dialog.setlistBreak.length?.let(ChordProDuration::format))
    var title by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(initialTitle, selection = TextRange(initialTitle.length))) }
    var digits by rememberSaveable { mutableStateOf(initialDigits) }
    val hasChanges = title.text.trim() != initialTitle.trim() || digits != initialDigits
    val confirmOnce = rememberSingleConfirmation()
    CountAsUnsavedForm(hasChanges && !confirmOnce.isConfirmed)
    val scrollState = rememberScrollState()
    val focusRequester = rememberFirstFieldFocusRequester(isFocused = isNew)
    fun save(): Deferred<Boolean> {
        // A length the field cannot show is kept unless one is typed over it.
        val length = if (digits == initialDigits) dialog.setlistBreak.length else ChordProDuration.parse(durationTextOf(digits))
        return if (dialog.itemId == null) {
            breakEditing.addBreak(dialog.setlistFileName, dialog.afterItemId, title.text, length)
        } else {
            breakEditing.editBreak(dialog.setlistFileName, dialog.itemId, title.text, length)
        }
    }
    TextFieldBottomSheet(
        onDismissRequest = onDismiss,
        confirmation = confirmOnce,
        title = stringResource(if (isNew) Res.string.setlists_add_break else Res.string.setlists_edit_break),
        text = { contentPadding ->
            Column(modifier = Modifier.fadingTopEdge(scrollState, sheetContainerColor()).bounceVerticalScroll(scrollState).padding(contentPadding)) {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    value = title,
                    onValueChange = { title = title.changedTo(it, maxOf(MAX_TITLE_LENGTH, initialTitle.length), clean = String::asSingleLine) },
                    label = { FieldLabel(stringResource(Res.string.optional_field_label, stringResource(Res.string.setlists_break_name))) },
                    trailingIcon = rememberClearTextButton(isVisible = title.text.isNotEmpty(), focusRequester = focusRequester, onClear = { title = TextFieldValue() }),
                    singleLine = true,
                    textStyle = LocalTextStyle.current.forSingleLineField(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions.Default,
                )
                Spacer(modifier = Modifier.height(8.dp))
                SongMetadataField(
                    modifier = Modifier.fillMaxWidth(),
                    field = Field.DURATION,
                    value = digits,
                    onValueChange = { digits = it },
                    isLast = true,
                    isOptional = true,
                )
            }
        },
        confirmButton = { close ->
            BottomSheetConfirmButton(
                enabled = isNew || hasChanges,
                onClick = { confirmOnce(close) { save() } },
            ) { Text(stringResource(if (isNew) Res.string.visual_add else Res.string.save)) }
        },
    )
}
