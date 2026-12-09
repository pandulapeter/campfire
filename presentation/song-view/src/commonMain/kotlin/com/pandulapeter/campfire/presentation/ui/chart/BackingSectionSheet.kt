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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove
import com.pandulapeter.campfire.presentation.resources.backing_section_name
import com.pandulapeter.campfire.presentation.resources.backing_section_name_title
import com.pandulapeter.campfire.presentation.resources.backing_section_other_name
import com.pandulapeter.campfire.presentation.resources.backing_section_repeats_written
import com.pandulapeter.campfire.presentation.resources.backing_section_times
import com.pandulapeter.campfire.presentation.resources.backing_show_in_song
import com.pandulapeter.campfire.presentation.resources.backing_show_in_song_off
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove
import com.pandulapeter.campfire.presentation.resources.duplicate
import com.pandulapeter.campfire.presentation.resources.ic_duplicate
import com.pandulapeter.campfire.presentation.resources.ic_move_down
import com.pandulapeter.campfire.presentation.resources.ic_move_up
import com.pandulapeter.campfire.presentation.resources.setlists_move_down
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import com.pandulapeter.campfire.presentation.ui.sections.SectionKindChips
import com.pandulapeter.campfire.presentation.ui.sections.SectionPickerSheet
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindOf
import com.pandulapeter.campfire.presentation.ui.sections.sectionLabelOf
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource

/**
 * What a section's head opens: its name (a kind, or Other, its own), whether the song shows it where that can be chosen,
 * its tempo and time signature (the song's own stepper and picker, [SectionTiming]), the groove it plays (a pill naming
 * its [groove], or the song's, that opens the caller's groove picker, offering the grooves of its meter, which is why it
 * comes after the time signature), how many times it plays (where its repeats are not written in its
 * bars, which it then says), Duplicate, Move up and Move down where the section can move, with
 * Remove in the header while another section is left. Nothing to save: every pick is written at once and heard from the
 * next beat, so the close button only closes it.
 *
 * @param groove The name of the groove it plays, or null where it plays the song's.
 * @param passes The times it plays, or null where its repeats are its own ([com.pandulapeter.campfire.chordpro.grid.GridSection.passes]).
 * @param isShown Whether the song draws and plays it by itself (not [com.pandulapeter.campfire.chordpro.grid.GridSection.isHidden]),
 *   or null where that is not offered: the Backing screen's own draft, which is no song.
 * @param timing Its tempo and time signature, and which of them are its own.
 * @param onTempoChanged Sets its tempo, or takes its own away where that is null.
 * @param onMoved Moves it by a place (-1 up, 1 down), or null where sections keep their order.
 */
@Composable
fun BackingSectionSheet(
    title: String,
    label: String?,
    groove: String?,
    passes: Int?,
    isShown: Boolean?,
    timing: SectionTiming,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canRemove: Boolean,
    onLabelChanged: (String?) -> Unit,
    onGrooveClicked: () -> Unit,
    onPassesChanged: (Int) -> Unit,
    onShownChanged: (Boolean) -> Unit,
    onTempoChanged: (bpm: Int?) -> Unit,
    onTimeSignatureChanged: (TimeSignature) -> Unit,
    onDuplicate: () -> Unit,
    onMoved: ((offset: Int) -> Unit)?,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) = CampfireBottomSheet(
    title = title,
    actions = if (canRemove) {
        { close ->
            SheetRemoveButton(onRemove = onRemove, close = close)
        }
    } else {
        null
    },
    onDismiss = onDismiss,
) { contentPadding ->
    CountAsOverlay()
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
        SettingsSectionTitle(text = stringResource(Res.string.backing_section_name))
        SectionNames(label = label, onLabelChanged = onLabelChanged)
        if (isShown != null) {
            SwitchListItem(
                modifier = Modifier.padding(top = 8.dp),
                title = stringResource(Res.string.backing_show_in_song),
                description = stringResource(Res.string.backing_show_in_song_off).takeUnless { isShown },
                isChecked = isShown,
                onCheckedChange = onShownChanged,
            )
        }
        SectionTimingControls(timing = timing, onTempoChanged = onTempoChanged, onTimeSignatureChanged = onTimeSignatureChanged)
        val grooveTitle = stringResource(Res.string.backing_groove)
        SettingsSectionTitle(text = grooveTitle)
        PickerChip(
            modifier = Modifier.padding(horizontal = 16.dp),
            text = groove ?: stringResource(Res.string.backing_songs_groove),
            onClickLabel = grooveTitle,
            onClick = onGrooveClicked,
        )
        SettingsSectionTitle(text = stringResource(Res.string.backing_section_times))
        if (passes == null) {
            SettingsMessage(text = stringResource(Res.string.backing_section_repeats_written))
        } else {
            SegmentedChoice(
                options = passChoicesOf(passes).map { count -> count to count.toString() },
                selected = passes,
                onSelected = onPassesChanged,
            )
        }
        SectionActions(
            canMoveUp = canMoveUp,
            canMoveDown = canMoveDown,
            onDuplicate = onDuplicate,
            onMoved = onMoved,
        )
    }
}

