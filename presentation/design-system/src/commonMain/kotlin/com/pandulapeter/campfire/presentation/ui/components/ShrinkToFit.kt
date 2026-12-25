/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.ceil

/**
 * Fits text into the room it is given before the text's overflow (an ellipsis) cuts it, trying in this order:
 *
 * 1. one line, from [maxFontSize] down to [minFontSize] in [stepSize] steps;
 * 2. as many lines as the text may take (its `maxLines`, or [linesFirst] where that is fewer), over the same sizes, with
 *    every word on one line, a word with a dash in it too;
 * 3. the same lines, and then all of the text's, over the same sizes, a line ending after a dash as well but never between
 *    two letters;
 * 4. the same down to [minFontSize] with the system's text size taken off, so that a label whole at the ordinary text
 *    size is never cut at a larger one, however little of the larger size is left to it.
 *
 * With [wrapsFirst], for text that wraps as it is, the first two are left out: it is made smaller only for a word wider than
 * its room, or for lines past [linesFirst] and then past its maximum. A word no size can keep whole (an address, a file's name) leaves it at
 * the largest size its lines allow, as it is broken either way.
 *
 * Compose's own [TextAutoSize.StepBased] judges an ellipsized line by `isLineEllipsized`, which Skiko (desktop, iOS,
 * the web) always answers false, so there it never shrinks anything; a line past the text's maximum is what every
 * platform reports.
 */
data class ShrinkToFit(
    private val minFontSize: TextUnit,
    private val maxFontSize: TextUnit,
    private val wrapsFirst: Boolean = false,
    private val linesFirst: Int = Int.MAX_VALUE,
    private val stepSize: TextUnit = 0.25.sp,
) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        val smallest = minFontSize.toPx()
        val largest = maxFontSize.toPx()
        val step = stepSize.toPx()
        var measured = Float.NaN
        val layoutAt = { size: Float ->
            measured = size
            performLayout(constraints, text, size.toSp())
        }
        val isWholeIn = { lines: Int -> { size: Float -> layoutAt(size).let { layout -> !layout.isCut && layout.lineCount <= lines && !layout.breaksWordIn(constraints) } } }
        val isWhole = isWholeIn(Int.MAX_VALUE)
        val isWholeInLines = { lines: Int -> { size: Float -> layoutAt(size).let { layout -> !layout.isCut && layout.lineCount <= lines && !layout.hasWordWiderThan(constraints) } } }
        val chosen = (if (wrapsFirst) null else largestFittingSizeOrNull(smallest, largest, step, isWholeInLines(1)))
            ?: (if (wrapsFirst) null else largestFittingSizeOrNull(smallest, largest, step, isWholeInLines(linesFirst)))
            ?: (if (linesFirst == Int.MAX_VALUE) null else largestFittingSizeOrNull(smallest, largest, step, isWholeIn(linesFirst)))
            ?: largestFittingSizeOrNull(smallest, largest, step, isWhole)
            ?: largestFittingSizeOrNull(smallestShrunkSize(minFontSize).toPx(), smallest, step, isWhole)
            ?: (if (wrapsFirst) largestFittingSizeOrNull(smallest, largest, step) { !layoutAt(it).isCut } else null)
            ?: smallest
        // Compose keeps the layout made last where it is of the size returned, and otherwise makes that size the text's
        // own, which every later intrinsic size is then answered at: the text would ask for another width once laid out.
        if (measured != chosen) {
            val _ = layoutAt(chosen)
        }
        return chosen.toSp()
    }
}

/** [ShrinkToFit] for a text of [this] size, down to [minScale] of it. */
fun TextUnit.shrinkToFit(minScale: Float = MIN_LABEL_SCALE, wrapsFirst: Boolean = false, linesFirst: Int = Int.MAX_VALUE) =
    ShrinkToFit(minFontSize = this * minScale, maxFontSize = this, wrapsFirst = wrapsFirst, linesFirst = linesFirst)

/**
 * This style with its letter spacing in the letters' own size, so that it shrinks with them under [ShrinkToFit], which
 * sets the size alone: a fixed spacing is a sixth of a short label's width at its smallest. The same at the style's own size.
 */
