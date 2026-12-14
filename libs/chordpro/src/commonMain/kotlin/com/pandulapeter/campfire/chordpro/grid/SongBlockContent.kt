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

/**
 * One thing a [SongBlock] holds, in the order the text writes them ([SongBlock.contents]), so that what the Visual pane
 * cannot edit is drawn where it stands instead of being moved, copied, and removed unseen. Each spans the written lines
 * [line] to [lastLine]. A block's own start, end, and heading lines are none of them.
 */
public sealed interface SongBlockContent {
    public val line: Int
    public val lastLine: Int

    /** The block's line [index] of [SongBlock.lines]: a line of lyrics, or a blank line between two. */
    public data class Line(val index: Int, override val line: Int, override val lastLine: Int) : SongBlockContent

    /**
     * A `{comment}`, `{c}`, `{ci}`, `{cb}`, or `{highlight}` among its lines: its [text] and [style] as the parser reads
     * them, and the [selector] written on it as written (`guitar` for `{comment-guitar: …}`, `guitar!`), null for none:
     * a comment for some players is read as theirs, though read as written only a negated one holds.
     */
    public data class Comment(
        val text: String,
        val style: CommentStyle,
        override val line: Int,
        override val lastLine: Int,
        val selector: String? = null,
    ) : SongBlockContent

    /**
     * A directive changing how the song goes on from where it stands ([setting]), on a line of its own: its [value] as
     * written, trimmed, read by the app (a tempo, a time signature, a count of semitones, a key, a colour), empty only for
     * a colour's end (`{textcolour}`, the reader's colour again). One whose value the app cannot read is an [Other].
     * [selector] as a [Comment]'s. A `{tempo}` or `{time}` before a block is its timing ([ChordProBlockTimings]), never one.
     */
    public data class Change(
        val setting: Setting,
        val value: String,
        override val line: Int,
        override val lastLine: Int,
        val selector: String? = null,
    ) : SongBlockContent {

        /** What a [Change] sets: `{tempo}`, `{time}`, `{transpose}` (a key change), `{key}`, `{textcolour}`, `{chordcolour}`. */
        public enum class Setting { TEMPO, TIME, KEY_CHANGE, KEY, TEXT_COLOR, CHORD_COLOR }
    }

    /**
     * A run of lines of one [kind] the pane draws as a whole: a tab, notation, a picture, a `{define}`, a `#` line.
     *
     * @param selector The instrument selector of a tab or delegated environment's start line, as written (`guitar`,
     *   `piano`, `guitar!`), null where it has none.
     */
    public data class Other(val kind: Kind, val selector: String?, override val line: Int, override val lastLine: Int) : SongBlockContent

    /** What an [Other] is, as a player would name it. */
    public enum class Kind { TAB, SHEET_MUSIC, PICTURE, GRID, OTHER }
}
