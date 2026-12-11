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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove_automatic
import com.pandulapeter.campfire.presentation.resources.ic_backing
import com.pandulapeter.campfire.presentation.resources.song_details_backing_groove
import com.pandulapeter.campfire.presentation.resources.song_details_backing_groove_choose
import com.pandulapeter.campfire.presentation.ui.backing.SongGridGroove
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import org.jetbrains.compose.resources.painterResource

/**
 * What stands after a grid's heading, or a lyric section's sung over a grid, on song details ([LocalGridBacking]): play
 * of the song's backing from the heading's section, or stop where that section is the one heard, its mark also the wait for the first bar (the count-in's beat), and the groove the grid's section plays, which opens its picker
 * (not in read only mode). Both are chips no taller than the heading they stand beside, so the section is as tall with
 * them as without them and the song takes no page more; they come and go travelling sideways.
 *
 * The chips are the same beside every heading: a card's title, a line of text alone, keeps room for them
 * ([backingChipHeight]) whether they are there or not.
 *
 * @param place What the heading plays ([headedBackingPlace]), the groove of a grid's first one named; null for a heading
 *   of nothing played, which shows nothing.
 * @param name The heading's name as the page shows it, which titles the sheet its groove chip opens; null where it has
 *   none to show. * @param hasGrooveChip Whether the groove chip stands after the play chip: not on the heading of a section whose grids
 *   are headed by rows of their own ([headedGrids]), each naming its own groove.
 */
@Composable
internal fun GridBackingControls(
    modifier: Modifier = Modifier,
    place: BackingPlace?,
    style: TextStyle,
    name: String? = null,
    hasGrooveChip: Boolean = true,
) {
    val backing = LocalGridBacking.current
    val groove = place?.let { backing?.grooveOf(it) }
    AnimatedVisibility(
        modifier = modifier,
        visible = backing != null && groove != null,
        enter = fadeIn() + expandHorizontally(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()),
        exit = fadeOut() + shrinkHorizontally(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()),
    ) {
        // Kept while it leaves, so that it leaves as it was rather than as nothing.
        val shownBacking = remember { LastShown<GridBacking>() }.keep(backing) ?: return@AnimatedVisibility
        val shownGroove = remember { LastShown<SongGridGroove>() }.keep(groove) ?: return@AnimatedVisibility
        val shownPlace = remember { LastShown<BackingPlace>() }.keep(place) ?: return@AnimatedVisibility
        Row(
            modifier = Modifier.padding(start = CHIP_GAP),
            horizontalArrangement = Arrangement.spacedBy(CHIP_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackingPlayChip(backing = shownBacking, place = shownPlace, style = style)
            val onGrooveSelected = shownBacking.onGrooveSelected
            AnimatedVisibility(
                visible = onGrooveSelected != null && place != null && hasGrooveChip,
                enter = fadeIn() + expandHorizontally(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()),
                exit = fadeOut() + shrinkHorizontally(animationSpec = MaterialTheme.motionScheme.fastSpatialSpec()),
            ) {
                GrooveChip(
                    groove = shownGroove,
                    style = style,
                    onClick = { onGrooveSelected?.invoke(shownPlace, name) },
                )
            }
        }
    }
}

/**
 * The groove a grid's section plays, by name ("Automatic" where neither it nor the song names one that plays): filled
 * where it is the section's own, outlined where it is the song's.
 */
@Composable
private fun GrooveChip(
    groove: SongGridGroove,
    style: TextStyle,
    onClick: () -> Unit,
) {
    val name = groove.name ?: stringResource(Res.string.backing_groove_automatic)
    val description = textResource(Res.string.song_details_backing_groove, name)
    val clickLabel = stringResource(Res.string.song_details_backing_groove_choose)
    // Named in full on hover, the chip's own name being cut short where it is long.
    CampfireTooltip(label = description) { GrooveChipSurface(groove = groove, name = name, description = description, clickLabel = clickLabel, style = style, onClick = onClick) }
}

@Composable
private fun GrooveChipSurface(
    groove: SongGridGroove,
    name: String,
    description: String,
    clickLabel: String,
    style: TextStyle,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .semantics { contentDescription = description }
            .clip(CircleShape)
            .clickable(onClickLabel = clickLabel, role = Role.Button, onClick = onClick),
        shape = CircleShape,
        color = if (groove.isOwn) colors.surfaceContainerHighest else Color.Transparent,
        border = if (groove.isOwn) null else BorderStroke(1.dp, colors.outlineVariant),
        contentColor = if (groove.isOwn) colors.onSurface else colors.onSurfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = GROOVE_HORIZONTAL_PADDING, vertical = BACKING_CHIP_VERTICAL_PADDING),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // No taller than the line, so that the chip and what the song measures stay as they were; still, as the
            // icon carries no state of the player. Only the name crossfades when the groove changes.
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
}

/**
 * How tall the chips stand beside a heading in [style]: a heading lower than that (a card's title) is laid out this tall
 * with them or without them, so that they never change what the song measures.
 */
@Composable
internal fun backingChipHeight(style: TextStyle): Dp = lineHeightOf(style) + BACKING_CHIP_VERTICAL_PADDING * 2

/** The height of a line of [style], which the play mark is drawn at so that its chip is as tall as the groove's. */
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
private val GROOVE_HORIZONTAL_PADDING = 12.dp

/** The fold toggle row's own, so that the heading is as tall with the chips as without them. */
internal val BACKING_CHIP_VERTICAL_PADDING = 4.dp
private const val LINE_HEIGHT_FALLBACK = 1.25f
