/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songView.ChordAnchor
import com.pandulapeter.campfire.presentation.ui.songView.LocalChordBackgrounds
import com.pandulapeter.campfire.presentation.ui.songView.LyricLinePlacement
import com.pandulapeter.campfire.presentation.ui.songView.chordOverhang
import com.pandulapeter.campfire.presentation.ui.songView.hasChordBackground
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull

/**
 * The [place] whose chord sheet is open on the Visual pane, a chord written or a place one is being added at, and where
 * the sheet's top stands on the screen ([readSheetTop], null before it is laid out), read only by the effect keeping the
 * line above it, which tells the pane how much of the window's bottom the sheet covers ([onCovered], in pixels), for the
 * pane to make that much room under its content: a line at the song's end could not be scrolled above the sheet otherwise.
 */
internal class PickedChordPlace(val place: LyricChordPlace, val readSheetTop: () -> Float?, val onCovered: (Float) -> Unit) {

    val line get() = place.line

    /** This place as the part at [part] counts its lines ([PartPlace]), null where it is in another part. */
    fun ofPart(part: PartPlace): PickedChordPlace? {
        val own = when {
            place.pending != null -> place.copy(pending = part.ownOf(place.pending)).takeIf { place.pending.block == part.block }
            part.holds(line) -> place.copy(line = part.ownLineOf(line))
            else -> null
        }
        return own?.let { PickedChordPlace(it, readSheetTop, onCovered) }
    }
}

/** The place picked for, provided by the workbench while a lyric chord sheet is open, and by each part as its own; else null. */
internal val LocalPickedChordPlace = compositionLocalOf<PickedChordPlace?> { null }

/**
 * Keeps the lyric line [line] above the chord sheet open on it ([LocalPickedChordPlace]) where the pane can scroll that
 * far, and marks what the sheet is open on: the chord of [lyrics] it edits outlined and tinted, following it as it is
 * moved or renamed, or the place a chord is being added at with a small "+" on its chord row, drawn where the chord will
 * hang ([LyricLinePlacement.anchorOf]), so the player sees where a pick lands. The pane is scrolled as the sheet's top moves
 * (its slide in, More or Bass unfolding), only where the line would be under it: a request to bring the line into view
 * with the sheet's height added below it, which the pane, ending at the window's bottom edge, answers by scrolling just
 * far enough, once the room the sheet asked for ([PickedChordPlace.onCovered]) has been laid out.
 */
@Composable
internal fun Modifier.pickedChordPlace(line: Int, lyrics: ChordProLine.Lyrics, lyricsStyle: TextStyle, placement: LyricLinePlacement): Modifier {
    val picked = LocalPickedChordPlace.current?.takeIf { it.line == line } ?: return this
    val requester = remember { BringIntoViewRequester() }
    val coordinates = remember { LineCoordinates() }
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val margin = with(LocalDensity.current) { PLACE_MARGIN.toPx() }
    val markColor = LocalSecondAccentColor.current
    val markBackground = MaterialTheme.colorScheme.secondaryContainer
    val hasBackgrounds = LocalChordBackgrounds.current
    val backgroundMargin = chordOverhang(lyricsStyle)
    LaunchedEffect(picked.line) {
        snapshotFlow { picked.readSheetTop() }.filterNotNull().collectLatest { sheetTop ->
            val placed = coordinates.value?.takeIf { it.isAttached } ?: return@collectLatest
            val windowBottom = placed.positionOnScreen().y - placed.positionInWindow().y + windowHeight
            // A sheet still below the window's bottom (sliding in, or the window just made taller) covers nothing.
            val covered = (windowBottom - sheetTop + margin).coerceAtLeast(0f)
            picked.onCovered(covered)
            if (placed.positionOnScreen().y + placed.size.height + margin <= sheetTop) return@collectLatest
            // The room asked for is laid out in the next frame, which the scroll would otherwise be clamped short of.
            repeat(2) { withFrameNanos { } }
            requester.bringIntoView(Rect(0f, 0f, placed.size.width.toFloat(), placed.size.height + covered))
        }
    }
    return bringIntoViewRequester(requester)
        .onGloballyPositioned { coordinates.value = it }
        .drawWithContent {
            drawContent()
            // Drawn over the line, since where its chords stand is only known once it has been drawn.
            if (picked.place.isAdded) {
                placement.anchorOf(picked.place.position)?.let { drawPlaceMark(it, markColor, markBackground) }
            } else {
                chordIndexOf(lyrics, picked.place)?.let { chord ->
                    val isOnBackground = hasBackgrounds && hasChordBackground(lyrics.chords[chord])
                    placement.rowsOf(chord).forEach { bounds ->
                        if (isOnBackground) drawBackgroundMark(bounds, backgroundMargin, placement.isInline, markColor) else drawChordMark(bounds, placement.isInline, markColor)
                    }
                }
            }
        }
}

