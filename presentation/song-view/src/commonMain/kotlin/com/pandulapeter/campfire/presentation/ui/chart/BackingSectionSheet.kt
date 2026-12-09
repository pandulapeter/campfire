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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove
import com.pandulapeter.campfire.presentation.resources.backing_groove_automatic
import com.pandulapeter.campfire.presentation.resources.backing_section_name
import com.pandulapeter.campfire.presentation.resources.backing_section_repeats_written
import com.pandulapeter.campfire.presentation.resources.backing_section_times
import com.pandulapeter.campfire.presentation.resources.backing_show_in_song
import com.pandulapeter.campfire.presentation.resources.backing_show_in_song_off
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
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
 * @param isSongGrooveHeard Whether the song's groove is what a section naming none plays: not where it is of another meter
 *   than the section's, which then plays the automatic one, as the pill says.
 * @param passes The times it plays, or null where its repeats are its own ([com.pandulapeter.campfire.chordpro.grid.GridSection.passes]).
 * @param isShown Whether the song draws and plays it by itself (not [com.pandulapeter.campfire.chordpro.grid.GridSection.isHidden]),
 *   or null where that is not offered: the Backing screen's own draft, which is no song.
 * @param timing Its tempo and time signature, and which of them are its own, or null where they are not offered: a song's
 *   grid with the Backing tracks switched off.
 * @param onGrooveClicked Opens its groove picker, or null where no groove is offered (the Backing tracks switched off).
 * @param onTempoChanged Sets its tempo, or takes its own away where that is null.
 * @param onMoved Moves it by a place (-1 up, 1 down), or null where sections keep their order.
 */
@Composable
fun BackingSectionSheet(
    title: String,
    label: String?,
    groove: String?,
    isSongGrooveHeard: Boolean,
    passes: Int?,
    isShown: Boolean?,
    timing: SectionTiming?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canRemove: Boolean,
    onLabelChanged: (String?) -> Unit,
    onGrooveClicked: (() -> Unit)?,
    onPassesChanged: (Int) -> Unit,
    onShownChanged: (Boolean) -> Unit,
    onTempoChanged: (bpm: Int?) -> Unit,
    onTimeSignatureChanged: (picked: TimeSignature, sheet: Any) -> Unit,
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
        if (timing != null) {
            SectionTimingControls(timing = timing, onTempoChanged = onTempoChanged, onTimeSignatureChanged = onTimeSignatureChanged)
        }
        if (onGrooveClicked != null) {
            val grooveTitle = stringResource(Res.string.backing_groove)
            SettingsSectionTitle(text = grooveTitle)
            PickerChip(
                modifier = Modifier.padding(horizontal = 16.dp),
                text = groove ?: stringResource(if (isSongGrooveHeard) Res.string.backing_songs_groove else Res.string.backing_groove_automatic),
                onClickLabel = grooveTitle,
                onClick = onGrooveClicked,
            )
        }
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
