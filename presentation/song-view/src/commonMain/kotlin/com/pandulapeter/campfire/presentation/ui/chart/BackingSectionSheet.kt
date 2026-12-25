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

import com.pandulapeter.campfire.chordpro.grid.ChordProGridLengths.Refusal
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
import com.pandulapeter.campfire.presentation.resources.backing_section_repeats_written
import com.pandulapeter.campfire.presentation.resources.backing_section_times
import com.pandulapeter.campfire.presentation.resources.backing_show_in_song
import com.pandulapeter.campfire.presentation.resources.backing_show_in_song_off
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.LocalIsSheetClosing
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource

/**
 * What a section's head opens: its name (typed in place, a kind's chip filling it, [SectionNames]), who it is for
 * ([players], a song's grid's), whether the song shows it where that can be chosen,
 * its tempo and time signature (the song's own stepper and picker, [SectionTiming]), its chords made half or twice as
 * long ([SectionLengthControls]), how many times it plays (where its repeats are not written in its bars, which it then
 * says), Duplicate, closing the sheet over the copy, Move up and Move down where the section can move, with Remove in the
 * header while another section is left. No style: the Backing screen's chart plays the one its Style part picks, and a song's part picks its own from
 * the style chip on its head. Nothing to save: every pick is written at once and heard from the next beat, so the close
 * button only closes it.
 *
 * @param passes The times it plays, or null where its repeats are its own ([com.pandulapeter.campfire.chordpro.grid.GridSection.passes]).
 * @param isShown Whether the song draws and plays it by itself (not [com.pandulapeter.campfire.chordpro.grid.GridSection.isHidden]),
 *   or null where that is not offered: the Backing screen's own draft, which is no song.
 * @param timing Its tempo and time signature, and which of them are its own, or null where they are not offered: a song's
 *   grid with the Backing tracks switched off.
 * @param onTempoChanged Sets its tempo, or takes its own away where that is null.
 * @param onTimeSignatureChanged Sets its meter, or null where it has none of its own to pick: the Backing screen's chart
 *   has one time signature, so a section's `{time}` written already plays as written but is not offered.
 * @param shorterRefusal Why its chords cannot be made half as long, or null where they can; [longerRefusal] likewise.
 * @param onMoved Moves it by a place (-1 up, 1 down), or null where sections keep their order.
 */
@Composable
fun BackingSectionSheet(
    title: String,
    label: String?,
    passes: Int?,
    isShown: Boolean?,
    timing: SectionTiming?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canRemove: Boolean,
    shorterRefusal: Refusal?,
    longerRefusal: Refusal?,
    onLabelChanged: (String?) -> Unit,
    onLabelTyped: (String?) -> Unit,
    onPassesChanged: (Int) -> Unit,
    onShownChanged: (Boolean) -> Unit,
    onTempoChanged: (bpm: Int?) -> Unit,
    onTimeSignatureChanged: ((picked: TimeSignature, sheet: Any) -> Unit)?,
    onShorter: () -> Unit,
    onLonger: () -> Unit,
    onDuplicate: () -> Unit,
    onMoved: ((offset: Int) -> Unit)?,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
    players: (@Composable () -> Unit)?,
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
        SectionNames(label = label, onLabelChanged = onLabelChanged, onLabelTyped = onLabelTyped)
        players?.invoke()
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
        // A length changed shows only in the bars under the sheet, which on a phone it covers: it closes over them, and
        // its host flashes them once it has slid out.
        SectionLengthControls(
            shorterRefusal = shorterRefusal,
            longerRefusal = longerRefusal,
            onShorter = {
                onShorter()
                sheet.close()
            },
            onLonger = {
                onLonger()
                sheet.close()
            },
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
            onDuplicate = { onDuplicate().also { sheet.close() } },
            onMoved = onMoved,
        )
    }
}

/** An action of a sheet as a pill, pressed once where it closes the sheet, which stays tappable while it slides out. */
@Composable
internal fun SectionAction(
    modifier: Modifier = Modifier,
    icon: DrawableResource,
    label: StringResource,
    isEnabled: Boolean = true,
    onClick: () -> Unit,
) {
    val isClosing = LocalIsSheetClosing.current
    FilledTonalButton(modifier = modifier, enabled = isEnabled, onClick = { if (!isClosing()) onClick() }) {
        Icon(modifier = Modifier.size(18.dp), painter = painterResource(icon), contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(label))
    }
}

/** The times offered: one to four, and the section's own where it plays more. */
internal fun passChoicesOf(passes: Int) = (PASS_CHOICES + passes).distinct().sorted()

private val PASS_CHOICES = listOf(1, 2, 3, 4)