fun TextStyle.withShrinkingLetterSpacing() = if (letterSpacing.isSp && fontSize.isSp) copy(letterSpacing = (letterSpacing.value / fontSize.value).em) else this

/** The smallest size [ShrinkToFit] tries for a text of at least [minFontSize]: that size with the system's text size taken off. */
fun Density.smallestShrunkSize(minFontSize: TextUnit): TextUnit = minOf(minFontSize.value.dp.toPx(), minFontSize.toPx()).toSp()

/** Whether a layout leaves text out: lines past its maximum, or a line wider or taller than its room. */
private val TextLayoutResult.isCut get() = multiParagraph.didExceedMaxLines || didOverflowWidth || didOverflowHeight

/** Whether a word of the text is wider than its room, one with a dash in it ("Bebop-melodisch") counting as one word on some platforms. */
internal fun TextLayoutResult.hasWordWiderThan(constraints: Constraints) =
    constraints.hasBoundedWidth && multiParagraph.intrinsics.minIntrinsicWidth > constraints.maxWidth

/** Whether a word of the text is broken between its letters, rather than after a dash in it. */
fun TextLayoutResult.breaksWordIn(constraints: Constraints) = hasWordWiderThan(constraints) &&
    (0 until lineCount - 1).any { isBrokenInsideWord(layoutInput.text.text, getLineEnd(it)) }

/** Whether a line of [text] ending before [index] ends inside a word: not at a blank, after a dash, or in a script written without blanks. */
internal fun isBrokenInsideWord(text: String, index: Int): Boolean {
    val before = text.take(index).lastOrNull { it.category != CharCategory.FORMAT || canEndLineAfter(it) } ?: return false
    val after = text.drop(index).firstOrNull { it.category != CharCategory.FORMAT } ?: return false
    return !canEndLineAfter(before) && !after.isWhitespace() && !isWrittenWithoutBlanks(after)
}

/** Whether a line can end after [character] without breaking a word: a blank, a dash, or a letter of a script written without blanks. */
fun canEndLineAfter(character: Char) = character.isWhitespace() || character.category == CharCategory.DASH_PUNCTUATION ||
    character == SOFT_HYPHEN || character == ZERO_WIDTH_SPACE || isWrittenWithoutBlanks(character)

private fun isWrittenWithoutBlanks(character: Char) = SCRIPTS_WITHOUT_BLANKS.any { character in it }

private const val SOFT_HYPHEN = '\u00AD'
private const val ZERO_WIDTH_SPACE = '\u200B'

/** Thai, kana and the ideographs, Korean (which has blanks, but may be broken at any syllable), and the compatibility ideographs. */
private val SCRIPTS_WITHOUT_BLANKS = listOf('\u0E00'..'\u0E7F', '\u3040'..'\u9FFF', '\uAC00'..'\uD7AF', '\uF900'..'\uFAFF')

/** The largest size [largestFittingSize] finds, or null where the text fits at none of them. */
internal fun largestFittingSizeOrNull(smallest: Float, largest: Float, step: Float, fits: (Float) -> Boolean): Float? =
    if (fits(largest)) largest else largestFittingSize(smallest, largest, step, fits).takeIf { it < largest && (it > smallest || fits(it)) }

/**
 * The largest of [smallest], [smallest] + [step], … up to [largest] (itself a candidate) that [fits], or [smallest]
 * where none does. A binary search over the steps, since each candidate is a text layout; it takes the sizes that fit
 * to be the ones below some size, as a text's do.
 */
internal fun largestFittingSize(smallest: Float, largest: Float, step: Float, fits: (Float) -> Boolean): Float {
    if (largest <= smallest || step <= 0f) return smallest
    val count = ceil((largest - smallest) / step - STEP_TOLERANCE).toInt()
    val size = { index: Int -> minOf(smallest + index * step, largest) }
    var low = 0
    var high = count
    while (low < high) {
        val middle = (low + high + 1) / 2
        if (fits(size(middle))) low = middle else high = middle - 1
    }
    return size(low)
}

/** Keeps a range that is a whole number of steps, give or take a float's rounding, from counting one step too many. */
private const val STEP_TOLERANCE = 1e-4f

/** How small a label is made before it wraps or is cut short: smaller reads as another kind of text. */
const val MIN_LABEL_SCALE = 0.75f
