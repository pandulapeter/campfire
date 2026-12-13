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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_bars
import com.pandulapeter.campfire.presentation.resources.backing_play_over
import com.pandulapeter.campfire.presentation.resources.backing_sung_matching
import com.pandulapeter.campfire.presentation.resources.backing_sung_similar
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.songView.AddBackingChip
import org.jetbrains.compose.resources.painterResource

/**
 * Add backing on a part's head ([AddBackingChip]): where the song holds bars it could be played over
 * ([BackingOffer.bars]), a dropdown offering each first ("Play over the bars of Organ solo", saying under it that it has
 * the part's chords, else how many differ), then new bars where none match; a single choice is taken at once, as a
 * dropdown of one would be no choice.
 */
@Composable
internal fun AddBackingMenu(
    modifier: Modifier = Modifier,
    offer: BackingOffer,
    title: String,
    style: TextStyle,
) = OverflowMenu(
    modifier = modifier,
    button = { open ->
        val only = offer.bars.singleOrNull()?.takeUnless { offer.isNewBarsOffered }
        AddBackingChip(
            title = title,
            style = style,
            onClick = when {
                offer.bars.isEmpty() -> offer.onNewBars
                only != null -> { { offer.onBarsTaken(only.environment) } }
                else -> open
            },
        )
    },
) { select ->
    val matching = stringResource(Res.string.backing_sung_matching)
    offer.bars.forEach { bars ->
        CampfireMenuItem(
            text = {
                Column {
                    Text(text = textResource(Res.string.backing_play_over, bars.title))
                    Text(
                        text = bars.differences?.let { pluralTextResource(Res.plurals.backing_sung_similar, it, it.toString()) } ?: matching,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            onClick = { select { offer.onBarsTaken(bars.environment) } },
        )
    }
    if (offer.isNewBarsOffered) {
        CampfireMenuItem(
            text = { Text(text = stringResource(Res.string.backing_new_bars)) },
            leadingIcon = { Icon(painter = painterResource(Res.drawable.ic_add), contentDescription = null) },
            onClick = { select(offer.onNewBars) },
        )
    }
}
