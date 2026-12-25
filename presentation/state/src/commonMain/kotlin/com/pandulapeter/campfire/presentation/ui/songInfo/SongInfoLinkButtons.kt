/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songInfo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.isSpecified
import com.pandulapeter.campfire.chordpro.model.ChordProLink

/**
 * The song's links as [SongInfoLinkButton]s, in the order the file and the dialog that edits them give them, unlike the
 * tags and the languages, since that order is one the user chose. The rows have no gap between them: each button already
 * stands in the 48dp touch target Material keeps around it, which leaves room enough between two rows of them.
 *
 * The rows report the buttons' own height rather than that of their touch targets, which reach past them into the tile's
 * padding (nothing clips them there, so they are still hit): a tile measured by the touch targets had empty space under
 * its buttons that its title had no match for above, and the tiles could not be laid out evenly around what they show.
 */
@Composable
internal fun SongInfoLinkButtons(
    links: List<ChordProLink>,
    fontScale: Float,
    onOpenLink: (String) -> Unit,
) = FlowRow(
    modifier = Modifier.withoutTouchTargetSlack(fontScale),
    horizontalArrangement = Arrangement.spacedBy(8.dp * fontScale),
) {
    links.forEach { link ->
        SongInfoLinkButton(
            link = link,
            fontScale = fontScale,
            onClick = { onOpenLink(link.url) },
        )
    }
}

/** The height a row of [SongInfoLinkButtons] takes, which the tiles of the sheet take for their own minimum. */
internal fun songInfoLinkRowHeight(fontScale: Float): Dp = LINK_BUTTON_HEIGHT * fontScale

/** Takes the part of the touch targets that stands above the first row of buttons and below the last one out of the layout. */
@Composable
internal fun Modifier.withoutTouchTargetSlack(fontScale: Float): Modifier {
    val slack = touchTargetSlack(fontScale)
    return layout { measurable, constraints ->
        val slackPx = slack.roundToPx()
        val placeable = measurable.measure(constraints.copy(minHeight = 0))
        val height = (placeable.height - slackPx * 2).coerceAtLeast(0)
        layout(placeable.width, height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            placeable.place(0, -slackPx)
        }
    }
}

/**
 * Keeps a button that large text makes taller than its touch target as far from the ones above and below it as the
 * target keeps the others, which [withoutTouchTargetSlack] then takes out of the layout for it too.
 */
@Composable
internal fun Modifier.withTouchTargetSlack(fontScale: Float): Modifier {
    val touchTarget = LocalMinimumInteractiveComponentSize.current
    val slack = touchTargetSlack(fontScale)
    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val slackPx = if (touchTarget.isSpecified && placeable.height > touchTarget.roundToPx()) slack.roundToPx() else 0
        layout(placeable.width, placeable.height + slackPx * 2) { placeable.place(0, slackPx) }
    }
}

/** What a touch target adds above, and below, a button of [songInfoLinkRowHeight]. */
@Composable
private fun touchTargetSlack(fontScale: Float): Dp {
    val touchTarget = LocalMinimumInteractiveComponentSize.current
    return if (touchTarget.isSpecified) ((touchTarget - songInfoLinkRowHeight(fontScale)) / 2).coerceAtLeast(0.dp) else 0.dp
}

private val LINK_BUTTON_HEIGHT = 36.dp
