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
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines

/**
 * The comments among a block's lines ([SongBlockContent.Comment]) written, added, and removed, as the editor's Visual pane
 * does: a comment named by its written lines, a place for a new one by its block's place among the blocks and a line's
 * place among its [SongBlock.lines]. Every other line is kept; an edit naming no such comment, block, or line gives null.
 */
public object ChordProBlockComments {

    /**
     * [text] with the comment [comment] saying [words] instead, written on one line in its own directive (`{ci}` stays
     * `{ci}`, so its style is kept) and its indent: line breaks typed are spaces, and braces, which would end the directive
     * or open another, are left out. Null where its first written line is no comment, or [words] say nothing.
     */
    public fun withCommentWritten(text: String, comment: SongBlockContent.Comment, words: String): String? {
        val written = ChordProLines.splitLines(text)
        if (comment.lastLine !in written.indices || comment.line > comment.lastLine) return null
        val name = commentNameOf(written[comment.line]) ?: return null
        val value = valueOf(words) ?: return null
        val indent = written[comment.line].takeWhile { it == ' ' || it == '\t' }
        val result = written.subList(0, comment.line) + "$indent{$name: $value}" + written.subList(comment.lastLine + 1, written.size)
        return ChordProLines.joinLines(result, text)
    }

    /**
     * [text] with the comment [comment] written in the directive of [style] (`{comment}`, `{comment_italic}`,
     * `{comment_box}`), its words, selector (`-guitar`), and indent kept, a short name (`{c}`, `{ci}`, `{cb}`) staying
     * short; a `{highlight}`, which no style names, becomes the long name. Null where its first written line is no
     * comment.
     */
    public fun withCommentStyled(text: String, comment: SongBlockContent.Comment, style: CommentStyle): String? {
        val written = ChordProLines.splitLines(text)
        if (comment.lastLine !in written.indices || comment.line > comment.lastLine) return null
        val line = written[comment.line]
        val name = commentNameOf(line) ?: return null
        val base = name.substringBefore('-')
        val isShort = base.lowercase() in SHORT_NAMES
        val styled = nameOf(style, isShort)
        val at = line.indexOf(name)
        val result = written.toMutableList().apply { this[comment.line] = line.substring(0, at) + styled + line.substring(at + base.length) }
        return ChordProLines.joinLines(result, text)
    }

    /** [text] without the comment [comment], every written line of it. Null where its first written line is no comment. */
    public fun withCommentRemoved(text: String, comment: SongBlockContent.Comment): String? {
        val written = ChordProLines.splitLines(text)
        if (comment.lastLine !in written.indices || comment.line > comment.lastLine) return null
        commentNameOf(written[comment.line]) ?: return null
        return ChordProLines.joinLines(written.subList(0, comment.line) + written.subList(comment.lastLine + 1, written.size), text)
    }

    /**
     * [text] with a comment of [style] (`{comment}` where plain) saying [words] (as [withCommentWritten] writes them) right
     * after the line [after] of the block [block], every written line of it, in a lyric section ([SongBlock.isLyricSection],
     * no recall), or right after its start line where [after] is -1 (a section with no line yet); the comment's written
     * line is in [SongBlockEdit.lines]. Null where there is no such line or [words] say nothing.
     */
    public fun withCommentAdded(text: String, block: Int, after: Int, words: String, style: CommentStyle = CommentStyle.PLAIN): SongBlockEdit? {
        val target = ChordProSongBlocks.blocksOf(text).getOrNull(block)?.takeIf { it.isLyricSection && it.recall == null } ?: return null
        val lastLine = if (after == -1 && target.environment != null) ChordProSongBlocks.openingLineOf(text, target) - 1 else target.lines.getOrNull(after)?.lastLine ?: return null
        val value = valueOf(words) ?: return null
        val written = ChordProLines.splitLines(text)
        val at = lastLine + 1
        val result = ChordProLines.inserted(written, at, listOf("{${nameOf(style, isShort = false)}: $value}"))
        return SongBlockEdit(ChordProLines.joinLines(result, text), lines = listOf(at))
    }

