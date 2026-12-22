/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import com.pandulapeter.campfire.presentation.ui.chordProToolbar.EditorToolbarToggle
import com.pandulapeter.campfire.presentation.ui.components.panes.EditorPanes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.controls.TextTranspositionControls
import com.pandulapeter.campfire.presentation.ui.components.controls.areKeyWordsShownIn
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.panes.isFieldShown
import com.pandulapeter.campfire.presentation.ui.workbench.VISUAL_TEXT_TOGGLE_MIN_WIDTH
import com.pandulapeter.campfire.presentation.ui.workbench.VisualTextToggle

/**
 * The editor's control row: transposing (its key opening the Song defaults), switching pane (Visual and Text, the Backing screen's [VisualTextToggle]), and
 * folding the insertions away, the things here that do not write at the caret, and so the ones that stay when the
 * insertions leave.
 */
@Composable
internal fun EditorControlRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    key: StepperKey,
    isTranspositionEnabled: Boolean,
    onKeyClicked: () -> Unit,
    onTransposed: (Int) -> Unit,
    panes: EditorPanes,
    onPanesSelected: (EditorPanes) -> Unit,
    isToolbarExpanded: Boolean,
    isToolbarToggleLabeled: Boolean,
    onToolbarToggled: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
    ControlRowLayout(
        modifier = modifier
            .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())
            .padding(
                start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
                end = contentPadding.calculateEndPadding(layoutDirection) + 4.dp,
                bottom = 8.dp,
            ),
    ) {
        BoxWithConstraints(modifier = placement) {
            TextTranspositionControls(
                text = key.text,
                isEnabled = isTranspositionEnabled,
                areWordsShown = areKeyWordsShownIn(availableWidth = maxWidth, text = key.text, widestKeys = key.widestKeys),
                widestKeys = key.widestKeys,
                onKeyClicked = onKeyClicked,
                onTransposed = onTransposed,
            )
        }
        VisualTextToggle(
            modifier = placement,
            isTextShown = panes == EditorPanes.EDIT,
            onTextShownChanged = { isTextShown -> onPanesSelected(if (isTextShown) EditorPanes.EDIT else EditorPanes.VISUAL) },
        )
        // Only the text has quick buttons to fold. The slot stays, empty, so the layout always has its three children.
        Box(modifier = placement) {
            AnimatedVisibility(
                visible = panes.isFieldShown,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally(),
            ) {
                EditorToolbarToggle(
                    isExpanded = isToolbarExpanded,
                    isLabeled = isToolbarToggleLabeled,
                    onToggled = onToolbarToggled,
                )
            }
        }
    }
}

/**
 * The stepper, the pane choice, and the toggle (gone but for Text), always on one line: the stepper given what the toggle
 * and the choice's icons leave, dropping the words around its key where they do not fit, and the choice what the other two leave, clear of the edge: it shows its names where they fit whole and its icons where they do not (a phone, a long
 * translation), so the row never takes a second line's height from the pane. The row's end padding is the toggle's
 * alone, whose touch target reaches past its chevron: where the toggle does not cover the end inset (it is gone, or
 * leaving), the inset is kept, so that the choice ends as far from the edge as the stepper starts from the other.
 */
@Composable
private fun ControlRowLayout(
    modifier: Modifier,
    content: @Composable () -> Unit,
) = Layout(modifier = modifier, content = content) { measurables, constraints ->
    val (stepperMeasurable, choiceMeasurable, toggleMeasurable) = measurables
    val loose = constraints.copy(minWidth = 0, minHeight = 0)
    val toggle = toggleMeasurable.measure(loose)
    val spacing = CONTROL_SPACING.roundToPx()
    // The gap before the toggle closes with it as it leaves, so the room the choice is given grows smoothly.
    val toggleSpacing = minOf(spacing, toggle.width)
    val endRoom = maxOf(toggle.width + toggleSpacing, TOGGLE_END_INSET.roundToPx())
    val stepperRoom = (constraints.maxWidth - VISUAL_TEXT_TOGGLE_MIN_WIDTH.roundToPx() - spacing - endRoom).coerceAtLeast(0)
    val stepper = stepperMeasurable.measure(loose.copy(maxWidth = stepperRoom))
    val choiceRoom = (constraints.maxWidth - stepper.width - spacing - endRoom).coerceAtLeast(0)
    val choice = choiceMeasurable.measure(loose.copy(maxWidth = choiceRoom))
    val height = maxOf(stepper.height, choice.height, toggle.height)
    layout(constraints.maxWidth, height) {
        stepper.placeRelative(0, (height - stepper.height) / 2)
        choice.placeRelative(stepper.width + spacing, (height - choice.height) / 2)
        toggle.placeRelative(stepper.width + spacing + choice.width + toggleSpacing, (height - toggle.height) / 2)
    }
}

private val CONTROL_SPACING = 8.dp

private val TOGGLE_END_INSET = 12.dp
