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
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_style_heard
import com.pandulapeter.campfire.presentation.resources.ic_backing
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit
import org.jetbrains.compose.resources.painterResource

/**
 * A style by its [name], led by the style mark, as song details' headings and the song editor's Visual pane name the
 * style a part plays and list the song's styles ([StyleChipSurface]). Named in full on hover and to a
 * screen reader ([description]), the chip's own name being cut short where it is long; only the name crossfades when it
 * changes.
 *
 * @param isSelected Whether it is the one picked where the chip is one of a row of choices (read as a radio button),
 *   or null where it is a button.
 * @param isHeard Whether the backing plays this style at the moment: a dot in the accent in the style mark's place,
 *   "Playing" to a screen reader.
 */
@Composable
internal fun StyleNameChip(
    modifier: Modifier = Modifier,
    name: String,
    style: TextStyle,
    description: String,
    clickLabel: String?,
    isSelected: Boolean? = null,
    isHeard: Boolean = false,
    onClick: () -> Unit,
) = CampfireTooltip(modifier = modifier, label = description) {
    val heardDescription = stringResource(Res.string.backing_style_heard)
    StyleChipSurface(
        modifier = Modifier.semantics { if (isHeard) stateDescription = heardDescription },
        description = description,
        clickLabel = clickLabel,
        isSelected = isSelected,
        onClick = onClick,
    ) {
        // No taller than the line, so that the chip and what the song measures stay as they were; the dot marking the
        // style heard takes the icon's place rather than a place of its own, so that no chip widens as the song plays on.
        Crossfade(modifier = Modifier.padding(end = 4.dp).size(lineHeightOf(style) * 0.8f), targetState = isHeard) { isShownHeard ->
            if (isShownHeard) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Box(modifier = Modifier.size(HEARD_DOT_SIZE).background(MaterialTheme.colorScheme.primary, CircleShape))
                }
            } else {
                Icon(
                    modifier = Modifier.fillMaxSize(),
                    painter = painterResource(Res.drawable.ic_backing),
                    contentDescription = null,
                )
            }
        }
        AnimatedContent(
            targetState = name,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
        ) { shown ->
            Text(
                text = shown,
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = style.fontSize.shrinkToFit(),
            )
        }
    }
}

private val HEARD_DOT_SIZE = 8.dp
