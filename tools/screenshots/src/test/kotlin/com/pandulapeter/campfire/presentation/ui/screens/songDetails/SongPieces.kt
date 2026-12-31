/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_image
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.tap

/**
 * Opens the song titled [title] from the songs list, scrolling the list to it, and waits for its page to be laid out. The
 * row is tapped as a finger does, since a mouse would be left hovering over whatever the song puts under it, a tooltip
 * and all.
 */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.openSong(title: String) {
    onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title))
    tap(hasText(title) and hasClickAction())
    waitUntil(timeoutMillis = OPEN_TIMEOUT_MILLIS) { songViewport() != null }
    waitForIdle()
}

/** A line of text, or a block drawn rather than written (tablature, chord diagrams), where it is in the song. */
internal data class Piece(val text: String, val occurrence: Int, val bounds: Rect) {
    val key get() = text to occurrence
}

/**
 * The words of [drawn], a line of lyrics as it is drawn, for comparing with the song's text: its chords leave a zero-width
 * space where a row may end, and pad the words under them with non-breaking spaces, which also stand for the spaces a
 * chord's name reaches over.
 */
internal fun wordsOf(drawn: String) = drawn.replace(ZERO_WIDTH_SPACE, "").replace(SPACES, " ").trim()

private val isSongViewport = SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

/**
 * The scroll the open song is read in: the first one holding a piece of it, or a picture, which a song may be nothing but
 * now that its playing controls are in the dock rather than above its first line.
 */
@OptIn(ExperimentalTestApi::class)
internal fun AppTestScope.songViewport(): SemanticsNode? {
    val picture = string(Res.string.song_image)
    return onAllNodes(isSongViewport, useUnmergedTree = true).fetchSemanticsNodes().firstOrNull { node ->
        node.children.isNotEmpty() && (songPieces(node, 0f).isNotEmpty() || node.holds { picture in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() })
    }
}

/** Whether a node under this one is one [predicate] picks. */
private fun SemanticsNode.holds(predicate: (SemanticsNode) -> Boolean): Boolean = children.any { predicate(it) || it.holds(predicate) }

internal fun SemanticsNode.scroll() = config[SemanticsProperties.VerticalScrollAxisRange].value()

/**
 * The pieces of the song in [viewport], [songTop] being where the top of the song is on screen, in the order they are
 * read: every line of every text, and every block drawn rather than written. A card drawn behind a chorus has a shape
 * and nothing to read, and an icon has a role. A line reaches from its top, where chords are drawn over it, to as far
 * as its letters can reach below it, not over the leading its line height adds, where a row's divider may be drawn.
 */
internal fun songPieces(viewport: SemanticsNode, songTop: Float): List<Piece> {
    val pieces = mutableListOf<Pair<String, Rect>>()
    fun visit(node: SemanticsNode) {
        val bounds = node.unclippedBounds().translate(0f, -songTop)
        val layout = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.let { action ->
            mutableListOf<TextLayoutResult>().also { val _ = action(it) }.firstOrNull()
        }
        when {
            layout != null -> {
                val descent = layout.descent()
                (0 until layout.lineCount).forEach { line ->
                    pieces += layout.layoutInput.text.text.substring(layout.getLineStart(line), layout.getLineEnd(line)) to Rect(
                        left = bounds.left,
                        top = bounds.top + layout.getLineTop(line).coerceAtLeast(0f),
                        right = bounds.right,
                        bottom = bounds.top + minOf(layout.getLineBottom(line), layout.getLineBaseline(line) + descent, bounds.height),
                    )
                }
            }
            node.children.isEmpty() && bounds.height > 0f && node.config.getOrNull(SemanticsProperties.Role) == null &&
                node.config.getOrNull(SemanticsProperties.Shape) == null ->
                pieces += node.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString().orEmpty() to bounds
            else -> node.children.forEach(::visit)
        }
    }
    viewport.children.forEach(::visit)
    val occurrences = mutableMapOf<String, Int>()
    return pieces.map { (text, bounds) -> Piece(text = text, occurrence = occurrences.merge(text, 1, Int::plus)!!, bounds = bounds) }
}

/** How far the letters of this text's style can reach below their baseline, without the leading its line height adds. */
private fun TextLayoutResult.descent() = descents.getOrPut(layoutInput.style) {
    TextMeasurer(layoutInput.fontFamilyResolver, LocaleList("en"), layoutInput.density, layoutInput.layoutDirection)
        .measure(DESCENT_SAMPLE, layoutInput.style.copy(lineHeight = TextUnit.Unspecified))
        .let { it.size.height - it.firstBaseline }
}

private val descents = mutableMapOf<TextStyle, Float>()

internal fun SemanticsNode.unclippedBounds() = Rect(offset = positionInRoot, size = Size(size.width.toFloat(), size.height.toFloat()))

private const val OPEN_TIMEOUT_MILLIS = 10_000L
private const val DESCENT_SAMPLE = "gjpqy"
private const val ZERO_WIDTH_SPACE = "\u200B"

/** A regular expression's `\s` alone leaves out the non-breaking space on the JVM. */
private val SPACES = Regex("[\\s\u00A0]+")
