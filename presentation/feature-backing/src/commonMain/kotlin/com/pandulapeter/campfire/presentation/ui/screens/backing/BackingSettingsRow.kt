/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.resources.backing_style_none_for_meter
import com.pandulapeter.campfire.presentation.resources.metronome_time_signature
import com.pandulapeter.campfire.presentation.ui.backing.BuiltInBackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.components.RadioListItem
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.controls.TextTranspositionControls
import com.pandulapeter.campfire.presentation.ui.components.list.LIST_ITEM_KEYLINE
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import kotlin.coroutines.cancellation.CancellationException

/**
 * What the draft is played as, in one pinned row: the style, named on a pill whose dropdown offers the built-ins of the
 * grid's meter (a style picked is a copy loaded onto the draft, never a link to the built-in; its name is the file's
 * own, English for now; a built-in is marked only while the draft plays it unchanged; where none is of the meter, a
 * line in the dropdown says so); the time signature, on a pill opening the shared picker in a sheet, every pick of one
 * opening passed with it ([TimeSignatureSheetOpening]); and the key, on the editor's text transposition stepper, which
 * moves the grid with it. The style pill gives up its width first.
 */
@Composable
internal fun BackingSettingsRow(
    modifier: Modifier = Modifier,
    style: BackingStyle?,
    timeSignature: TimeSignature,
    key: String?,
    onStylePicked: (BackingStyle) -> Unit,
    onTimeSignatureChanged: (picked: TimeSignature, opening: TimeSignatureSheetOpening) -> Unit,
    onKeyMoved: (semitones: Int) -> Unit,
    contentPadding: PaddingValues,
) {
    val layoutDirection = LocalLayoutDirection.current
    var sheetOpening by remember { mutableStateOf<TimeSignatureSheetOpening?>(null) }
    sheetOpening?.let { opening ->
        BackingTimeSignatureSheet(
            timeSignature = timeSignature,
            onChange = { picked -> onTimeSignatureChanged(picked, opening) },
            onDismiss = { sheetOpening = null },
        )
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
                end = contentPadding.calculateEndPadding(layoutDirection) + 16.dp,
                top = 8.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StylePicker(
            modifier = Modifier.weight(1f, fill = false),
            style = style,
            timeSignature = timeSignature,
            onStylePicked = onStylePicked,
        )
        Spacer(modifier = Modifier.width(8.dp))
        PickerChip(
            text = timeSignature.toString(),
            onClickLabel = stringResource(Res.string.metronome_time_signature),
            onClick = { sheetOpening = TimeSignatureSheetOpening(style) },
        )
        Spacer(modifier = Modifier.width(8.dp))
        TextTranspositionControls(
            key = key,
            isEnabled = true,
            widestValues = WIDEST_KEYS,
            onTransposed = onKeyMoved,
        )
    }
}

@Composable
private fun StylePicker(
    modifier: Modifier,
    style: BackingStyle?,
    timeSignature: TimeSignature,
    onStylePicked: (BackingStyle) -> Unit,
) {
    val title = stringResource(Res.string.backing_style)
    // Null until read, so that the line saying none fits never flashes in a meter that has some.
    val builtIns by produceState<List<BackingStyle>?>(null) { value = readBuiltInStyles() }
    OverflowMenu(
        modifier = modifier,
        button = { open -> PickerChip(text = style?.name ?: title, onClickLabel = title, onClick = open) },
    ) { select ->
        SettingsSectionTitle(
            modifier = Modifier.width(MENU_WIDTH),
            text = title,
            contentPadding = PaddingValues(start = LIST_ITEM_KEYLINE, end = LIST_ITEM_KEYLINE, top = 8.dp, bottom = 4.dp),
        )
        val fitting = builtIns?.filter { it.fits(timeSignature) }.orEmpty()
        if (builtIns != null && fitting.isEmpty()) {
            Text(
                modifier = Modifier.width(MENU_WIDTH).padding(horizontal = LIST_ITEM_KEYLINE, vertical = 8.dp),
                text = stringResource(Res.string.backing_style_none_for_meter, timeSignature.toString()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        fitting.forEach { builtIn ->
            RadioListItem(
                modifier = Modifier.width(MENU_WIDTH),
                title = builtIn.name,
                // Only while the draft plays it unchanged: an edited or refitted copy marks none, and picking it resets it.
                isSelected = builtIn.normalized() == style,
                onSelected = { select { onStylePicked(builtIn) } },
            )
        }
    }
}

/** Every built-in style that reads, in the picker's order; one whose file cannot be read is left out. */
private suspend fun readBuiltInStyles() = BuiltInBackingStyles.ids.mapNotNull { id ->
    try {
        BuiltInBackingStyles.read(id)
    } catch (exception: CancellationException) {
        throw exception
    } catch (_: Exception) {
        null
    }
}

private val MENU_WIDTH = 220.dp

/** The longest keys a step can reach, a minor with an accidental, so that the key pill keeps its width between keys. */
private val WIDEST_KEYS = listOf("C#m", "D#m", "Ebm", "F#m", "G#m", "Abm", "A#m", "Bbm")
