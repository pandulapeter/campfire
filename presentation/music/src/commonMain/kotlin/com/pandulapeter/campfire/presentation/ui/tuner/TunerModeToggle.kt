/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.tuner

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.data.model.preferences.TunerSettings
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.tuner_mode_chromatic
import com.pandulapeter.campfire.presentation.resources.tuner_strings
import com.pandulapeter.campfire.presentation.ui.components.controls.segmentShape

/**
 * Whether the tuner reads against the instrument's strings or every note: a small segmented row, on the tab under the
 * reference pitch's play circle and in the sheet over a song in its header, small enough not to read as part of what is heard. Left
 * out by both for an instrument with no strings to tune (the keyboard, Other), which is read note by note either way.
 * Its segments carry no check mark; the fill marks the choice. Never disabled without the microphone: it also decides
 * whether the strings, whose tones play without one, are there.
 */
@Composable
fun TunerModeToggle(
    modifier: Modifier = Modifier,
    mode: TunerSettings.Mode,
    onModeSelected: (TunerSettings.Mode) -> Unit,
) {
    // Named rather than inherited: the sheet's header sets its actions' labels at the title's size.
    val labelStyle = MaterialTheme.typography.labelMedium
    val textMeasurer = rememberTextMeasurer()
    SingleChoiceSegmentedButtonRow(modifier = modifier) {
        val options = listOf(
            TunerSettings.Mode.STRINGS to stringResource(Res.string.tuner_strings),
            TunerSettings.Mode.CHROMATIC to stringResource(Res.string.tuner_mode_chromatic),
        )
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                modifier = Modifier
                    // As wide as its own label asks for, where Material makes every segment as wide as the widest.
                    .weight(
                        with(LocalDensity.current) {
                            (textMeasurer.measure(label, labelStyle).size.width + CHECK_MARK_ROOM.toPx()).coerceAtLeast(ButtonDefaults.MinWidth.toPx())
                        },
                    )
                    // Set below Material's 40dp minimum, which a modifier's own height takes precedence over.
                    .height(TUNER_MODE_TOGGLE_HEIGHT),
                selected = value == mode,
                onClick = { onModeSelected(value) },
                shape = segmentShape(index = index, count = options.size),
                icon = {},
                contentPadding = PaddingValues(0.dp),
                label = {
                    Text(
                        text = label,
                        style = labelStyle,
                        maxLines = 1,
                        softWrap = false,
                    )
                },
            )
        }
    }
}

/** Also the room the Tuner tab keeps for the toggle where it is hidden, so that the display under it stays put. */
val TUNER_MODE_TOGGLE_HEIGHT = 32.dp

/**
 * The room Material keeps for a check mark and its spacing even where a segment has none, half at either end of the label:
 * all the padding the labels get, since the sheet's header has little to spare beside its title on a narrow phone.
 */
private val CHECK_MARK_ROOM = SegmentedButtonDefaults.IconSize + 8.dp
