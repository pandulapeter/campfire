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

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_step_set
import com.pandulapeter.campfire.presentation.resources.backing_track_locked
import com.pandulapeter.campfire.presentation.resources.backing_track_step
import com.pandulapeter.campfire.presentation.ui.components.RadioListItem
import com.pandulapeter.campfire.presentation.ui.components.drawnLineHeight
import com.pandulapeter.campfire.presentation.ui.components.list.onContextClick
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit
import com.pandulapeter.campfire.presentation.ui.platform.isDesktopPlatform

/**
 * A track's cells, every bar of the pattern one after another with a bar line between each two, and every beat's first
 * a shade apart so the beats can be counted. A tap writes the track's current value, the value strip's [stamp], and a tap
 * on a cell holding it already rests it ([stampedStep]), so that a run of steps is a tap each; a long press, a right
 * click, or Shift + F10 opens a list of what the cell can hold ([stepChoicesOf]), a pick there writing that step alone,
 * the current value left as it was. The playhead lights a track by as much of it as is heard ([audibility]), a silent one not at all. A screen reader hears what a tap sets and has every choice as an action. A track the grid
 * cannot edit ([bars] null) says so in place of its cells, and plays as written. Laid out left to right by its row, the
 * cells' dropdowns and the locked line take [appDirection] back. With no [onCellChanged], under read only mode, a cell only shows and says what it holds.
 */
@Composable
internal fun StepTrackCells(
    modifier: Modifier = Modifier,
    track: StepGridTrack,
    bars: List<List<BackingStep>>?,
    beats: Int,
    stepWidth: Dp,
    stamp: BackingStep,
    litStep: State<LitStep?>,
    audibility: State<Float>,
    appDirection: LayoutDirection,
    onCellChanged: ((bar: Int, step: Int, change: (BackingStep) -> BackingStep) -> Unit)?,
    lockedColor: Color,
) {
    if (bars == null) {
        CompositionLocalProvider(LocalLayoutDirection provides appDirection) {
            // As tall as a row of cells whatever the text size, so a taller line starts higher rather than losing its foot.
            val lineHeight = with(LocalDensity.current) { drawnLineHeight(MaterialTheme.typography.bodyMedium) }
            Text(
                modifier = modifier.height(CELL_HEIGHT).padding(top = ((CELL_HEIGHT - lineHeight) / 2).coerceIn(0.dp, 12.dp)),
                text = stringResource(Res.string.backing_track_locked),
                style = MaterialTheme.typography.bodyMedium,
                autoSize = MaterialTheme.typography.bodyMedium.fontSize.shrinkToFit(),
                maxLines = 1,
                color = lockedColor,
            )
        }
        return
    }
    val trackName = trackNameOf(track)
    val choices = rememberStepChoices(stepChoicesOf(track.instrument), track.instrument)
    Row(modifier = modifier) {
        bars.forEachIndexed { bar, cells ->
            if (bar > 0) BarLine()
            val stepsPerBeat = maxOf(1, cells.size / maxOf(1, beats))
            cells.forEachIndexed { index, step ->
                CompositionLocalProvider(LocalLayoutDirection provides appDirection) {
                    StepCell(
                        step = step,
                        name = textResource(Res.string.backing_track_step, trackName, (bar * cells.size + index + 1).toString()),
                        width = stepWidth,
                        isBeatStart = index % stepsPerBeat == 0,
                        light = { if (litStep.value?.lights(track, bar, index) == true) audibility.value else 0f },
                        instrument = track.instrument,
                        stamp = stamp,
                        choices = choices,
                        onChanged = onCellChanged?.let { changeCell -> { change -> changeCell(bar, index, change) } },
                    )
                }
            }
        }
    }
}

/**
 * A track's list of choices beside the words a screen reader hears for them, offered as its cells' actions: the long
 * press that opens the list is absent on the desktop and the web, and a gesture announces itself to nobody. Read once
 * per row and remembered on the words, so that the cells keep skipping.
 */
@Composable
private fun rememberStepChoices(choices: List<BackingStep>, instrument: BackingInstrument?): List<Pair<BackingStep, String>> {
    val words = choices.map { stepDescriptionOf(it, instrument) }
    return remember(words) { choices.zip(words) }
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
    name: String,
    width: Dp,
    isBeatStart: Boolean,
    light: () -> Float,
    instrument: BackingInstrument?,
    stamp: BackingStep,
    choices: List<Pair<BackingStep, String>>,
    onChanged: ((change: (BackingStep) -> BackingStep) -> Unit)?,
) {
    val cell = Modifier.size(width = width, height = CELL_HEIGHT).padding(2.dp)
    if (onChanged == null) {
        CellMark(modifier = cell, step = step, name = name, instrument = instrument, isBeatStart = isBeatStart, light = light)
    } else {
        EditableStepCell(
            modifier = cell,
            step = step,
            name = name,
            isBeatStart = isBeatStart,
            light = light,
            instrument = instrument,
            stamp = stamp,
            choices = choices,
            onChanged = onChanged,
        )
    }
}

