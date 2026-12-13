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

import com.pandulapeter.campfire.presentation.ui.stylePicker.StylePill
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
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.resources.backing_style_automatic
import com.pandulapeter.campfire.presentation.resources.backing_section_name
import com.pandulapeter.campfire.presentation.resources.backing_section_repeats_written
import com.pandulapeter.campfire.presentation.resources.backing_section_times
import com.pandulapeter.campfire.presentation.resources.backing_show_in_song
import com.pandulapeter.campfire.presentation.resources.backing_show_in_song_off
import com.pandulapeter.campfire.presentation.resources.backing_songs_style
import com.pandulapeter.campfire.presentation.ui.components.SwitchListItem
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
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
 * What a section's head opens: its name (a kind, or Other, its own), who it is for ([players], a song's grid's), whether
 * the song shows it where that can be chosen,
 * its tempo and time signature (the song's own stepper and picker, [SectionTiming]), the style it plays (a pill naming
 * its [styleName], or the song's, that opens the caller's style picker, offering the styles of its meter, which is why it
 * comes after the time signature), its chords made half or twice as long ([SectionLengthControls]), how many times it plays (where its repeats are not written in its
 * bars, which it then says), Duplicate, Move up and Move down where the section can move, with
 * Remove in the header while another section is left. Nothing to save: every pick is written at once and heard from the
 * next beat, so the close button only closes it.
 *
 * @param style The name of the style it plays, or null where it plays the song's.
 * @param isSongStyleHeard Whether the song's style is what a section naming none plays: not where it is of another meter
 *   than the section's, which then plays the automatic one, as the pill says.
 * @param passes The times it plays, or null where its repeats are its own ([com.pandulapeter.campfire.chordpro.grid.GridSection.passes]).
 * @param isShown Whether the song draws and plays it by itself (not [com.pandulapeter.campfire.chordpro.grid.GridSection.isHidden]),
 *   or null where that is not offered: the Backing screen's own draft, which is no song.
 * @param timing Its tempo and time signature, and which of them are its own, or null where they are not offered: a song's
 *   grid with the Backing tracks switched off.
 * @param onStyleClicked Opens its style picker, or null where no style is offered (the Backing tracks switched off).
 * @param onTempoChanged Sets its tempo, or takes its own away where that is null.
 * @param shorterRefusal Why its chords cannot be made half as long, or null where they can; [longerRefusal] likewise.
 * @param onMoved Moves it by a place (-1 up, 1 down), or null where sections keep their order.
 */
@Composable
fun BackingSectionSheet(
    title: String,
    label: String?,
    styleName: String?,
    isSongStyleHeard: Boolean,
    passes: Int?,
    isShown: Boolean?,
    timing: SectionTiming?,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canRemove: Boolean,
    shorterRefusal: Refusal?,
    longerRefusal: Refusal?,
    onLabelChanged: (String?) -> Unit,
    onStyleClicked: (() -> Unit)?,
    onPassesChanged: (Int) -> Unit,
    onShownChanged: (Boolean) -> Unit,
    onTempoChanged: (bpm: Int?) -> Unit,
    onTimeSignatureChanged: (picked: TimeSignature, sheet: Any) -> Unit,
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
        SectionLengthControls(shorterRefusal = shorterRefusal, longerRefusal = longerRefusal, onShorter = onShorter, onLonger = onLonger)
        if (onStyleClicked != null) {
            val styleTitle = stringResource(Res.string.backing_style)
            SettingsSectionTitle(text = styleTitle)
            StylePill(
                modifier = Modifier.padding(horizontal = 16.dp),
                text = styleName ?: stringResource(if (isSongStyleHeard) Res.string.backing_songs_style else Res.string.backing_style_automatic),
                onClickLabel = styleTitle,
                onClick = onStyleClicked,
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
