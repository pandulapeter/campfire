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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.ui.backing.BuiltInBackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.components.RadioListItem
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.list.LIST_ITEM_KEYLINE
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import kotlin.coroutines.cancellation.CancellationException

/**
 * The style the draft plays, named on a pill whose dropdown offers the built-ins of the grid's meter, and the bar of a
 * longer pattern the grid shows. A style picked is a copy loaded onto the draft, never a link to the built-in. Its name
 * is the file's own, English for now.
 */
@Composable
internal fun BackingStyleRow(
    modifier: Modifier = Modifier,
    style: BackingStyle?,
    timeSignature: TimeSignature,
    bars: Int,
    shownBar: Int,
    onStylePicked: (BackingStyle) -> Unit,
    onBarShown: (Int) -> Unit,
    contentPadding: PaddingValues,
) {
    val layoutDirection = LocalLayoutDirection.current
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
        if (bars > 1) {
            Spacer(modifier = Modifier.width(12.dp))
            SegmentedChoice(
                modifier = Modifier.width(BAR_CHOICE_WIDTH * bars),
                options = (0 until bars).map { it to stringResource(Res.string.backing_bar, it + 1) },
                selected = shownBar,
                shouldApplyPadding = false,
                onSelected = onBarShown,
            )
        }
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
    val builtIns by produceState(emptyList<BackingStyle>()) { value = readBuiltInStyles() }
    OverflowMenu(
        modifier = modifier,
        button = { open -> PickerChip(text = style?.name ?: title, onClickLabel = title, onClick = open) },
    ) { select ->
        SettingsSectionTitle(
            modifier = Modifier.width(MENU_WIDTH),
            text = title,
            contentPadding = PaddingValues(start = LIST_ITEM_KEYLINE, end = LIST_ITEM_KEYLINE, top = 8.dp, bottom = 4.dp),
        )
        builtIns.filter { it.fits(timeSignature) }.forEach { builtIn ->
            RadioListItem(
                modifier = Modifier.width(MENU_WIDTH),
                title = builtIn.name,
                isSelected = builtIn.name == style?.name,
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
private val BAR_CHOICE_WIDTH = 88.dp
