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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add
import com.pandulapeter.campfire.presentation.resources.backing_add_to
import com.pandulapeter.campfire.presentation.resources.backing_go_to_part
import com.pandulapeter.campfire.presentation.resources.backing_sung_over
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_bars
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import org.jetbrains.compose.resources.painterResource

/**
 * The bars a lyric part of the song editor's Visual pane is played over, first on its head, before the play and style
 * chips a grid's head has: the bars mark and their [name] in the theme's primary color, a link to them as the name in a
 * head's note is, read as "Played over the bars of Intro"; or, where the part plays nothing ([name] null), a plus and
 * Add backing, read as "Add backing to Verse 1" ([title], the part's). One chip either way, in the style chip's outlined
 * round chip and no taller than the line, its icon and words crossfading as the backing lands: the press that added the
 * bars is seen to name them, and the style, a chip of its own after the play button, is never what Add backing turned
 * into.
 */
@Composable
internal fun BarsChip(
    modifier: Modifier = Modifier,
    name: String?,
    title: String,
    style: TextStyle,
    onClick: () -> Unit,
) {
    val description = if (name == null) textResource(Res.string.backing_add_to, title) else textResource(Res.string.backing_sung_over, name)
    CampfireTooltip(modifier = modifier, label = description) {
        StyleChipSurface(
            description = description,
            clickLabel = name?.let { textResource(Res.string.backing_go_to_part, it) },
            isSelected = null,
            onClick = onClick,
        ) {
            AnimatedContent(
                targetState = name,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
            ) { shown ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        modifier = Modifier.padding(end = 4.dp).size(lineHeightOf(style) * 0.8f),
                        painter = painterResource(if (shown == null) Res.drawable.ic_add else Res.drawable.ic_bars),
                        contentDescription = null,
                    )
                    Text(
                        text = shown ?: stringResource(Res.string.backing_add),
                        style = style,
                        color = if (shown == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
