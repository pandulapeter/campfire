/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.controls

import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.ShrinkToFit
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * A single choice between a handful of [options], rendered as a segmented button row. A selected segment carries
 * Material's check mark only where every label of the row would still fit beside it ([hasRoomForCheckMarks]): a row
 * that has no room for one has none at all, its fill alone marking the choice, so that the name of the selected
 * option is never the one cut short and picking another never takes the mark away. A label too long for its segment
 * shrinks, down to [MIN_LABEL_SCALE] of its size, before it is cut short; the check mark is still decided from the
 * labels at their full size.
 *
 * Measuring the labels against the row's width makes a row that is not [isInline] a `BoxWithConstraints`, which is a
 * `SubcomposeLayout` and throws where a parent asks for its intrinsic size, so it is not to be put inside an
 * `IntrinsicSize` layout.
 *
 * @param isEnabled False where the choice has no effect right now, in which case the row still shows which option
 *   is selected rather than disappearing: what it would go back to once it matters again is worth seeing.
 * @param isInline True where the choice shares a row with other controls, as in the editor's bar: it keeps a
 *   narrower gap from them than from the edges of a screen, a selected segment has no check mark - its fill
 *   already marks it, and the mark's 26dp is most of what a label has there on a phone - and the labels are padded
 *   less at their sides ([INLINE_CONTENT_PADDING]).
 * @param describe Where given, the words for an option whose label alone says too little (a token of one glyph): its
 *   segment's tooltip and what a screen reader hears in place of the label.
 * @param labelSidePadding Where given, the padding at either side of each label in place of the row's own, for labels
 *   of one glyph that need every dp of a narrow segment; the vertical padding stays Material's.
 */
@Composable
fun <T> SegmentedChoice(
    modifier: Modifier = Modifier,
    options: List<Pair<T, String>>,
    selected: T?,
    shouldApplyPadding: Boolean = true,
    isEnabled: Boolean = true,
    isInline: Boolean = false,
    describe: (@Composable (T) -> String)? = null,
    labelSidePadding: Dp? = null,
    onSelected: (T) -> Unit,
) {
    val rowModifier = modifier.fillMaxWidth().padding(horizontal = if (shouldApplyPadding) if (isInline) 8.dp else 16.dp else 0.dp)
    if (isInline) {
        SegmentedRow(
            modifier = rowModifier,
            options = options,
            selected = selected,
            isEnabled = isEnabled,
            contentPadding = labelSidePadding?.let(::sidePaddingOf) ?: INLINE_CONTENT_PADDING,
            showsCheckMarks = false,
            describe = describe,
            onSelected = onSelected,
        )
    } else {
        BoxWithConstraints(rowModifier) {
            val density = LocalDensity.current
            val layoutDirection = LocalLayoutDirection.current
            val style = MaterialTheme.typography.labelLarge
            val textMeasurer = rememberTextMeasurer()
            // Compared by equality, so the labels are measured again only when one of them changes (the language), or
            // when the density does, which carries the system's font scale.
            val labels = options.map { it.second }
            val labelWidths = remember(labels, style, density) {
                labels.map { textMeasurer.measure(text = it, style = style, maxLines = 1).size.width.toFloat() }
            }
            val contentPadding = labelSidePadding?.let(::sidePaddingOf) ?: SegmentedButtonDefaults.ContentPadding
            val showsCheckMarks = with(density) {
                hasRoomForCheckMarks(
                    labelWidths = labelWidths,
                    // Each segment's 1dp border is taken off the width its label shares.
                    rowWidth = maxWidth.toPx() - options.size * 1.dp.toPx(),
                    contentPadding = (contentPadding.calculateStartPadding(layoutDirection) + contentPadding.calculateEndPadding(layoutDirection)).toPx(),
                    checkMark = (SegmentedButtonDefaults.IconSize + CHECK_MARK_SPACING).toPx(),
                )
            }
            SegmentedRow(
                modifier = Modifier.fillMaxWidth(),
                options = options,
                selected = selected,
                isEnabled = isEnabled,
                contentPadding = contentPadding,
                showsCheckMarks = showsCheckMarks,
                describe = describe,
                onSelected = onSelected,
            )
        }
    }
}

