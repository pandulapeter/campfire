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

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.pandulapeter.campfire.presentation.ui.songView.dimmedOncePlayed
import org.jetbrains.compose.resources.painterResource

/**
 * A section's bars, a row per written line, wrapping, and Add bar after the last: the bar heard lit and filled as its
 * beats are heard ([progress], by each bar's index among the lane's), and a bar the loop has played dimmed while the
 * section has bars still ahead ([isBarDimmed]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SectionBars(
    section: GridSection,
    firstBar: Int,
    progress: GridBarProgress,
    isBarDimmed: (Int) -> Boolean,
    notation: ChordNotation,
    onBarClicked: (Int) -> Unit,
    onBarAdded: () -> Unit,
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
        val rows = remember(section) { section.bars.withIndex().groupBy { it.value.line }.values.toList() }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                rows.forEachIndexed { row, bars ->
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        // A bar added or removed, or a narrower window, moves the bars after it onto their places rather than jumping.
                        val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
                        bars.forEach { (indexInSection, bar) ->
                            val index = firstBar + indexInSection
                            val texts = remember(bar, notation) { laneBarTextsOf(bar, notation) }
                            // Measured apart from the layout, which a resized window changes without changing a name.
                            val widths = remember(texts, textStyle, textMeasurer) {
                                texts.map { textMeasurer.measure(text = it, style = textStyle, softWrap = false, maxLines = 1).size.width.toFloat() }
                            }
                            val layout = remember(widths, rowWidth, metrics) { laneBarLayoutOf(textWidths = widths, maxWidth = rowWidth, metrics = metrics) }
                            LaneBar(
                                modifier = placement.dimmedOncePlayed { isBarDimmed(index) },
                                number = index + 1,
                                texts = texts,
                                layout = layout,
                                opensRepeat = bar.written.opening.opensRepeat,
                                closesRepeat = bar.written.closing.closesRepeat,
                                progress = progress,
                                index = index,
                                onClick = { onBarClicked(index) },
                            )
                        }
                        if (row == rows.lastIndex) {
                            CompositionLocalProvider(LocalLayoutDirection provides appDirection) {
                                CampfireIconButton(
                                    modifier = placement,
                                    icon = painterResource(Res.drawable.ic_add),
                                    label = stringResource(Res.string.backing_add_bar),
                                    onClick = onBarAdded,
                                )
                            }
                        }
                    }
                }
            }
        }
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
    onClick: () -> Unit,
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
            .clickable(role = Role.Button, onClick = onClick)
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

/** Four plain bars to a row at 360 dp; a bar whose names need more is wider. */
private val LANE_BAR_MIN_WIDTH = 72.dp
private val LANE_BAR_HEIGHT = 48.dp
private val LANE_BAR_PADDING = 4.dp
private val LANE_CELL_MIN_WIDTH = 16.dp
private val LANE_CELL_PADDING = 2.dp
private val LANE_BAR_CORNER = 8.dp
private val LANE_BAR_SHAPE = RoundedCornerShape(LANE_BAR_CORNER)

/** How strong the track of a bar heard is against its fill, as song details draws a grid's. */
private const val LIT_TRACK_ALPHA = 0.4f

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