    /**
     * [text] with a comment of [style] saying [words] (as [withCommentWritten] writes them) on a line of its own after the
     * block [block], a blank line either side, where it stands before the next block (its lead) or ends the song (the last
     * block's tail); where [block] is null, before the song's first block, or after the header of a song with none. Its written line is in [SongBlockEdit.lines]. Null where
     * there is no such block or [words] say nothing.
     */
    public fun withCommentAfterBlock(text: String, block: Int?, words: String, style: CommentStyle = CommentStyle.PLAIN): SongBlockEdit? {
        val value = valueOf(words) ?: return null
        val comment = "{${nameOf(style, isShort = false)}: $value}"
        val lines = if (text.isEmpty()) emptyList() else ChordProLines.splitLines(text)
        val blocks = ChordProSongBlocks.blocksOf(text)
        val opening = if (block == null) blocks.firstOrNull() else null
        if (opening != null) {
            val written = ChordProBlockSections.withLinesBefore(lines, opening.leadLine, listOf(comment))
            return SongBlockEdit(ChordProLines.joinLines(written, text), lines = listOf(written.size - (lines.size - opening.leadLine) - 2))
        }
        if (block == null) {
            val header = lines.dropLastWhile { it.isBlank() }
            val written = if (header.isEmpty()) listOf(comment) else header + "" + comment
            return SongBlockEdit(ChordProLines.joinLines(written + lines.drop(header.size), text), lines = listOf(written.lastIndex))
        }
        if (block !in blocks.indices) return null
        val anchor = ChordProSongBlocks.lineEndingBlock(lines, blocks, block)
        return SongBlockEdit(ChordProLines.joinLines(ChordProSongBlocks.withLinesAfter(lines, anchor, listOf(comment)), text), lines = listOf(anchor + 2))
    }

    /**
     * [text] with the comment [comment] (every written line of it) moved past the item beside it, up ([isUp]) or down, as
     * the Visual pane walks a note to its place: a lyric line, a run of anything else ([SongBlock.contents]), or any
     * other line (a section's start or end line, a directive), blank lines staying where they stand. It so walks out of
     * a section into the space between two (the lead of the one after), and into the next. A blank line is kept between
     * it and a section's end line above it or start line below it, and a gap it leaves is not doubled. The moved
     * comment's first written line is named in [SongBlockEdit.lines]. Null where it is no comment or there is nowhere to go.
     */
    public fun withCommentMoved(text: String, comment: SongBlockContent.Comment, isUp: Boolean): SongBlockEdit? {
        val written = ChordProLines.splitLines(text)
        if (comment.lastLine !in written.indices || commentNameOf(written[comment.line]) == null) return null
        return ChordProBlockItems.withItemMoved(text, comment.line..comment.lastLine, isUp)
    }

    private fun nameOf(style: CommentStyle, isShort: Boolean) = when (style) {
        CommentStyle.PLAIN -> if (isShort) "c" else COMMENT
        CommentStyle.ITALIC -> if (isShort) "ci" else "comment_italic"
        CommentStyle.BOX -> if (isShort) "cb" else "comment_box"
    }

    /** The name of the comment directive [line] holds, as written; null where it holds none. */
    private fun commentNameOf(line: String): String? {
        val trimmed = line.trim()
        if (!trimmed.startsWith('{') || !trimmed.endsWith('}')) return null
        val name = trimmed.drop(1).trimStart().takeWhile { it != ':' && it != '}' && !it.isWhitespace() }
        return name.takeIf { it.substringBefore('-').lowercase() in COMMENT_NAMES }
    }

    private fun valueOf(words: String) = words.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ')
        .filterNot { it == '{' || it == '}' }
        .trim()
        .takeIf { it.isNotEmpty() }

    private const val COMMENT = "comment"

    /** The directives a [SongBlockContent.Comment] is read from, a selector (`comment-guitar`) aside. */
    private val COMMENT_NAMES = setOf(COMMENT, "c", "highlight", "comment_italic", "ci", "comment_box", "cb")

    private val SHORT_NAMES = setOf("c", "ci", "cb")
}
