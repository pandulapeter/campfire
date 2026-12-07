/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.GridLaneBar
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_bar
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.chords
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import org.jetbrains.compose.resources.painterResource

/**
 * The chord lane under the step grid: the draft's grid as written, a bar per cell wrapping onto as many rows as the width
 * needs, the bar being heard lit, then Add bar. A bar opens its sheet ([BackingBarSheet]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BackingChordLane(
    modifier: Modifier = Modifier,
    bars: List<GridLaneBar>,
    litBar: Int?,
    notation: ChordNotation,
    onBarClicked: (Int) -> Unit,
    onBarAdded: () -> Unit,
) = Column(modifier = modifier.fillMaxWidth()) {
    SettingsSectionTitle(
        text = stringResource(Res.string.chords),
        contentPadding = PaddingValues(top = 24.dp, bottom = 8.dp),
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // A bar added or removed, or a narrower window, moves the bars after it onto their places rather than jumping.
        val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
        bars.forEachIndexed { index, bar ->
            LaneBar(
                modifier = placement,
                number = index + 1,
                texts = laneBarTextsOf(bar, notation),
                isLit = index == litBar,
                onClick = { onBarClicked(index) },
            )
        }
        CampfireIconButton(
            modifier = placement,
            icon = painterResource(Res.drawable.ic_add),
            label = stringResource(Res.string.backing_add_bar),
            onClick = onBarAdded,
        )
    }
}

@Composable
private fun LaneBar(
    modifier: Modifier,
    number: Int,
    texts: List<String>,
    isLit: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val name = stringResource(Res.string.backing_bar, number)
    val chords = texts.filter { it.isNotEmpty() && it != HOLD_MARK }.joinToString(" ")
    Row(
        modifier = modifier
            .size(width = LANE_BAR_WIDTH, height = LANE_BAR_HEIGHT)
            .background(color = if (isLit) colors.primary else colors.surfaceContainerHigh, shape = LANE_BAR_SHAPE)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = name
                stateDescription = chords
            }
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        texts.forEach { text ->
            Box(modifier = Modifier.weight(1f).widthIn(min = 0.dp), contentAlignment = Alignment.Center) {
                Text(
                    modifier = Modifier.clearAndSetSemantics {},
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isLit) colors.onPrimary else colors.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Four bars to a row at 360 dp, two chords in a bar still read whole. */
private val LANE_BAR_WIDTH = 72.dp
private val LANE_BAR_HEIGHT = 48.dp
private val LANE_BAR_SHAPE = RoundedCornerShape(8.dp)
