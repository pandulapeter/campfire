/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.animation.core.animate
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import com.pandulapeter.campfire.presentation.ui.notation.NotationRun
import com.pandulapeter.campfire.presentation.ui.notation.NotationSystemPaint
import com.pandulapeter.campfire.presentation.ui.notation.drawNotationSystem
import com.pandulapeter.campfire.presentation.ui.notation.inSlot
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * One piece of a run of `{start_of_abc}` lines drawn as staff notation: the system at [slot], or every system from
 * there on where it [isLastSlot], and nothing where the tune has no system there. A run is cut into as many slots as
 * its text would be ([runSlotCount]), so the section is cut between systems the way it is between the rows of a tab.
 *
 * The systems are drawn [NotationRun.unitSize] pixels to the SVG unit, the size the song's text asks for now, or
 * smaller where that would be wider than the column; the rendering a resize or a pinch asks for follows once it has
 * settled, so until then the systems before it are scaled, and the height a slot answers for any width is known at
 * once, which lets the section be measured at every width the column layout tries (see [SongTabBlock]). A rendering
 * that replaces one the reader changed ([NotationRun.isRerendered]) cross-fades with it ([NotationCrossfade]) rather
 * than fading in from nothing, which would blink the tune out for a moment; the slot takes its new height at once, and
 * the sections around it glide to their new places ([SectionMotion]). Where the backing plays the tune, its bar heard is
 * lit, and the bars before it are dimmed as played. In a right-to-left song ([isAtEnd]) a page
 * narrower than the line is drawn at the line's end, as the PDF draws it ([runShiftAtLineEnd]).
 *
 * @param description What a screen reader is told the whole tune says, by its first slot alone; null for any other slot,
 * so that only the chunk holding the first slot works it out.
 */
@Composable
internal fun SongNotationBlock(
    modifier: Modifier = Modifier,
    run: NotationRun,
    description: String?,
    slot: Int,
    isLastSlot: Boolean,
    isAtEnd: Boolean,
) {
    val colors = NotationColors(color = MaterialTheme.colorScheme.onSurface, chordColor = LocalSecondAccentColor.current, background = LocalSectionBackground.current.takeOrElse { MaterialTheme.colorScheme.surface })
    val crossfade = rememberNotationCrossfade(run)
    val shown = run.systems.inSlot(slot, isLastSlot)
    val unitSize = run.unitSize
    val pageWidth = run.systems.pageWidth()
    val hasChordBackgrounds = LocalChordBackgrounds.current
    val change = LocalSongChange.current
    val noteLight = rememberTuneNoteLight(run.tune)
    val litColor = MaterialTheme.colorScheme.secondaryContainer
    Layout(
        // The notation is drawn, so a screen reader is told what it says instead, by the run's first piece.
        modifier = modifier
            .then(if (slot == 0) Modifier.semantics { description?.let { contentDescription = it } }.onSizeChanged { run.onPlaced(it.width) } else Modifier)
            .drawBehind {
                val progress = crossfade.progress
                val chordAlpha = change.chordBackgroundsAlpha()
                crossfade.leaving?.let { leaving ->
                    drawSystems(leaving.systems.inSlot(slot, isLastSlot), leaving.systems.pageWidth(), unitSize, leaving.measuredUnitSize, colors.faded(1f - progress, chordAlpha), hasChordBackgrounds, isAtEnd)
                }
                drawSystems(shown, pageWidth, unitSize, run.measuredUnitSize, colors.faded(progress, chordAlpha), hasChordBackgrounds, isAtEnd, noteLight?.let { TuneLightDrawing(it, litColor, run.systems, slot) })
            },
        measurePolicy = notationSlotMeasurePolicy(run, shown, pageWidth),
    )
}

/**
 * How a slot of [run] showing [shown] systems of a page [pageWidth] units wide is measured. Asked how wide it would be,
 * it answers the widest column a tune can have, not the page it was engraved for, so its column is never narrowed to an
 * engraving that is about to follow the column; asked the least it needs, it answers the narrowest page, since it is
 * engraved again for whatever column it is given, so no column (a strip's, which widens for a section that does not
 * wrap) is widened for it either. Its height at any width is the systems scaled down to fit it.
 */
private fun notationSlotMeasurePolicy(run: NotationRun, shown: List<NotationSystemPaint>, pageWidth: Float) = object : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val width = constraints.maxWidth
        val naturalWidth = ceil(run.maxWidth).toInt()
        val scale = scaleAt(if (width == Constraints.Infinity) naturalWidth else width, pageWidth, run.unitSize)
        val height = ceil(shown.sumOf { it.height.toDouble() } * scale).toInt()
        return layout(
            width = if (width == Constraints.Infinity) naturalWidth else width,
            height = height.coerceIn(constraints.minHeight, constraints.maxHeight),
        ) {}
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = ceil(run.minWidth).toInt()
}

internal fun List<NotationSystemPaint>.pageWidth() = maxOfOrNull { it.width } ?: 0f

