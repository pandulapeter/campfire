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
import com.pandulapeter.campfire.presentation.ui.components.MIN_LABEL_SCALE
import com.pandulapeter.campfire.presentation.ui.components.hasWordWiderThan
import com.pandulapeter.campfire.presentation.ui.components.largestFittingSizeOrNull
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * A single choice between a handful of [options], rendered as a segmented button row. A selected segment carries
 * Material's check mark only where every label of the row would still fit beside it ([hasRoomForCheckMarks]): a row
 * that has no room for one has none at all, its fill alone marking the choice, so that the name of the selected
 * option is never the one cut short and picking another never takes the mark away. A label too long for its segment
 * shrinks, down to [MIN_LABEL_SCALE] of its size, and where that is not enough for one of them every label of the row
 * may take two lines, all of one size ([wrappedLabelSize]) and in segments of one height; the check mark is still
 * decided from the labels at their full size.
 *
 * Measuring the labels against the row's width makes a row that is not [isInline] a `BoxWithConstraints`, which is a
 * `SubcomposeLayout` and throws where a parent asks for its intrinsic size, so it is not to be put inside an
 * `IntrinsicSize` layout.
 *
 * @param isEnabled False where the choice has no effect right now, in which case the row still shows which option
 *   is selected rather than disappearing: what it would go back to once it matters again is worth seeing.
 * @param isInline True where the choice shares a row with other controls, as in a step strip: it keeps a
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
            wrappedLabels = null,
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
            val wrappedLabels = remember(labels, style, density, constraints.maxWidth, contentPadding, layoutDirection) {
                with(density) {
                    val sidePadding = (contentPadding.calculateStartPadding(layoutDirection) + contentPadding.calculateEndPadding(layoutDirection)).toPx()
                    // The segments overlap by the border they share, so together they are that much wider than the row.
                    val room = ((maxWidth.toPx() + (options.size - 1) * SegmentedButtonDefaults.BorderWidth.toPx()) / options.size - sidePadding).toInt()
                    textMeasurer.wrappedLabels(density = density, labels = labels, style = style, room = room)
                }
            }
            SegmentedRow(
                modifier = Modifier.fillMaxWidth(),
                options = options,
                selected = selected,
                isEnabled = isEnabled,
                contentPadding = contentPadding,
                showsCheckMarks = showsCheckMarks,
                wrappedLabels = wrappedLabels,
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
    wrappedLabels: WrappedLabels?,
    describe: (@Composable (T) -> String)?,
    onSelected: (T) -> Unit,
) = SingleChoiceSegmentedButtonRow(modifier = modifier) {
    val row = this
    // As tall as the tallest, or a segment whose label fits on one line would stand shorter than its neighbour.
    val segmentHeight = wrappedLabels?.let {
        with(LocalDensity.current) { it.height.toDp() } + contentPadding.calculateTopPadding() + contentPadding.calculateBottomPadding()
    } ?: 0.dp
    options.forEachIndexed { index, (value, label) ->
        val segment = @Composable { buttonModifier: Modifier, labelModifier: Modifier ->
            with(row) {
                SegmentedButton(
                    modifier = buttonModifier.heightIn(min = segmentHeight),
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
                            fontSize = wrappedLabels?.fontSize ?: TextUnit.Unspecified,
                            textAlign = if (wrappedLabels == null) null else TextAlign.Center,
                            maxLines = if (wrappedLabels == null) 1 else WRAPPED_LABEL_LINES,
                            overflow = TextOverflow.Ellipsis,
                            // Not together with a second line: Material asks the label for its height before it is made
                            // smaller, and would hold a segment open for lines the label no longer takes.
                            autoSize = if (wrappedLabels == null) fontSize.shrinkToFit() else null,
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

/** The size every label of a row is set in where they wrap, and the height of the tallest of them. */
private data class WrappedLabels(val fontSize: TextUnit, val height: Int)

/**
 * How [labels] are set over two lines in segments with [room] for each, or null where every one fits on one line made
 * smaller, or where two lines do not help either: one line, cut short, is then the more readable.
 */
private fun TextMeasurer.wrappedLabels(density: Density, labels: List<String>, style: TextStyle, room: Int): WrappedLabels? {
    if (room <= 0) return null
    val constraints = Constraints(maxWidth = room)
    val measured = { label: String, size: TextUnit, lines: Int ->
        measure(text = label, style = style.copy(fontSize = size), maxLines = lines, constraints = constraints)
    }
    val smallest = style.fontSize * MIN_LABEL_SCALE
    val size = wrappedLabelSize(
        smallest = with(density) { smallest.toPx() },
        largest = with(density) { style.fontSize.toPx() },
        // The size the smallest has at the ordinary text size, as ShrinkToFit's own last resort.
        floor = with(density) { smallest.value.dp.toPx() },
        step = with(density) { LABEL_SIZE_STEP.toPx() },
        fitsOneLine = { size -> labels.all { !measured(it, with(density) { size.toSp() }, 1).multiParagraph.didExceedMaxLines } },
        fitsWrapped = { size ->
            labels.all { label ->
                measured(label, with(density) { size.toSp() }, WRAPPED_LABEL_LINES).let { !it.multiParagraph.didExceedMaxLines && !it.hasWordWiderThan(constraints) }
            }
        },
    ) ?: return null
    val fontSize = with(density) { size.toSp() }
    return WrappedLabels(fontSize = fontSize, height = labels.maxOf { measured(it, fontSize, WRAPPED_LABEL_LINES).size.height })
}

/**
 * The largest size every label fits its segment at over two lines, from [largest] down to [smallest] and, failing that,
 * to [floor]; null where they all fit on one line at [smallest] already ([fitsOneLine]), or at none of the sizes.
 */
internal fun wrappedLabelSize(
    smallest: Float,
    largest: Float,
    floor: Float,
    step: Float,
    fitsOneLine: (Float) -> Boolean,
    fitsWrapped: (Float) -> Boolean,
): Float? = if (fitsOneLine(smallest)) {
    null
} else {
    largestFittingSizeOrNull(smallest, largest, step, fitsWrapped) ?: largestFittingSizeOrNull(minOf(floor, smallest), smallest, step, fitsWrapped)
}

private const val WRAPPED_LABEL_LINES = 2

private val LABEL_SIZE_STEP = 0.25.sp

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
