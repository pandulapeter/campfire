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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_time_signature
import com.pandulapeter.campfire.presentation.resources.song_editor_insert_tempo
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.controls.TimeSignaturePicker
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.metronome.TempoStepper
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle

/**
 * The tempo and time signature a section plays in: [bpm] and [timeSignature], each either its own (a `{tempo}` or
 * `{time}` line before it, [isOwnTempo], [isOwnTime]) or the one in force before it. The section opening the song has none
 * of its own ([isOpening]): its tempo and time signature are the song's.
 */
@Immutable
data class SectionTiming(
    val bpm: Int,
    val timeSignature: TimeSignature,
    val isOwnTempo: Boolean,
    val isOwnTime: Boolean,
    val isOpening: Boolean,
)

/**
 * The section's tempo, on the stepper the song's tempo is set with, and its time signature, on a pill opening the shared
 * picker, where [onTimeSignatureChanged] is given (a song's; the Backing screen's chart has one meter, its own pill's).
 * A tempo of its own is drawn highlighted, its reset going back to the one in force before it; a time signature
 * picked as the one before it takes its own away by itself, so it needs no reset. The opening section's are the song's,
 * drawn plainly with no reset. Every pick names the opening of the sheet it was made in (`sheet`, one object per opening),
 * so that its picks can be one undo step, each worked out from the draft the sheet opened on.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SectionTimingControls(
    timing: SectionTiming,
    onTempoChanged: (bpm: Int?) -> Unit,
    onTimeSignatureChanged: ((picked: TimeSignature, sheet: Any) -> Unit)?,
) {
    var timeSheet by remember { mutableStateOf<Any?>(null) }
    val timeTitle = stringResource(Res.string.metronome_time_signature)
    if (onTimeSignatureChanged != null) timeSheet?.let { sheet ->
        CampfireBottomSheet(
            title = timeTitle,
            onDismiss = { timeSheet = null },
        ) { contentPadding ->
            CountAsOverlay()
            val scrollState = rememberScrollState()
            TimeSignaturePicker(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .fadingTopEdge(scrollState, sheetContainerColor())
                    .bounceVerticalScroll(scrollState)
                    .padding(contentPadding)
                    .padding(top = 8.dp, bottom = 8.dp),
                timeSignature = timing.timeSignature,
                onChange = { picked -> onTimeSignatureChanged(picked, sheet) },
            )
        }
    }
    SettingsSectionTitle(text = stringResource(Res.string.song_editor_insert_tempo))
    // The tempo and the time signature side by side, as the song's are, wrapping where a large text size leaves no room.
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        TempoStepper(
            bpm = timing.bpm,
            isDefault = timing.isOpening || !timing.isOwnTempo,
            onStep = { delta -> onTempoChanged(MetronomePattern.coerceBpm(timing.bpm + delta)) },
            onSet = { bpm -> onTempoChanged(MetronomePattern.coerceBpm(bpm)) },
            onReset = if (timing.isOpening) null else { { onTempoChanged(null) } },
        )
        if (onTimeSignatureChanged != null) {
            PickerChip(
                text = timing.timeSignature.toString(),
                onClickLabel = timeTitle,
                onClick = { timeSheet = Any() },
            )
        }
    }
}
