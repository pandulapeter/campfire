/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.notation

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.drawText
import com.pandulapeter.campfire.presentation.ui.songView.chordNameColorOn

/**
 * Draws [system] with its top left corner at [top], [scale] pixels to the SVG unit. Everything is drawn in [color] but
 * chord symbols, which are drawn in [chordColor], as the chords over the lyrics are, and the boxes behind a
 * tablature's frets, which are the page's [background] and cut the strings under them; the colours are only given here,
 * so a theme cross-fade draws again without anything being laid out again.
 *
 * With [hasChordBackgrounds] each chord symbol stands on a background of the chords' colour
 * ([NotationSystemPaint.chordBackgrounds]), over whatever of the music is behind it.
 *
 * [onKnockouts] draws, in the system's units, what is to show in those boxes over the background: a light behind the
 * system, which they would otherwise cut too.
 *
 * Words were laid out at [unitSize] pixels to the unit ([NotationPainter.unitSize]), so they are scaled by what is left
 * of [scale] once that is taken out.
 */
internal fun DrawScope.drawNotationSystem(
    system: NotationSystemPaint,
    top: Float,
    scale: Float,
    unitSize: Float,
    color: Color,
    chordColor: Color,
    background: Color,
    hasChordBackgrounds: Boolean = false,
    onKnockouts: (DrawScope.() -> Unit)? = null,
) =
    translate(top = top) {
        scale(scale = scale, pivot = Offset.Zero) {
            drawPath(path = system.fills, color = color)
            system.strokes.forEach { stroke ->
                drawPath(
                    path = stroke.path,
                    color = color,
                    style = Stroke(width = stroke.width, pathEffect = stroke.dashes?.let { PathEffect.dashPathEffect(it.toFloatArray()) }),
                )
            }
            drawPath(path = system.knockouts, color = background)
            if (onKnockouts != null && !system.knockouts.isEmpty) clipPath(system.knockouts) { onKnockouts() }
            if (hasChordBackgrounds) system.chordBackgrounds.forEach { box ->
                drawRoundRect(color = chordColor, topLeft = box.topLeft, size = box.size, cornerRadius = CornerRadius(box.height * CORNER_PER_HEIGHT))
            }
            val nameColor = if (hasChordBackgrounds) chordNameColorOn(chordColor).copy(alpha = chordColor.alpha) else chordColor
            system.texts.forEach { text ->
                drawText(text, unitSize, color = if (text.isChord) nameColor else color)
            }
        }
    }

/** Draws [text] of a system in the system's units, its words laid out at [unitSize] pixels to the unit. */
internal fun DrawScope.drawText(text: NotationTextPaint, unitSize: Float, color: Color, alpha: Float = 1f) =
    translate(left = text.x, top = text.baseline) {
        scale(scale = 1f / unitSize, pivot = Offset.Zero) {
            drawText(
                textLayoutResult = text.layout,
                color = color,
                topLeft = Offset(0f, -text.layout.firstBaseline),
                alpha = alpha,
            )
        }
    }

/** How round a chord symbol's background is, as the one behind a chord over the lyrics looks. */
private const val CORNER_PER_HEIGHT = 0.27f
