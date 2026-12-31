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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_chords
import com.pandulapeter.campfire.presentation.resources.song_editor_players
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.players.PlayerChoiceItems
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.whileSheetIsOpen
import com.pandulapeter.campfire.presentation.ui.players.isWrittenFor
import com.pandulapeter.campfire.presentation.ui.players.playerChoices
import org.jetbrains.compose.resources.painterResource

/**
 * Who a part is for on its Visual sheet, the quick buttons' Who it’s for menu as a pill: the choice its start line's selector
 * ([written]) makes (the selector as written where it makes none, a negated one or an instrument Campfire does not
 * know), opening the same choices ([PlayerChoiceItems]), a pick written at once ([onPicked]).
 */
@Composable
internal fun VisualPartPlayers(
    written: String?,
    onPicked: (selector: String?) -> Unit,
) = FlowRow(
    // The pill goes under its title where the two do not fit beside each other, rather than being cut short.
    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    val whileOpen = whileSheetIsOpen()
    val title = stringResource(Res.string.song_editor_players)
    val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
    Text(modifier = placement, text = title, style = MaterialTheme.typography.titleSmall)
    val current = playerChoices().firstOrNull { isWrittenFor(written, it.selector) }?.label ?: written.orEmpty()
    OverflowMenu(
        modifier = placement,
        button = { open ->
            PickerChip(
                text = current,
                onClickLabel = title,
                icon = painterResource(Res.drawable.ic_chords),
                onClick = open,
            )
        },
    ) { select ->
        PlayerChoiceItems(written = written, isFocusable = true, select = select, onPicked = { selector -> whileOpen { onPicked(selector) } })
    }
}
