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
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_bars
import com.pandulapeter.campfire.presentation.resources.backing_offer_matching
import com.pandulapeter.campfire.presentation.resources.backing_offer_similar
import com.pandulapeter.campfire.presentation.resources.backing_sung_similar
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.songView.BarsChip
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

/**
 * The bars chip on a lyric part's head ([BarsChip]): where the part is played over bars ([playedOver]), their name, a
 * press taking the page to them; where it plays nothing and can be given backing ([offer]), Add backing. That takes the
 * bars the part's chords match where there is one, else new bars where the song holds none to offer; otherwise it opens
 * a dropdown ([BarsMenuEntries]).
 */
@Composable
internal fun BarsMenu(
    modifier: Modifier = Modifier,
    playedOver: PlayedOverBars?,
    offer: BackingOffer?,
    title: String,
    style: TextStyle,
) {
    val jumps = LocalPartJumps.current
    val scope = rememberCoroutineScope()
    OverflowMenu(
        modifier = modifier,
        button = { open ->
            val only = offer?.bars?.singleOrNull { it.isMatching }
            BarsChip(
                name = playedOver?.title,
                title = title,
                style = style,
                onClick = when {
                    playedOver != null -> { { if (jumps != null) scope.launch { jumps.jumpTo(playedOver.grid) } } }
                    offer == null -> { {} }
                    offer.bars.isEmpty() -> offer.onNewBars
                    only != null -> { { offer.onBarsTaken(only.environment) } }
                    else -> open
                },
            )
        },
    ) { select -> if (playedOver == null && offer != null) BarsMenuEntries(offer = offer, select = select) }
}

/**
 * What Add backing offers, said once over each group rather than on every entry: under "Bars with this part’s chords",
 * the bars the part's chords match, their names in the theme's primary color, the one pick it almost always is; New
 * bars where none match (they would play the matching bars anyway); then, past a divider and "Bars with similar chords",
 * the bars that come close, in the plain color, each saying how many chords differ.
 */
@Composable
private fun BarsMenuEntries(offer: BackingOffer, select: (action: () -> Unit) -> Unit) {
    val (matching, close) = offer.bars.partition { it.isMatching }
    if (matching.isNotEmpty()) {
        MenuLabel(text = stringResource(Res.string.backing_offer_matching))
        matching.forEach { bars ->
            CampfireMenuItem(
                text = { Text(text = bars.title, color = MaterialTheme.colorScheme.primary) },
                onClick = { select { offer.onBarsTaken(bars.environment) } },
            )
        }
    }
    if (offer.isNewBarsOffered) {
        CampfireMenuItem(
            text = { Text(text = stringResource(Res.string.backing_new_bars)) },
            leadingIcon = { Icon(painter = painterResource(Res.drawable.ic_add), contentDescription = null) },
            onClick = { select(offer.onNewBars) },
        )
    }
    if (close.isNotEmpty()) {
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        MenuLabel(text = stringResource(Res.string.backing_offer_similar))
        close.forEach { bars ->
            CampfireMenuItem(
                text = {
                    Column {
                        Text(text = bars.title)
                        bars.differences?.let {
                            Text(
                                text = pluralTextResource(Res.plurals.backing_sung_similar, it, it.toString()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                onClick = { select { offer.onBarsTaken(bars.environment) } },
            )
        }
    }
}

/** A quiet line over a group of a menu's entries, no entry itself, starting where their text does. */
@Composable
private fun MenuLabel(text: String) = Text(
    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
    text = text,
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)
