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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_style_automatic
import com.pandulapeter.campfire.presentation.resources.song_details_backing_style
import com.pandulapeter.campfire.presentation.resources.song_details_backing_style_choose
import com.pandulapeter.campfire.presentation.ui.backing.SongGridStyle

/**
 * What stands after a grid's heading, a lyric section's sung over a grid, or a tab's ([LocalGridBacking]): play of the
 * song's backing from the heading's section (a tab the song does not play loops alone), or stop where that section is
 * the one heard (none where the backing cannot play it, [GridBacking.isPlayable]), its mark also the wait for the first
 * bar (the count-in's beat), and on the editor's Visual pane the style the section plays, which opens the song's styles
 * for it ([GridBacking.onStyleSelected]; song details only plays). Both are chips no taller than the heading they stand
 * beside, so the section is as tall with them as without them and the song takes no page more; they come and go
 * travelling sideways. A tune's heading whose song's tunes are still to be heard ([LocalTunesPending]) holds the play
 * chip's place with one that cannot be pressed yet ([PendingPlayChip]).
 *
 * The chips are the same beside every heading: a card's title, a line of text alone, keeps room for them
 * ([backingChipHeight]) whether they are there or not.
 *
 * @param place What the heading plays ([headedBackingPlace]), the style of a grid's first one named; null for a heading
 *   of nothing played, which shows nothing.
 */
@Composable
internal fun GridBackingControls(
    modifier: Modifier = Modifier,
    place: BackingPlace?,
    style: TextStyle,
) {
    val backing = LocalGridBacking.current
    val gridStyle = place?.let { backing?.styleOf(it) }
    val isPending = gridStyle == null && place is BackingPlace.Tune && LocalTunesPending.current
    AnimatedVisibility(
        modifier = modifier,
        visible = (backing != null && gridStyle != null) || isPending,
        enter = fadeIn() + expandHorizontally(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()),
        exit = fadeOut() + shrinkHorizontally(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()),
    ) {
        // Kept while it leaves, so that it leaves as it was rather than as nothing.
        val shownBacking = remember { LastShown<GridBacking>() }.keep(backing)
        val shownStyle = remember { LastShown<SongGridStyle>() }.keep(gridStyle)
        val shownPlace = remember { LastShown<BackingPlace>() }.keep(place) ?: return@AnimatedVisibility
        // A tune never heard has only ever waited: it waits, and leaves where its song turns out not to play it, as it was.
        if (shownBacking == null || shownStyle == null) {
            PendingPlayChip(modifier = Modifier.padding(start = CHIP_GAP), style = style)
            return@AnimatedVisibility
        }
        Row(
            modifier = Modifier.padding(start = CHIP_GAP),
            horizontalArrangement = Arrangement.spacedBy(CHIP_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (shownBacking.isPlayable(shownPlace)) BackingPlayChip(backing = shownBacking, place = shownPlace, style = style)
            val onStyleSelected = shownBacking.onStyleSelected
            AnimatedVisibility(
                visible = onStyleSelected != null && place != null,
                enter = fadeIn() + expandHorizontally(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()),
                exit = fadeOut() + shrinkHorizontally(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()),
            ) {
                StyleChip(
                    gridStyle = shownStyle,
                    style = style,
                    onClick = { onStyleSelected?.invoke(shownPlace) },
                )
            }
        }
    }
}

/**
 * The style a grid's, a tab's, or a tune's section plays, by name ("Automatic" where neither it nor the song names one
 * that plays), drawn alike whether the section names it or plays the song's.
 */
@Composable
private fun StyleChip(
    gridStyle: SongGridStyle,
    style: TextStyle,
    onClick: () -> Unit,
) {
    val name = gridStyle.name ?: stringResource(Res.string.backing_style_automatic)
    StyleNameChip(
        name = name,
        style = style,
        description = textResource(Res.string.song_details_backing_style, name),
        clickLabel = stringResource(Res.string.song_details_backing_style_choose),
        onClick = onClick,
    )
}

/**
 * How tall the chips stand beside a heading in [style]: a heading lower than that (a card's title) is laid out this tall
 * with them or without them, so that they never change what the song measures.
 */
@Composable
internal fun backingChipHeight(style: TextStyle): Dp = lineHeightOf(style) + BACKING_CHIP_VERTICAL_PADDING * 2

/** The height of a line of [style], which the play mark is drawn at so that its chip is as tall as the style's. */
@Composable
internal fun lineHeightOf(style: TextStyle): Dp = with(LocalDensity.current) {
    (if (style.lineHeight != TextUnit.Unspecified) style.lineHeight else style.fontSize * LINE_HEIGHT_FALLBACK).toDp()
}

/** The last value [keep] was handed that was not null, so that something leaving is drawn as it was. Not a state. */
private class LastShown<T : Any> {
    private var value: T? = null

    fun keep(current: T?): T? {
        current?.let { value = it }
        return value
    }
}

private val CHIP_GAP = 8.dp

/** The fold toggle row's own, so that the heading is as tall with the chips as without them. */
internal val BACKING_CHIP_VERTICAL_PADDING = 4.dp
private const val LINE_HEIGHT_FALLBACK = 1.25f