@Composable
private fun EditableStepCell(
    modifier: Modifier,
    step: BackingStep,
    name: String,
    isBeatStart: Boolean,
    light: () -> Float,
    instrument: BackingInstrument?,
    stamp: BackingStep,
    choices: List<Pair<BackingStep, String>>,
    onChanged: (change: (BackingStep) -> BackingStep) -> Unit,
) = OverflowMenu(
    button = { open ->
        val tapLabel = stringResource(Res.string.backing_step_set, stepDescriptionOf(stampedStep(step, stamp, instrument), instrument))
        CellMark(
            modifier = modifier
                .onContextClick(open)
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = tapLabel,
                    // A function of the step it lands on, so that two quick taps read each other's edit; a tap that would
                    // change nothing (a rest stamped on a rest) writes nothing and leaves no undo step.
                    onClick = { if (stampedStep(step, stamp, instrument) != step) onChanged { old -> stampedStep(old, stamp, instrument) } },
                    onLongClick = open.takeIf { !isDesktopPlatform },
                )
                .semantics {
                    customActions = choices.map { (choice, word) ->
                        CustomAccessibilityAction(word) {
                            onChanged { choice }
                            true
                        }
                    }
                },
            step = step,
            name = name,
            instrument = instrument,
            isBeatStart = isBeatStart,
            light = light,
        )
    },
) { select ->
    val current = stepChoiceOf(step, instrument)
    stepChoicesOf(instrument).forEach { choice ->
        RadioListItem(
            modifier = Modifier.width(menuWidthOf(STEP_MENU_WIDTH)),
            title = stepChoiceNameOf(choice, instrument),
            isSelected = choice == current,
            onSelected = {
                select {
                    if (choice != current) {
                        println("Backing step picked from the list")
                        onChanged { choice }
                    }
                }
            },
        )
    }
}

/**
 * A cell's look: filled while it sounds, the beat's first a shade apart, and the step lit while the playhead is on it.
 * [light], from 0 for an unlit step to 1 for a lit one, is read only while drawing (the fill and the mark's [ColorProducer]), so the playhead moving on composes and
 * measures no cell; every cell of the grid reads it, so each is drawn again, which is a rounded rectangle and a token.
 */
@Composable
private fun CellMark(
    modifier: Modifier,
    step: BackingStep,
    name: String,
    instrument: BackingInstrument?,
    isBeatStart: Boolean,
    light: () -> Float,
) {
    val colors = MaterialTheme.colorScheme
    val isSounding = step !is BackingStep.Rest && step !is BackingStep.Hold
    val container = when {
        isSounding -> colors.primaryContainer
        isBeatStart -> colors.surfaceContainerHighest
        else -> colors.surfaceContainerHigh
    }
    val content = when {
        isSounding -> colors.onPrimaryContainer
        else -> colors.onSurfaceVariant
    }
    val description = stepDescriptionOf(step, instrument)
    Box(
        modifier = modifier
            .drawBehind {
                drawRoundRect(
                    color = lerp(container, colors.primary, light()),
                    cornerRadius = CornerRadius(CELL_CORNER_RADIUS.toPx()),
                )
            }
            .semantics {
                contentDescription = name
                stateDescription = description
            },
        contentAlignment = Alignment.Center,
    ) {
        // The mark is the file's token or a strum's arrow; a screen reader hears the track, the step's number, and a word for what it holds instead.
        BasicText(
            modifier = Modifier.clearAndSetSemantics {},
            text = stepCellMarkOf(step, instrument),
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (step == BackingStep.Hit(isAccent = true)) FontWeight.Bold else FontWeight.Normal,
            ),
            color = ColorProducer { lerp(content, colors.onPrimary, light()) },
        )
    }
}

private val CELL_CORNER_RADIUS = 8.dp

private val CELL_SHAPE = RoundedCornerShape(CELL_CORNER_RADIUS)

/** As wide as the longest choice needs in any language, as the app's other choice menus are. */
private val STEP_MENU_WIDTH = 240.dp
