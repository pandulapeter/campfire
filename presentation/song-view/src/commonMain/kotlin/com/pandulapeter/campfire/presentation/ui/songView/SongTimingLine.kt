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

import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.graphicsLayer
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.ic_metronome_body
import com.pandulapeter.campfire.presentation.resources.ic_metronome_pendulum
import com.pandulapeter.campfire.presentation.resources.song_details_timing_pick
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import org.jetbrains.compose.resources.painterResource
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.resources.song_details_time
import com.pandulapeter.campfire.presentation.resources.song_details_timing
import com.pandulapeter.campfire.presentation.localization.textResource

/**
 * How the song is played from a change of tempo or time signature on, one line in the style of the interface's own
 * sentences, as the click plays it. On song details ([LocalSongTimingPicks]) a metronome button after it sets the click
 * to it, and every line but the one the click follows is faded, so the line being played is marked without the primary
 * colour; while nothing can be picked (the backing decides) the buttons are disabled, the followed line's still drawn in
 * full, so what is played stays marked. Elsewhere it is read only.
 */
@Composable
internal fun SongTimingLine(
    modifier: Modifier = Modifier,
    timing: RenderSection.Timing,
    style: TextStyle,
) {
    val text = listOfNotNull(
        timing.tempo?.let { textResource(Res.string.song_details_tempo, it) },
        textResource(Res.string.song_details_time, timing.time),
    ).joinToString(TIMING_VALUE_SEPARATOR)
    val description = textResource(Res.string.song_details_timing, text)
    val picks = LocalSongTimingPicks.current
    if (picks == null) {
        TimingText(modifier = modifier, text = text, description = description, style = style)
        return
    }
    val index = picks.indexOf(timing)
    val isFollowed = picks.followed() == index
    val alpha by animateFloatAsState(if (isFollowed) 1f else UNFOLLOWED_ALPHA)
    val defaultColors = IconButtonDefaults.iconButtonColors()
    val disabledColor by animateColorAsState(if (isFollowed) LocalContentColor.current else defaultColors.disabledContentColor)
    Row(
        modifier = modifier.graphicsLayer { this.alpha = alpha },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TimingText(text = text, description = description, style = style)
        val label = stringResource(Res.string.song_details_timing_pick)
        CampfireIconButton(
            label = label,
            onClick = { picks.onPick(index) },
            enabled = picks.canPick(),
            colors = defaultColors.copy(disabledContentColor = disabledColor),
        ) {
            // Two layers, as the metronome mark is drawn everywhere, so the button names itself on the box holding them.
            Box(modifier = Modifier.size(MARK_SIZE).semantics { contentDescription = label }) {
                Icon(modifier = Modifier.matchParentSize(), painter = painterResource(Res.drawable.ic_metronome_body), contentDescription = null)
                Icon(modifier = Modifier.matchParentSize(), painter = painterResource(Res.drawable.ic_metronome_pendulum), contentDescription = null)
            }
        }
    }
}

@Composable
private fun TimingText(
    modifier: Modifier = Modifier,
    text: String,
    description: String,
    style: TextStyle,
) = Text(
    modifier = modifier
        .semantics { contentDescription = description }
        .padding(horizontal = 12.dp),
    text = text,
    style = style,
)

private const val TIMING_VALUE_SEPARATOR = "  •  "

/** How far the lines the click does not follow fade: marked apart without the primary colour or the disabled 38 %. */
private const val UNFOLLOWED_ALPHA = 0.6f

private val MARK_SIZE = 20.dp
