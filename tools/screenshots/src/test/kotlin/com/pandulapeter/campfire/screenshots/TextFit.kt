/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import com.pandulapeter.campfire.data.model.preferences.AppLanguage

/** The app's languages, every one a user can pick. */
internal val APP_LANGUAGES = AppLanguage.entries - AppLanguage.SYSTEM_DEFAULT

/**
 * The layout of the text the node [matcher] finds, its own `Text` rather than the merged button around it, so the
 * matcher is applied to the unmerged tree. A copy a layout only measures is composed but never placed, and is not read.
 */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.textLayout(matcher: SemanticsMatcher): TextLayoutResult {
    val shown = onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().filter { it.layoutInfo.isPlaced }
    check(shown.size == 1) { "${shown.size} texts are shown where one was expected: ${matcher.description}" }
    return shown.single().textLayout
}

/** The layout of this node's text, as its `Text` reports it. */
internal val SemanticsNode.textLayout: TextLayoutResult
    get() = mutableListOf<TextLayoutResult>().also { val _ = config[SemanticsActions.GetTextLayoutResult].action?.invoke(it) }.single()

/**
 * Whether the whole text is shown: no line dropped past the maximum (where an ellipsis would cut the last one shown),
 * nothing taller than the room it was given, and no line wider than the text's own width. Not read from
 * `isLineEllipsized`, which Skiko's paragraph, the one the desktop JVM these tests run on draws with, answers false for
 * every line, cut or not; nor from `didOverflowWidth`, which compares the text's width with the paragraph's, laid out
 * as wide as the room offered, and so is true of any text shorter than its room.
 */
internal val TextLayoutResult.isWhole
    get() = !multiParagraph.didExceedMaxLines && !didOverflowHeight &&
        !hasLineWiderThanItself

/**
 * Whether the text is whole as [isWhole] asks, except that a line's leading may reach past a control's fixed height:
 * a stepper is exactly as tall as the song's controls, and at a large system text size its value's line height outgrows
 * it by a pixel above and below its letters, which is not drawn. Only the letters themselves, laid out without that
 * leading, must fit the height.
 */
internal val TextLayoutResult.fitsItsRoom
    get() = isWhole ||
        !multiParagraph.didExceedMaxLines &&
        !hasLineWiderThanItself &&
        lettersHeight() <= size.height + 0.5f

/**
 * Whether a line is wider than the text it is in. Never one laid out in a room without an end, where a text written from
 * the right has its lines so far from zero that their width is lost in the rounding.
 */
private val TextLayoutResult.hasLineWiderThanItself
    get() = layoutInput.constraints.hasBoundedWidth && (0 until lineCount).any { getLineRight(it) - getLineLeft(it) > size.width + 0.5f }

/** How tall this text's lines are without the leading their line height adds. */
private fun TextLayoutResult.lettersHeight() = TextMeasurer(layoutInput.fontFamilyResolver, LocaleList("en"), layoutInput.density, layoutInput.layoutDirection)
    .measure(
        text = layoutInput.text,
        style = layoutInput.style.copy(lineHeight = TextUnit.Unspecified),
        maxLines = layoutInput.maxLines,
        constraints = Constraints(maxWidth = size.width),
    ).size.height

/** Whether a line ends between two letters of one word, which reads as two words. */
internal val TextLayoutResult.breaksAWord: Boolean
    get() {
        val text = layoutInput.text.text
        return (0 until lineCount - 1).any { line ->
            val end = getLineEnd(line, visibleEnd = true)
            end in 1 until text.length && text[end - 1].isLetter() && text[end].isLetter()
        }
    }
