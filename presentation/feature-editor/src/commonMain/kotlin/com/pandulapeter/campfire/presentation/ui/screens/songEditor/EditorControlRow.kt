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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.song_editor_preview
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.controls.TextTranspositionControls
import com.pandulapeter.campfire.presentation.ui.components.controls.inlineSegmentedChoiceMinWidth
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.panes.isFieldShown

/**
 * The editor's control row: transposing, switching pane (Text, Visual, and Preview) and
 * folding the insertions away, the things here that do not write at the caret, and so the ones that stay when the
 * insertions leave.
 */
@Composable
internal fun EditorControlRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    key: String?,
    isTranspositionEnabled: Boolean,
    onTransposed: (Int) -> Unit,
    panes: EditorPanes,
    onPanesSelected: (EditorPanes) -> Unit,
    isToolbarExpanded: Boolean,
    isToolbarToggleLabeled: Boolean,
    onToolbarToggled: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val options = listOf(
        EditorPanes.EDIT to stringResource(Res.string.backing_view_text),
        EditorPanes.VISUAL to stringResource(Res.string.backing_view_visual),
        EditorPanes.PREVIEW to stringResource(Res.string.song_editor_preview),
    )
    val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
    ControlRowLayout(
        modifier = modifier
            .animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())
            .padding(
                start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
                end = contentPadding.calculateEndPadding(layoutDirection) + 4.dp,
                bottom = 8.dp,
            ),
        choiceMinWidth = inlineSegmentedChoiceMinWidth(options.map { it.second }),
    ) {
        TextTranspositionControls(
            modifier = placement,
            key = key,
            isEnabled = isTranspositionEnabled,
            onTransposed = onTransposed,
        )
        SegmentedChoice(
            modifier = placement,
            options = options,
            selected = panes,
            isInline = true,
            shouldApplyPadding = false,
            onSelected = onPanesSelected,
        )
        // Only the text has Shortcuts to fold. The slot stays, empty, so the layout always has its three children.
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
 * The stepper, the pane choice, and the toggle (gone but for Text), in one line where the choice keeps every label whole
 * and at its full size ([choiceMinWidth]) beside the other two, clear of the edge, as in a tablet's or a desktop's window. Where it would not (a phone, a long
 * translation), the choice takes a line of its own under them, the toggle staying at the end of the
 * first: a label cut short would leave a pane nobody can tell what it is. Either way the choice is not the whole of a
 * desktop window's width: the row is a few controls rather than a tab bar, and the stepper would be lost at the end of a
 * metre of segments.
 */
@Composable
private fun ControlRowLayout(
    modifier: Modifier,
    choiceMinWidth: Dp,
    content: @Composable () -> Unit,
) = Layout(modifier = modifier, content = content) { measurables, constraints ->
    val (stepperMeasurable, choiceMeasurable, toggleMeasurable) = measurables
    val loose = constraints.copy(minWidth = 0, minHeight = 0)
    val stepper = stepperMeasurable.measure(loose)
    val toggle = toggleMeasurable.measure(loose)
    val spacing = CONTROL_SPACING.roundToPx()
    // The gap before the toggle closes with it as it leaves (only the text has one), so the choice widens smoothly.
    val toggleSpacing = minOf(spacing, toggle.width)
    // The row's end padding is the toggle's alone, whose touch target reaches past its chevron: where the toggle does not
    // cover the end inset (it is gone, or leaving), the inset is kept, so that a line of segments ends as far from the
    // edge as the stepper starts from the other, on one line or two. The larger of the two closes smoothly as the
    // toggle shrinks away.
    val endRoom = maxOf(toggle.width + toggleSpacing, TOGGLE_END_INSET.roundToPx())
    val roomBeside = constraints.maxWidth - stepper.width - spacing - endRoom
    val isOnItsOwnLine = roomBeside < choiceMinWidth.roundToPx()
    val choiceWidth = minOf(if (isOnItsOwnLine) constraints.maxWidth - TOGGLE_END_INSET.roundToPx() else roomBeside, PANE_CHOICE_MAX_WIDTH.roundToPx()).coerceAtLeast(0)
    val choice = choiceMeasurable.measure(loose.copy(minWidth = choiceWidth, maxWidth = choiceWidth))
    val firstLineHeight = maxOf(stepper.height, toggle.height, if (isOnItsOwnLine) 0 else choice.height)
    val height = if (isOnItsOwnLine) firstLineHeight + spacing + choice.height else firstLineHeight
    layout(constraints.maxWidth, height) {
        stepper.placeRelative(0, (firstLineHeight - stepper.height) / 2)
        if (isOnItsOwnLine) {
            toggle.placeRelative(constraints.maxWidth - toggle.width, (firstLineHeight - toggle.height) / 2)
            choice.placeRelative(0, firstLineHeight + spacing)
        } else {
            choice.placeRelative(stepper.width + spacing, (firstLineHeight - choice.height) / 2)
            toggle.placeRelative(stepper.width + spacing + choice.width + toggleSpacing, (firstLineHeight - toggle.height) / 2)
        }
    }
}

private val CONTROL_SPACING = 8.dp

private val TOGGLE_END_INSET = 12.dp

private val PANE_CHOICE_MAX_WIDTH = 400.dp
