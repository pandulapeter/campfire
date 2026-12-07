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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_step
import com.pandulapeter.campfire.presentation.resources.backing_track_locked

/**
 * A track's cells, every bar of the pattern one after another with a bar line between each two, and every beat's first
 * a shade apart so the beats can be counted; a tap cycles a cell (`cycled`). A track the grid cannot edit ([bars] null)
 * says so in place of its cells, and plays as written.
 */
@Composable
internal fun StepTrackCells(
    modifier: Modifier = Modifier,
    track: StepGridTrack,
    bars: List<List<BackingStep>>?,
    beats: Int,
    stepWidth: Dp,
    litStep: LitStep?,
    onCellTapped: (bar: Int, step: Int) -> Unit,
    lockedColor: Color,
) {
    if (bars == null) {
        Text(
            modifier = modifier.height(CELL_HEIGHT).padding(top = 12.dp),
            text = stringResource(Res.string.backing_track_locked),
            style = MaterialTheme.typography.bodyMedium,
            color = lockedColor,
        )
        return
    }
    val isDrum = track.instrument?.isDrum == true
    Row(modifier = modifier) {
        bars.forEachIndexed { bar, cells ->
            if (bar > 0) BarLine()
            val stepsPerBeat = maxOf(1, cells.size / maxOf(1, beats))
            cells.forEachIndexed { index, step ->
                StepCell(
                    step = step,
                    number = bar * cells.size + index + 1,
                    width = stepWidth,
                    isBeatStart = index % stepsPerBeat == 0,
                    isLit = litStep == LitStep(bar = bar, step = index),
                    isDrum = isDrum,
                    onTapped = { onCellTapped(bar, index) },
                )
            }
        }
    }
}

@Composable
private fun BarLine() = Box(
    modifier = Modifier.size(width = BAR_LINE_WIDTH, height = CELL_HEIGHT).padding(vertical = 4.dp),
    contentAlignment = Alignment.Center,
) {
    Box(modifier = Modifier.fillMaxHeight().width(2.dp).background(color = MaterialTheme.colorScheme.outlineVariant, shape = CELL_SHAPE))
}

@Composable
private fun StepCell(
    step: BackingStep,
    number: Int,
    width: Dp,
    isBeatStart: Boolean,
    isLit: Boolean,
    isDrum: Boolean,
    onTapped: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val isSounding = step !is BackingStep.Rest && step !is BackingStep.Hold
    val container = when {
        isLit -> colors.primary
        isSounding -> if (isDrum) colors.secondaryContainer else colors.tertiaryContainer
        isBeatStart -> colors.surfaceContainerHighest
        else -> colors.surfaceContainerHigh
    }
    val content = when {
        isLit -> colors.onPrimary
        isSounding -> if (isDrum) colors.onSecondaryContainer else colors.onTertiaryContainer
        else -> colors.onSurfaceVariant
    }
    val description = stepDescriptionOf(step)
    val name = stringResource(Res.string.backing_step, number)
    Box(
        modifier = Modifier
            .size(width = width, height = CELL_HEIGHT)
            .padding(2.dp)
            .background(color = container, shape = CELL_SHAPE)
            .clickable(role = Role.Button, onClickLabel = null, onClick = onTapped)
            .semantics {
                contentDescription = name
                stateDescription = description
            },
        contentAlignment = Alignment.Center,
    ) {
        // The mark is the file's token; a screen reader hears the step's number and a word for what it holds instead.
        Text(
            modifier = Modifier.clearAndSetSemantics {},
            text = stepMarkOf(step),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (step == BackingStep.Hit(isAccent = true)) FontWeight.Bold else FontWeight.Normal,
            color = content,
        )
    }
}

private val CELL_SHAPE = RoundedCornerShape(8.dp)