/**
 * A tint and an outline in the chord colour around a chord drawn at [bounds], its name staying readable through them: a
 * little past its sides, but among the words ([isInline]), where the letters beside it would be crossed.
 */
private fun DrawScope.drawChordMark(bounds: Rect, isInline: Boolean, color: Color) {
    val outset = if (isInline) 0f else CHORD_MARK_OUTSET.toPx()
    val mark = Rect(bounds.left - outset, bounds.top, bounds.right + outset, bounds.bottom)
    val cornerRadius = CornerRadius(CHORD_MARK_CORNER.toPx())
    drawRoundRect(color = color, topLeft = mark.topLeft, size = mark.size, cornerRadius = cornerRadius, alpha = CHORD_MARK_TINT)
    drawRoundRect(color = color, topLeft = mark.topLeft, size = mark.size, cornerRadius = cornerRadius, style = Stroke(CHORD_MARK_STROKE.toPx()))
}

/**
 * An outline around a chord drawn at [bounds] on a background reaching [backgroundMargin] past them: with no tint, which
 * would only dull the chord's name, and clear of the background by a sliver of the page, being of its colour. Among the
 * words ([isInline]) it is clear above and below alone, as the letters beside it would be crossed.
 */
private fun DrawScope.drawBackgroundMark(bounds: Rect, backgroundMargin: Dp, isInline: Boolean, color: Color) {
    val outset = if (isInline) 0f else (backgroundMargin + BACKGROUND_MARK_GAP + CHORD_MARK_STROKE / 2).toPx()
    drawRoundRect(
        color = color,
        topLeft = Offset(bounds.left - outset, bounds.top),
        size = Size(bounds.width + 2 * outset, bounds.height),
        cornerRadius = CornerRadius(BACKGROUND_MARK_CORNER.toPx()),
        style = Stroke(CHORD_MARK_STROKE.toPx()),
    )
}

/**
 * A "+" in the chord colour on a small rounded square hanging from [anchor] as the chord added will; among the words, where
 * it would cover the letters after it, a bar between the two letters the chord will stand between.
 */
private fun DrawScope.drawPlaceMark(anchor: ChordAnchor, color: Color, background: Color) {
    if (anchor.isAmongWords) {
        val width = PLACE_BAR_WIDTH.toPx()
        return drawRoundRect(color = color, topLeft = Offset(anchor.x - width / 2, anchor.top), size = Size(width, anchor.height), cornerRadius = CornerRadius(width / 2))
    }
    val side = anchor.height * MARK_SIZE
    val left = if (anchor.isRightToLeft) anchor.x - side else anchor.x
    val top = anchor.top + (anchor.height - side) / 2
    drawRoundRect(color = background, topLeft = Offset(left, top), size = Size(side, side), cornerRadius = CornerRadius(side / 4))
    val center = Offset(left + side / 2, top + side / 2)
    val arm = side * PLUS_ARM
    val stroke = 2.dp.toPx()
    drawLine(color, center - Offset(arm, 0f), center + Offset(arm, 0f), stroke)
    drawLine(color, center - Offset(0f, arm), center + Offset(0f, arm), stroke)
}

/** Where the line was last placed, read only by the effect, so a move recomposes nothing. */
private class LineCoordinates {
    var value: LayoutCoordinates? = null
}

/** The room kept between the line and the sheet's top. */
private val PLACE_MARGIN = 16.dp

/** How wide the bar marking a place among the words is. */
private val PLACE_BAR_WIDTH = 3.dp

/** How far the mark of the chord edited reaches past its name's sides, its corners, its outline, and how strong its tint is. */
private val CHORD_MARK_OUTSET = 3.dp
private val CHORD_MARK_CORNER = 4.dp
private val CHORD_MARK_STROKE = 2.dp
private const val CHORD_MARK_TINT = 0.24f

/** The page left between a chord's background and the outline around it, and that outline's corners, rounder for standing further out. */
private val BACKGROUND_MARK_GAP = 1.dp
private val BACKGROUND_MARK_CORNER = 6.dp

/** The mark's side as a share of the chord row's height, and its plus sign's arm as a share of the side. */
private const val MARK_SIZE = 0.8f
private const val PLUS_ARM = 0.28f
