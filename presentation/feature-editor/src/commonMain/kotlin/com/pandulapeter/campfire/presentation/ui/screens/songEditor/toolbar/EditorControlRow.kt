/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.toolbar

import com.pandulapeter.campfire.presentation.ui.components.panes.EditorPanes
import androidx.compose.animation.animateContentSize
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
import com.pandulapeter.campfire.presentation.resources.song_editor_split
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.controls.TextTranspositionControls
import com.pandulapeter.campfire.presentation.ui.components.controls.inlineSegmentedChoiceMinWidth
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.panes.isFieldShown

/**
 * The editor's control row: transposing, switching pane (Text, Preview, Split where two panes fit, and Backing where
 * [isBackingOffered]) and folding the insertions away, the things here that do not write at the caret, and so the ones
 * that stay when the insertions leave.
 */
@Composable
internal fun EditorControlRow(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues,
    key: String?,
    isTranspositionEnabled: Boolean,
    onTransposed: (Int) -> Unit,
    panes: EditorPanes,
    hasRoomForSplitPanes: Boolean,
    isBackingOffered: Boolean,
    onPanesSelected: (EditorPanes) -> Unit,
    isToolbarExpanded: Boolean,
    isToolbarToggleLabeled: Boolean,
    onToolbarToggled: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val options = listOfNotNull(
        EditorPanes.EDIT to stringResource(Res.string.backing_view_text),
        EditorPanes.PREVIEW to stringResource(Res.string.song_editor_preview),
        if (hasRoomForSplitPanes) EditorPanes.SPLIT to stringResource(Res.string.song_editor_split) else null,
        if (isBackingOffered) EditorPanes.VISUAL to stringResource(Res.string.backing_view_visual) else null,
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
        // Disabled rather than hidden over a preview or the backing, so that the segments next to it do not change
        // width under the finger that has just picked one of them.
        EditorToolbarToggle(
            modifier = placement,
            isExpanded = isToolbarExpanded,
            isLabeled = isToolbarToggleLabeled,
            isEnabled = panes.isFieldShown,
            onToggled = onToolbarToggled,
        )
    }
}

/**
 * The stepper, the pane choice, and the toggle, in one line where the choice keeps every label whole
 * ([choiceMinWidth]) beside the other two, as on a phone with two panes to choose from. Where it would not (a third
 * segment, a long translation), the choice takes a line of its own under them, the toggle staying at the end of the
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
    val roomBeside = constraints.maxWidth - stepper.width - toggle.width - 2 * spacing
    val isOnItsOwnLine = roomBeside < choiceMinWidth.roundToPx()
    // The row's end padding is the toggle's alone, whose touch target reaches past its chevron: a line of segments
    // ends as far from the edge as the stepper starts from the other.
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
            toggle.placeRelative(stepper.width + spacing + choice.width + spacing, (firstLineHeight - toggle.height) / 2)
        }
    }
}

private val CONTROL_SPACING = 8.dp

private val TOGGLE_END_INSET = 12.dp

private val PANE_CHOICE_MAX_WIDTH = 400.dp
