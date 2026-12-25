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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_new_bars
import com.pandulapeter.campfire.presentation.resources.backing_offer_matching
import com.pandulapeter.campfire.presentation.resources.backing_offer_similar
import com.pandulapeter.campfire.presentation.resources.backing_sung_similar
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.components.WholeWordText
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.songView.AddBackingChip
import org.jetbrains.compose.resources.painterResource

/**
 * Add backing under a part's head ([AddBackingChip]): it takes the bars the part's chords match where there is one, else
 * new bars where the song holds none to offer; otherwise it opens a dropdown ([BarsMenuEntries]). New bars are named
 * first ([NewBarsNameSheet], on [title]).
 */
@Composable
internal fun AddBackingMenu(
    modifier: Modifier = Modifier,
    offer: BackingOffer,
    title: String,
    style: TextStyle,
) {
    var isNaming by rememberSaveable { mutableStateOf(false) }
    if (isNaming) {
        NewBarsNameSheet(name = title, onNamed = offer.onNewBars, onDismiss = { isNaming = false })
    }
    OverflowMenu(
        modifier = modifier,
        button = { open ->
            AddBackingChip(
                title = title,
                style = style,
                onClick = {
                    val bars = offer.bars()
                    val only = bars.singleOrNull { it.isMatching }
                    when {
                        bars.isEmpty() -> isNaming = true
                        only != null -> offer.onBarsTaken(only.environment)
                        else -> open()
                    }
                },
            )
        },
    ) { select -> BarsMenuEntries(offer = offer, select = select, onNewBars = { isNaming = true }) }
}

/**
 * What Add backing offers, said once over each group rather than on every entry: under "Bars with this part’s chords",
 * the bars the part's chords match, their names in the theme's primary color, the one pick it almost always is; New
 * bars where none match (they would play the matching bars anyway); then, past a divider and "Bars with similar chords",
 * the bars that come close, in the plain color, each saying how many chords differ.
 */
@Composable
private fun BarsMenuEntries(offer: BackingOffer, select: (action: () -> Unit) -> Unit, onNewBars: () -> Unit) {
    val (matching, close) = offer.bars().partition { it.isMatching }
    if (matching.isNotEmpty()) {
        MenuLabel(text = stringResource(Res.string.backing_offer_matching))
        matching.forEach { bars ->
            CampfireMenuItem(
                text = { WholeWordText(text = bars.title, color = MaterialTheme.colorScheme.primary) },
                onClick = { select { offer.onBarsTaken(bars.environment) } },
            )
        }
    }
    if (matching.isEmpty()) {
        CampfireMenuItem(
            text = stringResource(Res.string.backing_new_bars),
            leadingIcon = { Icon(painter = painterResource(Res.drawable.ic_add), contentDescription = null) },
            onClick = { select(onNewBars) },
        )
    }
    if (close.isNotEmpty()) {
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        MenuLabel(text = stringResource(Res.string.backing_offer_similar))
        close.forEach { bars ->
            CampfireMenuItem(
                text = {
                    Column {
                        WholeWordText(text = bars.title)
                        bars.differences?.let {
                            WholeWordText(
                                text = pluralTextResource(Res.plurals.backing_sung_similar, it, it.grouped()),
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