/**
 * The section kinds as chips, the one its label names marked ([sectionKindOf]), then Other, showing a label of the
 * player's own, which opens the shared picker ([SectionPickerSheet]) on the name. A grid has no kind of its own, so a kind
 * picked writes its name as the label, and a name typed is the label alone ([sectionLabelOf]).
 */
@Composable
private fun SectionNames(
    label: String?,
    onLabelChanged: (String?) -> Unit,
) {
    val names = sectionKindNames()
    val kind = sectionKindOf(label, names)
    var isNaming by remember { mutableStateOf(false) }
    if (isNaming) {
        SectionPickerSheet(
            title = stringResource(Res.string.backing_section_name_title),
            kind = kind,
            name = if (kind == null) label.orEmpty() else "",
            isNameFocused = true,
            onPicked = { picked, name -> onLabelChanged(sectionLabelOf(picked, name, names)) },
            onDismiss = { isNaming = false },
        )
    }
    SectionKindChips(
        modifier = Modifier.padding(horizontal = 16.dp),
        selected = kind,
        names = names,
        onSelected = { onLabelChanged(names[it]) },
    ) {
        val other = label?.takeIf { kind == null }
        SelectableChip(
            isSelected = other != null,
            role = Role.RadioButton,
            onClick = { isNaming = true },
        ) { contentColor ->
            Text(text = other ?: stringResource(Res.string.backing_section_other_name), style = MaterialTheme.typography.labelLarge, color = contentColor)
        }
    }
}

/** Duplicate, then Move up and Move down where the section can move. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SectionActions(
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onDuplicate: () -> Unit,
    onMoved: ((offset: Int) -> Unit)?,
) = FlowRow(
    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    SectionAction(icon = Res.drawable.ic_duplicate, label = Res.string.duplicate, onClick = onDuplicate)
    if (onMoved != null) {
        SectionAction(icon = Res.drawable.ic_move_up, label = Res.string.setlists_move_up, isEnabled = canMoveUp, onClick = { onMoved(-1) })
        SectionAction(icon = Res.drawable.ic_move_down, label = Res.string.setlists_move_down, isEnabled = canMoveDown, onClick = { onMoved(1) })
    }
}

@Composable
internal fun SectionAction(
    modifier: Modifier = Modifier,
    icon: DrawableResource,
    label: StringResource,
    isEnabled: Boolean = true,
    onClick: () -> Unit,
) = FilledTonalButton(modifier = modifier, enabled = isEnabled, onClick = onClick) {
    Icon(modifier = Modifier.size(18.dp), painter = painterResource(icon), contentDescription = null)
    Spacer(modifier = Modifier.width(8.dp))
    Text(stringResource(label))
}

/** The times offered: one to four, and the section's own where it plays more. */
internal fun passChoicesOf(passes: Int) = (PASS_CHOICES + passes).distinct().sorted()

private val PASS_CHOICES = listOf(1, 2, 3, 4)
