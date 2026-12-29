/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.GridSection
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_bar
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.songView.GridBarProgress
import com.pandulapeter.campfire.presentation.ui.songView.LIT_TRACK_ALPHA
import com.pandulapeter.campfire.presentation.ui.songView.dimmedOncePlayed
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt

/**
 * A section's bars, every one as wide as the others and in columns down its written lines ([laneSectionLayoutOf]), and
 * Add bar after the last: the bar heard lit and filled as its beats are heard ([progress], by each bar's index among
 * the lane's), and a bar the loop has played dimmed while the section has bars still ahead ([isBarDimmed]).
 */
@Composable
internal fun SectionBars(
    section: GridSection,
    firstBar: Int,
    progress: GridBarProgress,
    isBarDimmed: (Int) -> Boolean,
    notation: ChordNotation,
    onBarClicked: ((Int) -> Unit)?,
    onBarAdded: (() -> Unit)?,
) {
    val appDirection = LocalLayoutDirection.current
    BoxWithConstraints {
        val rowWidth = constraints.maxWidth.toFloat()
        val textStyle = MaterialTheme.typography.labelLarge
        val textMeasurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val metrics = remember(density) {
            with(density) {
                LaneBarMetrics(
                    minBarWidth = LANE_BAR_MIN_WIDTH.toPx(),
                    minCellWidth = LANE_CELL_MIN_WIDTH.toPx(),
                    cellPadding = LANE_CELL_PADDING.toPx(),
                    barPadding = (LANE_BAR_PADDING + REPEAT_SIGN_ROOM).toPx(),
                )
            }
        }
        val gap = with(density) { LANE_BAR_GAP.toPx() }
        val lines = remember(section) { section.bars.withIndex().groupBy { it.value.line }.values.toList() }
        val texts = remember(lines, notation) { lines.map { line -> line.map { laneBarTextsOf(it.value, notation) } } }
        // Measured apart from the layout, which a resized window changes without changing a name.
        val widths = remember(texts, textStyle, textMeasurer) {
            texts.map { line ->
                line.map { bar -> bar.map { textMeasurer.measure(text = it, style = textStyle, softWrap = false, maxLines = 1).size.width.toFloat() } }
            }
        }
        val placed = remember(widths, rowWidth, gap, metrics) { laneSectionLayoutOf(lines = widths, maxWidth = rowWidth, gap = gap, metrics = metrics) }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(verticalArrangement = Arrangement.spacedBy(LANE_BAR_GAP)) {
                lines.forEachIndexed { line, bars ->
                    LaneBarRows(bars = placed[line]) {
                        // A bar added or removed, or a narrower window, moves the bars after it onto their places rather than jumping.
                        val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
                        bars.forEachIndexed { indexInLine, (indexInSection, bar) ->
                            val index = firstBar + indexInSection
                            LaneBar(
                                modifier = placement.dimmedOncePlayed { isBarDimmed(index) },
                                number = index + 1,
                                texts = texts[line][indexInLine],
                                layout = placed[line][indexInLine].layout,
                                opensRepeat = bar.written.opening.opensRepeat,
                                closesRepeat = bar.written.closing.closesRepeat,
                                progress = progress,
                                index = index,
                                onClick = onBarClicked?.let { { it(index) } },
                            )
                        }
                        if (line == lines.lastIndex) {
                            CompositionLocalProvider(LocalLayoutDirection provides appDirection) {
                                AddBarButton(modifier = placement, onClick = onBarAdded)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The rows of one written line: each of [bars] where the section's layout places it, and whatever [content] emits after
 * the bars (Add bar) after the last one, on a row of its own only where the last row has no room for it.
 */
@Composable
private fun LaneBarRows(bars: List<PlacedLaneBar>, content: @Composable () -> Unit) = Layout(content = content) { measurables, constraints ->
    val gap = LANE_BAR_GAP.roundToPx()
    val placeables = measurables.mapIndexed { index, measurable ->
        measurable.measure(bars.getOrNull(index)?.let { Constraints.fixedWidth(it.width.roundToInt()) } ?: Constraints())
    }
    var trailingX = bars.lastOrNull()?.let { (it.x + it.width).roundToInt() + gap } ?: 0
    val places = placeables.mapIndexed { index, placeable ->
        bars.getOrNull(index)?.let { IntOffset(x = it.x.roundToInt(), y = it.row) } ?: run {
            val lastRow = bars.lastOrNull()?.row ?: 0
            val fits = trailingX == 0 || trailingX + placeable.width <= constraints.maxWidth
            val x = if (fits) trailingX else 0
            trailingX = x + placeable.width + gap
            IntOffset(x = x, y = if (fits) lastRow else lastRow + 1)
        }
    }
    val rowHeights = IntArray((places.maxOfOrNull { it.y } ?: 0) + 1).also { heights ->
        places.forEachIndexed { index, place -> heights[place.y] = maxOf(heights[place.y], placeables[index].height) }
    }
    val rowTops = rowHeights.runningFold(0) { top, height -> top + height + gap }
    layout(width = places.indices.maxOfOrNull { places[it].x + placeables[it].width } ?: 0, height = (rowTops.last() - gap).coerceAtLeast(0)) {
        placeables.forEachIndexed { index, placeable ->
            val row = places[index].y
            placeable.place(x = places[index].x, y = rowTops[row] + (rowHeights[row] - placeable.height) / 2)
        }
    }
}

/** The plus after a section's last bar, faded out while there is no [onClick]. */
@Composable
private fun AddBarButton(modifier: Modifier, onClick: (() -> Unit)?) {
    val alpha by animateFloatAsState(if (onClick == null) 0f else 1f, MaterialTheme.motionScheme.defaultEffectsSpec())
    if (alpha > 0f) {
        // Not an AnimatedVisibility, which would go on moving after the bars have settled whenever one is added.
        CampfireIconButton(
            modifier = modifier.graphicsLayer { this.alpha = alpha },
            icon = painterResource(Res.drawable.ic_add),
            label = stringResource(Res.string.backing_add_bar),
            onClick = { onClick?.invoke() },
        )
    }
}

/**
 * One bar of the lane: while it is heard, lit and filled from its start like a progress bar over a fainter track of the
 * same colour ([drawLitBar]), as song details fills a grid's bar; read only by the drawing, so a frame of the fill
 * recomposes nothing. Its names keep their colour over the light, which reads on every theme.
 */
@Composable
private fun LaneBar(
    modifier: Modifier,
    number: Int,
    texts: List<String>,
    layout: LaneBarLayout,
    opensRepeat: Boolean,
    closesRepeat: Boolean,
    progress: GridBarProgress,
    index: Int,
    onClick: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val padding = with(LocalDensity.current) { (LANE_BAR_PADDING + REPEAT_SIGN_ROOM).toPx() }
    val name = stringResource(Res.string.backing_bar, number)
    val chords = texts.filter { it.isNotEmpty() && it != HOLD_MARK }.joinToString(" ")
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelLarge.let { it.copy(fontSize = it.fontSize * layout.textScale, lineHeight = it.lineHeight * layout.textScale) }
    Row(
        modifier = modifier
            .heightIn(min = LANE_BAR_HEIGHT)
            .background(color = colors.surfaceContainerHigh, shape = LANE_BAR_SHAPE)
            .drawBehind {
                val alpha = progress.light.alphaOf(index)
                if (alpha > 0f) {
                    val end = laneBarFillEndOf(size.width, padding, layout.cellWidths, progress.fillOf(index))
                    drawLitBar(color = colors.secondaryContainer, alpha = alpha, fillEnd = end)
                }
            }
            .repeatSigns(opens = opensRepeat, closes = closesRepeat, color = colors.onSurfaceVariant)
            .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
            .semantics {
                contentDescription = name
                stateDescription = chords
            }
            .padding(horizontal = LANE_BAR_PADDING + REPEAT_SIGN_ROOM),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        texts.zip(layout.cellWidths).forEach { (text, width) ->
            Box(modifier = Modifier.width(with(density) { width.toDp() }), contentAlignment = Alignment.Center) {
                Text(
                    modifier = Modifier.clearAndSetSemantics {},
                    text = text,
                    style = style,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = if (layout.isWrapping) Int.MAX_VALUE else 1,
                    softWrap = layout.isWrapping,
                    // Each cell is measured to hold its name whole, so nothing is ever ellipsized away.
                    overflow = TextOverflow.Visible,
                )
            }
        }
    }
}

/**
 * The light of a bar heard: a faint track while it is not yet filled, and the fill up to [fillEnd], clipped rather than
 * drawn narrower so that it keeps the bar's corners at its start and a straight edge where it has got to.
 */
private fun DrawScope.drawLitBar(color: Color, alpha: Float, fillEnd: Float) {
    val corner = CornerRadius(LANE_BAR_CORNER.toPx())
    if (fillEnd < size.width) drawRoundRect(color = color, cornerRadius = corner, alpha = alpha * LIT_TRACK_ALPHA)
    if (fillEnd > 0f) clipRect(right = fillEnd) { drawRoundRect(color = color, cornerRadius = corner, alpha = alpha) }
}

/** Four plain bars to a row at 360 dp. */
private val LANE_BAR_MIN_WIDTH = 72.dp
private val LANE_BAR_GAP = 4.dp
private val LANE_BAR_HEIGHT = 48.dp
private val LANE_BAR_PADDING = 4.dp
private val LANE_CELL_MIN_WIDTH = 16.dp
private val LANE_CELL_PADDING = 2.dp
private val LANE_BAR_CORNER = 8.dp
private val LANE_BAR_SHAPE = RoundedCornerShape(LANE_BAR_CORNER)

/** The room either end of a bar keeps for a repeat sign, so that every bar is laid out alike whether it has one or not. */
private val REPEAT_SIGN_ROOM = 6.dp

/**
 * A repeat's start (a thick bar line, then two dots) drawn inside the bar's start where [opens], and its end, mirrored,
 * inside its end where [closes], as a chart prints them, so the passes of a section are seen where they are written.
 */
private fun Modifier.repeatSigns(opens: Boolean, closes: Boolean, color: Color) = if (!opens && !closes) {
    this
} else {
    drawWithContent {
        drawContent()
        val line = 2.5.dp.toPx()
        val lineX = 3.dp.toPx()
        val dotX = 7.5.dp.toPx()
        val radius = 1.5.dp.toPx()
        fun signAt(lineCenter: Float, dotCenter: Float) {
            drawLine(color, Offset(lineCenter, size.height * 0.3f), Offset(lineCenter, size.height * 0.7f), strokeWidth = line)
            drawCircle(color, radius, Offset(dotCenter, size.height * 0.42f))
            drawCircle(color, radius, Offset(dotCenter, size.height * 0.58f))
        }
        if (opens) signAt(lineX, dotX)
        if (closes) signAt(size.width - lineX, size.width - dotX)
    }
}
