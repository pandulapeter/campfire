/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.midi

import com.pandulapeter.campfire.presentation.ui.songInfo.typedDigits
import com.pandulapeter.campfire.presentation.ui.components.changedTo
import com.pandulapeter.campfire.presentation.ui.platform.numericPlatformImeOptions
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.MidiDevice
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.midi_bank
import com.pandulapeter.campfire.presentation.resources.midi_number_range
import com.pandulapeter.campfire.presentation.resources.midi_program
import com.pandulapeter.campfire.presentation.resources.midi_song_book_entry
import com.pandulapeter.campfire.presentation.ui.components.FieldLabel
import com.pandulapeter.campfire.presentation.ui.components.forSingleLineField
import org.jetbrains.compose.resources.StringResource

/**
 * The number or numbers that pick a sound of [device], typed: each a field of its own, since nobody should have to work out one
 * number from a program and its bank. One that [device] does not have is kept as it is and says what there is instead.
 *
 * @param numbers What the fields start with. From then on they hold what is typed.
 * @param focusRequester Focuses the first field.
 * @param isLast Whether nothing is typed after these, for what the keyboard's action says.
 * @param onDone The keyboard's action in the last field.
 */
@Composable
fun MidiNumberFields(
    modifier: Modifier = Modifier,
    device: MidiDevice,
    numbers: List<Int?>,
    focusRequester: FocusRequester? = null,
    isLast: Boolean = true,
    onNumbersChanged: (List<Int?>) -> Unit,
    onDone: () -> Unit,
) {
    val ranges = device.numberRanges
    // Opened selected, so that a number typed takes the place of the one there.
    var values by rememberSaveable(device.kindId, stateSaver = VALUES_SAVER) {
        mutableStateOf(ranges.indices.map { index -> numbers.getOrNull(index)?.toString().orEmpty().let { TextFieldValue(it, TextRange(0, it.length)) } })
    }
    val focusManager = LocalFocusManager.current
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ranges.forEachIndexed { index, range ->
            val value = values.getOrElse(index) { TextFieldValue() }
            // One left out while another is there sends nothing, which is said as one out of range is.
            val isOutOfRange = if (value.text.isEmpty()) values.any { it.text.isNotEmpty() } else value.text.toIntOrNull() !in range
            OutlinedTextField(
                modifier = Modifier.weight(1f).then(if (index == 0 && focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
                value = value,
                onValueChange = { typed ->
                    val changed = value.changedTo(typed, maxLength = range.last.toString().length, keepsLonger = false, clean = ::typedDigits)
                    values = ranges.indices.map { if (it == index) changed else values.getOrElse(it) { TextFieldValue() } }
                    if (changed.text != value.text) onNumbersChanged(values.map { it.text.toIntOrNull() })
                },
                label = { FieldLabel(stringResource(device.numberLabel(index))) },
                isError = isOutOfRange,
                supportingText = if (isOutOfRange) ({ Text(stringResource(Res.string.midi_number_range, range.first.toString(), range.last.toString())) }) else null,
                singleLine = true,
                textStyle = LocalTextStyle.current.forSingleLineField(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = if (isLast && index == ranges.lastIndex) ImeAction.Done else ImeAction.Next,
                    platformImeOptions = numericPlatformImeOptions,
                ),
                keyboardActions = KeyboardActions(
                    onNext = { if (index == ranges.lastIndex) onDone() else focusManager.moveFocus(FocusDirection.Next) },
                    onDone = { onDone() },
                ),
            )
        }
    }
}

private val VALUES_SAVER = listSaver<List<TextFieldValue>, String>(save = { values -> values.map { it.text } }, restore = { texts -> texts.map { TextFieldValue(it, TextRange(it.length)) } })

/** The numbers typed for a device of the kind [kindId], null until any is, kept as the fields keep their text. */
@Composable
fun rememberTypedNumbers(kindId: String) = rememberSaveable(
    kindId,
    stateSaver = listSaver<List<Int?>?, String>(save = { typed -> typed.orEmpty().map { it?.toString().orEmpty() } }, restore = { texts -> texts.map(String::toIntOrNull) }),
) { mutableStateOf(null) }

/** What the number typed in the place [index] is called, by the kind's own words. */
fun MidiDevice.numberLabel(index: Int): StringResource = when {
    kind == MidiDevice.Kind.KORG_PA_SONG_BOOK -> Res.string.midi_song_book_entry
    index == 0 -> Res.string.midi_program
    else -> Res.string.midi_bank
}
