/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_backing
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import org.jetbrains.compose.resources.painterResource

/**
 * A groove by its [name], led by the groove mark, as song details' headings and the song editor's Visual pane name the
 * groove a part plays and list the song's grooves ([GrooveChipSurface] in its [look]). Named in full on hover and to a
 * screen reader ([description]), the chip's own name being cut short where it is long; only the name crossfades when it
 * changes.
 *
 * @param isSelected Whether it is the one picked where the chip is one of a row of choices (read as a radio button),
 *   or null where it is a button.
 */
@Composable
internal fun GrooveNameChip(
    modifier: Modifier = Modifier,
    name: String,
    look: GrooveChipLook,
    style: TextStyle,
    description: String,
    clickLabel: String?,
    isSelected: Boolean? = null,
    onClick: () -> Unit,
) = CampfireTooltip(modifier = modifier, label = description) {
    GrooveChipSurface(look = look, description = description, clickLabel = clickLabel, isSelected = isSelected, onClick = onClick) {
        // No taller than the line, so that the chip and what the song measures stay as they were; still, as the icon
        // carries no state of the player.
        Icon(
            modifier = Modifier.padding(end = 4.dp).size(lineHeightOf(style) * 0.8f),
            painter = painterResource(Res.drawable.ic_backing),
            contentDescription = null,
        )
        AnimatedContent(
            targetState = name,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
        ) { shown ->
            Text(
                text = shown,
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
