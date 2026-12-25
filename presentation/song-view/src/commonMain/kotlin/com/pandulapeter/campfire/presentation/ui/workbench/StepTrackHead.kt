/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_track_muted
import com.pandulapeter.campfire.presentation.resources.backing_track_not_heard
import com.pandulapeter.campfire.presentation.resources.backing_track_select
import com.pandulapeter.campfire.presentation.resources.backing_track_settings
import com.pandulapeter.campfire.presentation.resources.backing_track_soloed
import com.pandulapeter.campfire.presentation.ui.backing.BackingTrackLevel
import com.pandulapeter.campfire.presentation.ui.components.ShrinkToFit
import com.pandulapeter.campfire.presentation.ui.components.smallestShrunkSize

/**
 * A track's pinned head, filled and bold while the value strip serves its track ([isSelected]), [width] wide
 * ([trackHeadWidthOf]): its name ([trackNameOf]) in two lines broken only between words, made a little smaller
 * where a word or the second line has no room, on a third where that is not enough, then cut short (on one line, where
 * a word is still too wide), a row growing taller rather than cutting the first at a large text size. A tap selects the
 * track where it [selects] (an editable track the strip does not serve yet), else opens the track's sheet (its mute,
 * solo, volume, and instrument), so that selecting is never a cell edited; a screen reader has the other of the two as
 * an action, and hears the head selected. A track the mix silences, muted or left out of a solo, has its name faded
 * with its row ([contentAlpha]), and a screen reader hears it muted, soloed, or not heard. Always on the left of its
 * row, its steps running rightwards in every language, so its gap before the steps is on its right.
 */
@Composable
internal fun StepTrackHead(
    modifier: Modifier = Modifier,
    track: StepGridTrack,
    width: Dp,
    isSelected: Boolean,
    selects: Boolean,
    level: BackingTrackLevel,
    isHeard: Boolean,
    contentAlpha: () -> Float,
    onSelected: () -> Unit,
    onSettingsOpened: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (isSelected) colors.secondary else Color.Transparent,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    )
    val textColor by animateColorAsState(
        targetValue = if (isSelected) colors.onSecondary else colors.onSurface,
        animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    )
    val name = trackNameOf(track)
    // Bold is measured too, so that a name whose longest word fits only in the regular weight is not broken inside it.
    val style = MaterialTheme.typography.labelMedium.let { if (isSelected) it.copy(fontWeight = FontWeight.Bold) else it }
    // A line break inside a word ("Gitar/re") reads worse than a name cut short, so a name with a word wider than the
    // head's room for text even at the smallest size is drawn on one line, cut short at its end.
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Each inset is rounded by itself, as the paddings are: a pixel more here would let a word be broken after all.
    val room = with(density) { width.roundToPx() - 4.dp.roundToPx() * 3 }
    val smallestSize = style.fontSize * MIN_NAME_SCALE
    val wordsFitAt = { size: TextUnit ->
        name.split(' ').all { measurer.measure(it, style.copy(fontSize = size), maxLines = 1, softWrap = false).size.width <= room }
    }
    val wrapsAtFullSize = remember(name, style, room, density, measurer) { wordsFitAt(style.fontSize) }
    // Only a name that fits one line hardly made smaller stays on it: any smaller, two lines read better.
    val fitsOneLine = remember(name, style, room, density, measurer) {
        measurer.measure(name, style.copy(fontSize = style.fontSize * MIN_ONE_LINE_SCALE), maxLines = 1, softWrap = false).size.width <= room
    }
    val wraps = remember(name, style, room, density, measurer) { wrapsAtFullSize || wordsFitAt(density.smallestShrunkSize(smallestSize)) }
    val state = when {
        level.isMuted -> Res.string.backing_track_muted
        level.isSoloed -> Res.string.backing_track_soloed
        !isHeard -> Res.string.backing_track_not_heard
        else -> null
    }?.let { stringResource(it) }
    val selectLabel = stringResource(Res.string.backing_track_select)
    val settingsLabel = stringResource(Res.string.backing_track_settings)
    Box(
        modifier = modifier
            .width(width)
            .heightIn(min = CELL_HEIGHT)
            .absolutePadding(right = 4.dp)
            .clip(MaterialTheme.shapes.small)
            .background(background)
            .clickable(
                onClickLabel = if (selects) selectLabel else settingsLabel,
                role = Role.Button,
                onClick = if (selects) onSelected else onSettingsOpened,
            )
            .semantics {
                selected = isSelected
                if (state != null) stateDescription = state
                if (selects) {
                    customActions = listOf(
                        CustomAccessibilityAction(settingsLabel) {
                            onSettingsOpened()
                            true
                        },
                    )
                }
            }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            modifier = Modifier.graphicsLayer { alpha = contentAlpha() },
            text = name,
            style = style,
            color = textColor,
            maxLines = if (wraps) MAX_NAME_LINES else 1,
            overflow = TextOverflow.Ellipsis,
            // A name that is whole on one line once shrunk stays on it, unless it wraps between its words
            // as it is.
            autoSize = ShrinkToFit(minFontSize = smallestSize, maxFontSize = style.fontSize, wrapsFirst = wrapsAtFullSize || !fitsOneLine, linesFirst = 2),
        )
    }
}

/** How far a name shrinks at most before it is cut. */
private const val MIN_NAME_SCALE = 0.675f

/** How far a name of several words shrinks at most to stay on one line. */
private const val MIN_ONE_LINE_SCALE = 0.8f

/** The third is for a fill's name of three words ("Fill : Grosse caisse"), which two lines have no room for. */
private const val MAX_NAME_LINES = 3
