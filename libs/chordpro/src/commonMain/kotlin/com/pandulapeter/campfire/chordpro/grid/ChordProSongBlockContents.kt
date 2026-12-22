/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProImageDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.MARK

/** Everything a [SongBlock] holds, in order ([SongBlock.contents]), read from its written lines as [ChordProSongBlockLines] reads its lyrics. */
internal object ChordProSongBlockContents {

    /**
     * The contents of a block among [scanned] (in order of their lines) from the one at [from] until the written line
     * [lastLine], whose lyric and blank lines are [lines]: its own lines [skipped] (its start, end, or heading, and its sung-over and style lines) left out.
     */
    fun contentsOf(scanned: List<ChordProLineScanner.ScannedLine>, from: Int, lastLine: Int, lines: List<SongBlockLine>, skipped: Set<Int>): List<SongBlockContent> {
        val lineAt = lines.indices.associateBy { lines[it].line }
        val contents = mutableListOf<SongBlockContent>()
        for (at in from until scanned.size) {
            val line = scanned[at]
            if (line.index > lastLine) break
            if (line.index in skipped) continue
            val end = line.index + line.writtenLines.size - 1
            // A `#` line never reaches the song, but it is the player's own, so it is shown and moved as written.
            if (line.isSourceComment) {
                contents.addRun(kind = SongBlockContent.Kind.OTHER, selector = null, isStart = false, line = line.index, end = end)
                continue
            }
            val directive = line.directive
            // A stroke is part of the line it is drawn on, which it moves with.
            if (directive?.name == MARK) continue
            // A comment for some players is theirs to read, so it is shown as one, named for them by its selector.
            val style = directive?.name?.let { COMMENT_STYLES[ChordProConditionals.conditionalBaseOf(it) ?: it] }
            val ownKind = kindOf(line)
            // A change the pane can read is a chip of its own; one it cannot is shown as written with the rest.
            val change = if (ownKind == null && directive != null && style == null) {
                ChordProBlockChanges.changeOf(directive.name, directive.value, line.raw, line.index, end)
            } else {
                null
            }
            val kind = ownKind ?: SongBlockContent.Kind.OTHER.takeIf { directive != null && style == null && change == null }
            when {
                change != null -> contents += change
                // Each picture is an item of its own, with its own sheet, however many stand in a row.
                kind == SongBlockContent.Kind.PICTURE && directive?.name == ChordProImageDirectives.IMAGE ->
                    contents += SongBlockContent.Other(kind = kind, selector = null, line = line.index, lastLine = end)
                kind != null -> contents.addRun(
                    kind = kind,
                    selector = directive?.name?.let(ChordProEnvironments::selectorOf),
                    isStart = directive?.name?.let(ChordProEnvironments::startOfEnvironment) != null,
                    line = line.index,
                    end = end,
                )
                directive != null && style != null ->
                    contents += SongBlockContent.Comment(directive.value.orEmpty().trim(), style, line.index, end, ChordProConditionals.selectorOn(line.raw))
                else -> lineAt[line.index]?.let { contents += SongBlockContent.Line(it, line.index, lines[it].lastLine) }
            }
        }
        return contents
    }

    /**
     * The lines [line] to [end], of [kind], added as a run of their own, or to the run before where it is of that kind. A
     * start line ([isStart]) joins that run only where it also has the run's [selector], so that a guitar's tab written
     * straight after a ukulele's stays a row of its own; the lines inside a run (a tab's own, its end) join it whatever
     * they read.
     */
    private fun MutableList<SongBlockContent>.addRun(kind: SongBlockContent.Kind, selector: String?, isStart: Boolean, line: Int, end: Int) {
        val previous = lastOrNull()
        if (previous is SongBlockContent.Other && previous.kind == kind && (!isStart || previous.selector == selector)) {
            set(lastIndex, previous.copy(lastLine = end))
        } else {
            add(SongBlockContent.Other(kind = kind, selector = selector, line = line, lastLine = end))
        }
    }

    /** What [line] is part of where it is no lyric, blank, or comment line: a tab, a grid, notation, or a picture. */
    private fun kindOf(line: ChordProLineScanner.ScannedLine): SongBlockContent.Kind? {
        val name = line.directive?.name
        if (name == ChordProImageDirectives.IMAGE) return SongBlockContent.Kind.PICTURE
        val environment = (if (name?.let(ChordProEnvironments::startOfEnvironment) != null) line.environmentAfter else line.environment) ?: return null
        return when (environment.substringBefore('-')) {
            "tab" -> SongBlockContent.Kind.TAB
            "grid" -> SongBlockContent.Kind.GRID
            "abc", "ly" -> SongBlockContent.Kind.SHEET_MUSIC
            "svg" -> SongBlockContent.Kind.PICTURE
            "textblock" -> SongBlockContent.Kind.OTHER
            else -> null
        }
    }

    private val COMMENT_STYLES = mapOf(
        "comment" to CommentStyle.PLAIN,
        "c" to CommentStyle.PLAIN,
        "highlight" to CommentStyle.PLAIN,
        "comment_italic" to CommentStyle.ITALIC,
        "ci" to CommentStyle.ITALIC,
        "comment_box" to CommentStyle.BOX,
        "cb" to CommentStyle.BOX,
    )
}
