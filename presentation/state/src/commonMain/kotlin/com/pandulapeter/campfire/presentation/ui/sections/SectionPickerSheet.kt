/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sections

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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.edit.ChordProDirectiveValues
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_name
import com.pandulapeter.campfire.presentation.resources.backing_section_name_reserved
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.optional_field_label
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.changedTo
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.components.rememberClearTextButton
import com.pandulapeter.campfire.presentation.ui.components.FieldLabel
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.BottomSheetConfirmButton
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.TextFieldBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.rememberFirstFieldFocusRequester
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor

/**
 * A section's kind and its own name, picked for the editor's Named section and the Backing screen's section names: the
 * kinds as chips ([SectionKindChips]), then a name of the player's own ("Verse 2, quiet"), optional, its placeholder the
 * kind's name, which is what a section with none is headed by. Done (or the keyboard's) hands both over, a blank name as
 * null; the caller decides what they write (a song's environment and label, a grid's label alone). A reserved name
 * (`none`, [ChordProSungSections.isReservedName]) is marked and not handed over. For a grid, which has no kind of its own
 * ([isKindTheName]), a kind picked is its name written into the field, and the kind marked is the one the field names,
 * since a kind picked behind a name typed would change nothing.
 *
 * A sheet the screen hosts itself, as local state of what opened it ([CountAsOverlay]). The kinds are picked once and
 * scroll with the field rather than being pinned, since nothing is typed into throughout.
 *
 * @param kind The kind picked as it opens, or null for none (a chart's section named by the player alone).
 * @param name The section's own name as it opens, selected so that a key typed replaces it.
 * @param isNameFocused Whether the name has the caret as it opens: a name asked for (Other…) does, a kind to pick does not.
 * @param isKindTheName Whether the section is a grid's, named by its label alone.
 */
@Composable
fun SectionPickerSheet(
    title: String,
    kind: SectionKind?,
    name: String,
    isNameFocused: Boolean,
    isKindTheName: Boolean,
    onPicked: (kind: SectionKind?, name: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val names = sectionKindNames()
    var pickedKind by remember { mutableStateOf(kind) }
    var value by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(text = name, selection = TextRange(0, name.length))) }
    val focusRequester = rememberFirstFieldFocusRequester(isFocused = isNameFocused)
    val scrollState = rememberScrollState()
    val isReserved = ChordProSungSections.isReservedName(value.text)
    val picked = { onPicked(pickedKind, value.text.trim().takeIf { it.isNotEmpty() }) }
    CountAsOverlay()
    TextFieldBottomSheet(
        onDismissRequest = onDismiss,
        title = title,
        text = { contentPadding ->
            val sheet = this
            Column(modifier = Modifier.fadingTopEdge(scrollState, sheetContainerColor()).bounceVerticalScroll(scrollState).padding(contentPadding)) {
                SectionKindChips(
                    selected = pickedKind,
                    names = names,
                    onSelected = { picked ->
                        pickedKind = picked
                        if (isKindTheName) names[picked]?.let { value = TextFieldValue(text = it, selection = TextRange(it.length)) }
                    },
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    value = value,
                    onValueChange = { changed ->
                        value = value.changedTo(changed, maxOf(SECTION_NAME_MAX_LENGTH, name.length), clean = ChordProDirectiveValues::typed)
                        if (isKindTheName) pickedKind = sectionKindOf(value.text, names)
                    },
                    label = { FieldLabel(stringResource(Res.string.optional_field_label, stringResource(Res.string.backing_section_name))) },
                    placeholder = pickedKind?.let { { Text(names[it].orEmpty()) } },
                    trailingIcon = rememberClearTextButton(isVisible = value.text.isNotEmpty(), focusRequester = focusRequester, onClear = { value = TextFieldValue() }),
                    isError = isReserved,
                    supportingText = if (isReserved) ({ Text(stringResource(Res.string.backing_section_name_reserved)) }) else null,
                    singleLine = true,
                    textStyle = LocalTextStyle.current.forSingleLineField(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (isReserved) {
                            println("Section name refused: reserved")
                        } else {
                            picked()
                            sheet.close()
                        }
                    }),
                )
            }
        },
        confirmButton = { close ->
            BottomSheetConfirmButton(
                enabled = !isReserved,
                onClick = {
                    picked()
                    close()
                },
            ) { Text(stringResource(Res.string.done)) }
        },
    )
}

/** As long as a section's name may be: a heading, not a sentence, wherever it is typed. */
const val SECTION_NAME_MAX_LENGTH = 40
