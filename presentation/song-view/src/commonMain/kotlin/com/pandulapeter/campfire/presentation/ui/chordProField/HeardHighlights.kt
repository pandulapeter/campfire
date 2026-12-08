/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.TextLayoutResult

/**
 * What a backing plays now, as ranges of the field's text: the [bar] heard in its grid and the [steps] heard in its
 * tracks, drawn behind the letters.
 */
@Immutable
class HeardHighlights(
    val bar: IntRange?,
    val steps: List<IntRange>,
)

/**
 * Draws [heard] behind the text laid out as [layout] says, in the primary colour the Backing screen's Visual side lights
 * what it plays in, softly, so the letters keep their own colours. Both are read while drawing only, so a step heard
 * redraws the field and neither composes nor lays it out again; the layout is snapshot state, so a text laid out anew
 * draws again too. Placed where its coordinates are the text layout's, inside the field's margins.
 */
@Composable
internal fun Modifier.heardHighlights(heard: () -> HeardHighlights?, layout: () -> TextLayoutResult?): Modifier {
    val color = MaterialTheme.colorScheme.primary
    return drawBehind {
        val highlights = heard() ?: return@drawBehind
        val textLayout = layout() ?: return@drawBehind
        val length = textLayout.layoutInput.text.length
        fun light(range: IntRange, alpha: Float) {
            if (range.isEmpty() || range.last >= length) return
            drawPath(textLayout.getPathForRange(range.first, range.last + 1), color.copy(alpha = alpha))
        }
        highlights.bar?.let { light(it, BAR_ALPHA) }
        highlights.steps.forEach { light(it, STEP_ALPHA) }
    }
}

private const val BAR_ALPHA = 0.16f
private const val STEP_ALPHA = 0.32f
