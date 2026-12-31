/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockChanges
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Change
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_subtract
import com.pandulapeter.campfire.presentation.resources.library_key_down
import com.pandulapeter.campfire.presentation.resources.library_key_up
import com.pandulapeter.campfire.presentation.resources.visual_change_chord_color_ends
import com.pandulapeter.campfire.presentation.resources.visual_change_text_color_ends
import com.pandulapeter.campfire.presentation.ui.chart.SheetRemoveButton
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.CHORDPRO_COLOR_NAMES
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.components.controls.Stepper
import com.pandulapeter.campfire.presentation.ui.components.controls.TimeSignaturePicker
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.whileSheetIsOpen
import com.pandulapeter.campfire.presentation.ui.metronome.TempoStepper
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource

/**
 * A change's sheet on the Visual pane, titled for what it sets ([changeTitleOf]), holding the control the app has for
 * that value: a tempo's stepper (`TempoStepper`), the time signature picker, a key change's semitones or a key on a
 * semitone stepper, a colour among the quick buttons' nine. Each pick is written at once ([onValue], nothing to save), and
 * Remove in the header takes the change out ([onRemove]).
 */
@Composable
internal fun VisualChangeSheet(
    change: Change,
    notation: ChordNotation,
    onValue: (String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) = CampfireBottomSheet(
    title = changeTitleOf(change.setting),
    actions = { close -> SheetRemoveButton(onRemove = onRemove, close = close) },
    onDismiss = onDismiss,
) { contentPadding ->
    CountAsOverlay()
    val whileOpen = whileSheetIsOpen()
    val onPicked = { value: String -> whileOpen { onValue(value) } }
    when (change.setting) {
        Change.Setting.TEMPO -> {
            val bpm = MetronomePattern.coerceBpm(ChordProTempo.parse(change.value) ?: MetronomePattern.DEFAULT_BPM)
            TempoStepper(
                modifier = Modifier.padding(contentPadding).padding(horizontal = 16.dp, vertical = 8.dp),
                bpm = bpm,
                isDefault = true,
                onStep = { delta -> onPicked(MetronomePattern.coerceBpm(bpm + delta).toString()) },
                // Also what was typed before the sheet began to close, which the field hands over as it goes.
                onSet = { onValue(MetronomePattern.coerceBpm(it).toString()) },
                onReset = null,
            )
        }
        Change.Setting.TIME -> ChangeTimeSignature(contentPadding = contentPadding, timeSignature = timeSignatureOf(change.value) ?: TimeSignature.COMMON_TIME, onValue = onPicked)
        Change.Setting.KEY_CHANGE -> {
            val semitones = ChordProBlockChanges.semitonesOf(change.value) ?: 0
            SemitoneStepper(
                modifier = Modifier.padding(contentPadding).padding(horizontal = 16.dp, vertical = 8.dp),
                value = change.value,
                isDefault = semitones == 0,
                canDecrease = semitones > -MAX_SEMITONES,
                canIncrease = semitones < MAX_SEMITONES,
                onStep = { delta -> onPicked(ChordProBlockChanges.semitonesValueOf(semitones + delta)) },
            )
        }
        Change.Setting.KEY -> SemitoneStepper(
            modifier = Modifier.padding(contentPadding).padding(horizontal = 16.dp, vertical = 8.dp),
            value = ChordProNotation.shownName(change.value, notation),
            isDefault = true,
            canDecrease = true,
            canIncrease = true,
            onStep = { delta -> onPicked(ChordProBlockChanges.keyStepped(change.value, delta)) },
        )
        Change.Setting.TEXT_COLOR, Change.Setting.CHORD_COLOR -> ChangeColors(
            modifier = Modifier.padding(contentPadding).padding(horizontal = 16.dp, vertical = 8.dp),
            endName = when (change.setting) {
                Change.Setting.TEXT_COLOR -> Res.string.visual_change_text_color_ends
                else -> Res.string.visual_change_chord_color_ends
            },
            selected = change.value,
            onSelected = onPicked,
        )
    }
}

/** A time signature change's value on the picker the song's meter is set with, scrolling where the sheet is short. */
@Composable
private fun ColumnScope.ChangeTimeSignature(contentPadding: PaddingValues, timeSignature: TimeSignature, onValue: (String) -> Unit) {
    val scrollState = rememberScrollState()
    TimeSignaturePicker(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .fadingTopEdge(scrollState, sheetContainerColor())
            .bounceVerticalScroll(scrollState)
            .padding(contentPadding)
            .padding(vertical = 8.dp),
        timeSignature = timeSignature,
        onChange = { onValue(it.toString()) },
    )
}

/** A key change's semitones, or a key, stepped a semitone at a time, as the editor's transposition is. */
@Composable
private fun SemitoneStepper(modifier: Modifier, value: String, isDefault: Boolean, canDecrease: Boolean, canIncrease: Boolean, onStep: (Int) -> Unit) = Stepper(
    modifier = modifier,
    value = value,
    isDefault = isDefault,
    decreaseIcon = painterResource(Res.drawable.ic_subtract),
    decreaseLabel = stringResource(Res.string.library_key_down),
    canDecrease = canDecrease,
    onDecrease = { onStep(-1) },
    increaseIcon = painterResource(Res.drawable.ic_add),
    increaseLabel = stringResource(Res.string.library_key_up),
    canIncrease = canIncrease,
    onIncrease = { onStep(1) },
    resetLabel = null,
    onReset = null,
)

/**
 * A colour change's colour among the quick buttons' nine, in one radio group, the one [selected] names marked; first among
 * them the colour's end ([endName], a directive naming none), so that an end opened stays one unless a colour is picked,
 * and a colour can be made the end of the one before it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChangeColors(modifier: Modifier, endName: StringResource, selected: String, onSelected: (String) -> Unit) = FlowRow(
    modifier = modifier.fillMaxWidth().selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    (listOf(endName to "") + CHORDPRO_COLOR_NAMES).forEach { (name, color) ->
        val isSelected = color.equals(selected, ignoreCase = true)
        SelectableChip(isSelected = isSelected, role = Role.RadioButton, onClick = { if (!isSelected) onSelected(color) }) { contentColor ->
            Text(text = stringResource(name), style = MaterialTheme.typography.labelLarge, color = contentColor)
        }
    }
}

/** The furthest a key change steps either way: an octave less a semitone, as far as a key can move. */
private const val MAX_SEMITONES = 11