/** The pixels to the SVG unit a page [pageWidth] units wide is drawn at in [width] pixels: [unitSize], or less to fit. */
internal fun scaleAt(width: Int, pageWidth: Float, unitSize: Float) = if (pageWidth <= 0f) unitSize else minOf(unitSize, width / pageWidth)

private fun DrawScope.drawSystems(
    systems: List<NotationSystemPaint>,
    pageWidth: Float,
    unitSize: Float,
    measuredUnitSize: Float,
    colors: NotationColors,
    hasChordBackgrounds: Boolean,
    isAtEnd: Boolean,
    noteLight: TuneLightDrawing? = null,
) {
    val scale = scaleAt(size.width.roundToInt(), pageWidth, unitSize)
    translate(left = runShiftAtLineEnd(isAtEnd, size.width, pageWidth * scale)) {
        var top = 0f
        systems.forEachIndexed { index, system ->
            val played = noteLight?.let { playedPartsOf(it.systems, it.firstSystem + index, it.light) }.orEmpty().map { (part, dimming) ->
                Rect(part.left * scale, top + part.top * scale, part.right * scale, top + part.bottom * scale) to dimming
            }
            // Words and slurs may reach past the system's box, so the layer takes in the systems beside it too.
            val height = system.height * scale
            drawDimmingPlayed(bounds = Rect(-size.width, top - height, 2 * size.width, top + 2 * height), played = played) {
                val litBar: (DrawScope.() -> Unit)? = noteLight?.let { { drawLitBar(system, it.light, it.color) } }
                litBar?.let { inUnitsOf(top, scale, it) }
                drawNotationSystem(
                    system = system,
                    top = top,
                    scale = scale,
                    unitSize = measuredUnitSize,
                    color = colors.color,
                    chordColor = colors.chordColor,
                    background = colors.background,
                    hasChordBackgrounds = hasChordBackgrounds,
                    onKnockouts = litBar,
                )
                noteLight?.let { inUnitsOf(top, scale) { drawLitNotes(system, measuredUnitSize, it.light, colors.chordColor) } }
            }
            top += height
        }
    }
}

/**
 * What lights a tune the backing plays: its [light], drawn in [color], and the run's [systems], the first one drawn being
 * the one at [firstSystem], by which the bars played before the one lit are dimmed ([playedPartsOf]).
 */
private class TuneLightDrawing(val light: TuneNoteLight, val color: Color, val systems: List<NotationSystemPaint>, val firstSystem: Int)

/** Draws [block] in the units of the system drawn from [top] at [scale] pixels to its unit. */
private fun DrawScope.inUnitsOf(top: Float, scale: Float, block: DrawScope.() -> Unit) = translate(top = top) { scale(scale = scale, pivot = Offset.Zero, block = block) }

/**
 * The colours a rendering is drawn in, each faded together with the rest of it by a cross-fade, and its chords by a
 * change of theirs too.
 */
private class NotationColors(val color: Color, val chordColor: Color, val background: Color) {
    fun faded(alpha: Float, chordAlpha: Float) = NotationColors(color.fade(alpha), chordColor.fade(alpha * chordAlpha), background.fade(alpha))

    private fun Color.fade(alpha: Float) = copy(alpha = this.alpha * alpha)
}

/**
 * The rendering a newer one of the same run replaced ([leaving]), drawn fading out as the newer one fades in, both by
 * [progress], which is state: read it where it is drawn. Each rendering is told apart by its systems, which the rendering
 * holds for as long as it stands, while a [NotationRun] is made again on every composition.
 */
private class NotationCrossfade(var systems: List<NotationSystemPaint>) {
    var leaving by mutableStateOf<NotationRun?>(null)
    var progress by mutableFloatStateOf(1f)
    var lastRun: NotationRun? = null
}

/**
 * Starts a cross-fade wherever [run] is a rendering the reader asked for in place of the one before it. The fade is
 * decided while composing rather than in the effect that animates it, which only runs once the frame has been drawn: the
 * newer rendering would otherwise be drawn whole for a frame before it starts from nothing.
 */
@Composable
private fun rememberNotationCrossfade(run: NotationRun): NotationCrossfade {
    val crossfade = remember { NotationCrossfade(run.systems) }
    if (run.systems != crossfade.systems) {
        crossfade.systems = run.systems
        // A rendering that arrives while the one before it is still mostly faint (a few steps of the text size in a row)
        // takes its place in the fade under way, so the rendering that was showing never snaps back to full opacity.
        if (!run.isRerendered || crossfade.leaving == null || crossfade.progress >= HALFWAY) {
            crossfade.leaving = crossfade.lastRun?.takeIf { run.isRerendered }
            crossfade.progress = if (crossfade.leaving == null) 1f else 0f
        }
    }
    crossfade.lastRun = run
    val spec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    LaunchedEffect(crossfade.leaving) {
        if (crossfade.leaving == null) return@LaunchedEffect
        animate(initialValue = crossfade.progress, targetValue = 1f, animationSpec = spec) { value, _ -> crossfade.progress = value }
        crossfade.leaving = null
    }
    return crossfade
}

private const val HALFWAY = 0.5f