@Composable
private fun <T> SegmentedRow(
    modifier: Modifier,
    options: List<Pair<T, String>>,
    selected: T?,
    isEnabled: Boolean,
    contentPadding: PaddingValues,
    showsCheckMarks: Boolean,
    describe: (@Composable (T) -> String)?,
    onSelected: (T) -> Unit,
) = SingleChoiceSegmentedButtonRow(modifier = modifier) {
    val row = this
    options.forEachIndexed { index, (value, label) ->
        val segment = @Composable { buttonModifier: Modifier, labelModifier: Modifier ->
            with(row) {
                SegmentedButton(
                    modifier = buttonModifier,
                    selected = value == selected,
                    onClick = { onSelected(value) },
                    enabled = isEnabled,
                    shape = segmentShape(index = index, count = options.size),
                    icon = if (showsCheckMarks) ({ SegmentedButtonDefaults.Icon(value == selected) }) else ({}),
                    contentPadding = contentPadding,
                    label = {
                        val fontSize = LocalTextStyle.current.fontSize
                        Text(
                            // Material measures the label at the whole width of the segment and then places it after the
                            // check mark of a selected one, so a label as wide as the segment ran on under its shape
                            // instead of being ellipsized. The check mark's room is taken off the width the label is offered.
                            modifier = labelModifier.then(if (value == selected && showsCheckMarks) Modifier.withoutCheckMarkWidth() else Modifier),
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            autoSize = ShrinkToFit(minFontSize = fontSize * MIN_LABEL_SCALE, maxFontSize = fontSize),
                        )
                    },
                )
            }
        }
        if (describe == null) {
            segment(Modifier, Modifier)
        } else {
            val description = describe(value)
            // The tooltip's box takes the segment's share of the row, and the segment fills it. Material raises the
            // selected segment so that its border is drawn over its neighbours'; inside a box of its own that orders it
            // among nothing, so the box is raised instead.
            CampfireTooltip(
                modifier = Modifier.weight(1f).zIndex(if (value == selected) 1f else 0f),
                label = description,
            ) {
                segment(Modifier.fillMaxWidth().semantics { contentDescription = description }, Modifier.clearAndSetSemantics {})
            }
        }
    }
}

/** The padding of a label [side] wide at either side, Material's vertical padding kept, so that the row keeps its height. */
private fun sidePaddingOf(side: Dp) = PaddingValues(
    start = side,
    top = SegmentedButtonDefaults.ContentPadding.calculateTopPadding(),
    end = side,
    bottom = SegmentedButtonDefaults.ContentPadding.calculateBottomPadding(),
)

/**
 * The narrowest an inline [SegmentedChoice] of [labels] can be with every label whole and at its full size: the segments
 * share the row's width equally, so it is the widest label's segment times their count. A row that would leave the
 * choice less than this gives it a line of its own instead, so that a choice beside other controls never draws its
 * labels shrunk, smaller than theirs; the shrink stays for a line of its own that is still too narrow.
 */
@Composable
fun inlineSegmentedChoiceMinWidth(labels: List<String>): Dp {
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelLarge
    val textMeasurer = rememberTextMeasurer()
    return remember(labels, style, density) {
        val widest = labels.maxOfOrNull { textMeasurer.measure(text = it, style = style, maxLines = 1).size.width } ?: 0
        val padding = INLINE_CONTENT_PADDING.calculateLeftPadding(LayoutDirection.Ltr) + INLINE_CONTENT_PADDING.calculateRightPadding(LayoutDirection.Ltr)
        // Each segment's 1dp border is taken off the width its label shares.
        with(density) { (widest.toDp() + padding + 1.dp) * labels.size }
    }
}

/**
 * Whether every label of a row of segments [rowWidth] wide still fits its segment with a selected segment's check
 * mark beside it, all in pixels. Decided for the whole row, so that picking another option never takes the mark away.
 */
internal fun hasRoomForCheckMarks(
    labelWidths: List<Float>,
    rowWidth: Float,
    contentPadding: Float,
    checkMark: Float,
): Boolean {
    if (labelWidths.isEmpty()) return true
    val labelRoom = rowWidth / labelWidths.size - contentPadding - checkMark
    return labelWidths.all { it <= labelRoom }
}

/**
 * Measures the content with the width of a selected segment's check mark and the gap after it taken off: 18dp
 * (`SegmentedButtonDefaults.IconSize`) and 8dp, which is Material's own spacing and not public.
 */
private fun Modifier.withoutCheckMarkWidth() = layout { measurable, constraints ->
    val reserved = (SegmentedButtonDefaults.IconSize + CHECK_MARK_SPACING).roundToPx()
    val placeable = measurable.measure(
        if (constraints.hasBoundedWidth) {
            constraints.copy(minWidth = 0, maxWidth = (constraints.maxWidth - reserved).coerceAtLeast(0))
        } else {
            constraints
        },
    )
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

private val CHECK_MARK_SPACING = 8.dp

/** How small a label may shrink before it is cut short, as the navigation labels do. */
private const val MIN_LABEL_SCALE = 0.75f

/**
 * Inline, the segments share a row with other controls on a phone, and Material's 12dp at each side of the label is
 * what cut the editor's "Preview" short at 360dp. The vertical padding stays Material's, so the row keeps its height.
 */
private val INLINE_CONTENT_PADDING = PaddingValues(
    start = 6.dp,
    top = SegmentedButtonDefaults.ContentPadding.calculateTopPadding(),
    end = 6.dp,
    bottom = SegmentedButtonDefaults.ContentPadding.calculateBottomPadding(),
)
