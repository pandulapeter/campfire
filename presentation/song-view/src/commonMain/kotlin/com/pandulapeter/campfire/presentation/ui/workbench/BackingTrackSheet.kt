/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.presentation.ui.chart.SectionAction
import com.pandulapeter.campfire.presentation.ui.chart.SheetRemoveButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_track_fill_switch
import com.pandulapeter.campfire.presentation.resources.backing_track_level
import com.pandulapeter.campfire.presentation.resources.backing_track_mute
import com.pandulapeter.campfire.presentation.resources.backing_track_solo
import com.pandulapeter.campfire.presentation.resources.ic_move_down
import com.pandulapeter.campfire.presentation.resources.ic_move_up
import com.pandulapeter.campfire.presentation.resources.metronome_volume
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.settings_instrument
import com.pandulapeter.campfire.presentation.ui.backing.BackingTrackLevel
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.metronome.VolumeSlider
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSubsection

/**
 * What a track's head opens: Move up and Move down among the style's tracks where it has another to pass, its Volume section, mute, solo, and the level (heard from the next beat, never written
 * into the style), its Steps section ([TrackStepActions], each action closing the sheet so that its result is seen in the
 * grid at once), then the instrument it plays on (written into the draft's style) and its fill's switch, with Remove in
 * the header where the style keeps another track. Nothing to save: every change is made as it is picked, so the close
 * button only closes it.
 *
 * @param instrument The instrument the track plays on, or null for one Campfire does not play, which none of the
 *   choices is until one is picked. Its choices are kept for that one, so that a mistyped header stays fixable.
 * @param isFillOn Whether the track has a fill ([withFill]), or null where it can have none: a fill, which plays its
 *   track's instrument and so offers no instrument either, and a track the grid cannot edit.
 * @param stamp The track's current value, the value strip's, or null for a track the grid cannot edit, which has no
 *   Steps section.
 * @param isLocked Whether read only mode locks the style, which leaves the Volume section alone, the mix being no part of it.
 */
@Composable
internal fun BackingTrackSheet(
    title: String,
    level: BackingTrackLevel,
    instrument: BackingInstrument?,
    isFill: Boolean,
    isFillOn: Boolean?,
    canRemove: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    stamp: BackingStep?,
    isLocked: Boolean,
    canStampEveryBeat: Boolean,
    onTrackMoved: (isUp: Boolean) -> Unit,
    onLevelChanged: (BackingTrackLevel) -> Unit,
    onInstrumentPicked: (BackingInstrument) -> Unit,
    onFillChanged: (Boolean) -> Unit,
    onStepsFilled: (isEveryBeat: Boolean) -> Unit,
    onStepsCleared: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) = CampfireBottomSheet(
    title = title,
    actions = if (canRemove && !isLocked) {
        { close ->
            SheetRemoveButton(onRemove = onRemove, close = close)
        }
    } else {
        null
    },
    onDismiss = onDismiss,
) { contentPadding ->
    CountAsOverlay()
    val sheet = this
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .fadingTopEdge(scrollState, sheetContainerColor())
            .bounceVerticalScroll(scrollState)
            .padding(contentPadding)
            .padding(bottom = 16.dp),
    ) {
        if (!isLocked && (canMoveUp || canMoveDown)) TrackMoveActions(canMoveUp = canMoveUp, canMoveDown = canMoveDown, onMoved = onTrackMoved)
        SettingsSectionTitle(text = stringResource(Res.string.metronome_volume))
        SwitchListItem(
            title = stringResource(Res.string.backing_track_mute),
            isChecked = level.isMuted,
            onCheckedChange = { onLevelChanged(level.copy(isMuted = it)) },
        )
        SwitchListItem(
            title = stringResource(Res.string.backing_track_solo),
            isChecked = level.isSoloed,
            onCheckedChange = { onLevelChanged(level.copy(isSoloed = it)) },
        )
        val levelLabel = stringResource(Res.string.backing_track_level)
        SettingsSubsection(title = levelLabel) {
            VolumeSlider(
                volume = level.volume,
                onVolumeChanged = { onLevelChanged(level.copy(volume = it)) },
                label = levelLabel,
            )
        }
        // What is left is written into the style.
        if (isLocked) return@Column
        if (stamp != null) {
            TrackStepActions(
                stamp = stamp,
                instrument = instrument,
                canStampEveryBeat = canStampEveryBeat,
                onFilled = { isEveryBeat ->
                    onStepsFilled(isEveryBeat)
                    sheet.close()
                },
                onCleared = {
                    onStepsCleared()
                    sheet.close()
                },
            )
        }
        if (!isFill) {
            InstrumentChoices(instrument = instrument, onInstrumentPicked = onInstrumentPicked)
        }
        if (isFillOn != null) {
            SwitchListItem(
                modifier = Modifier.padding(top = 8.dp),
                title = stringResource(Res.string.backing_track_fill_switch),
                isChecked = isFillOn,
                onCheckedChange = onFillChanged,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackMoveActions(canMoveUp: Boolean, canMoveDown: Boolean, onMoved: (isUp: Boolean) -> Unit) = FlowRow(
    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    SectionAction(icon = Res.drawable.ic_move_up, label = Res.string.setlists_move_up, isEnabled = canMoveUp, onClick = { onMoved(true) })
    SectionAction(icon = Res.drawable.ic_move_down, label = Res.string.setlists_move_down, isEnabled = canMoveDown, onClick = { onMoved(false) })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstrumentChoices(instrument: BackingInstrument?, onInstrumentPicked: (BackingInstrument) -> Unit) {
    SettingsSectionTitle(text = stringResource(Res.string.settings_instrument))
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BackingInstrument.entries.forEach { choice ->
            SelectableChip(
                isSelected = choice == instrument,
                role = Role.RadioButton,
                onClick = { if (choice != instrument) onInstrumentPicked(choice) },
            ) { contentColor ->
                Text(
                    text = instrumentNameOf(choice),
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                )
            }
        }
    }
}
