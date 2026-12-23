/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.model

import com.pandulapeter.campfire.chordpro.svg.SvgSource

/**
 * One top-level element of a song body.
 */
public sealed interface ChordProBlock {

    /**
     * An environment or an implicit paragraph. Its [lines] may switch between lyrics, tablature and grids as the
     * song does, since those are ways of writing a line down rather than sections of their own.
     */
    public data class Section(
        val type: SectionType,
        val label: String?, // "Verse 1" from {start_of_verse: Verse 1} or {sov: label="Verse 1"}
        val lines: List<ChordProLine>,
        /**
         * Whether this is the rest of the section before it, which a comment, a break or a chorus recall standing
         * inside that section cut in two. It is still the section the file wrote once, so it has no heading of its own
         * to show, and a recall of a chorus repeats it together with the part before it.
         */
        val isContinuation: Boolean = false,
        /**
         * Which of the unlabeled sections of its kind this is, for a viewer that heads those with their kind and a
         * number. The parser never sets it, since the file does not say it: it is a way of showing the section, and the
         * label stays what the file wrote.
         */
        val number: Int? = null,
        /** The grid its `{x_campfire_over}` says it is sung over, on every piece of it, or null where it names none. */
        val sungOver: SungOver? = null,
    ) : ChordProBlock

    /**
     * {chorus} / {chorus: label}: repeat the most recent chorus. [blocks] is that chorus as the parser found it — its
     * first section, and where something cut it, whatever stood inside it and the continuations after — or empty where
     * no chorus came before. The renderer decides how to show it.
     */
    public data class ChorusRecall(
        val label: String?,
        val blocks: List<ChordProBlock> = emptyList(),
    ) : ChordProBlock

    /**
     * `{comment}` and its styled forms. A comment written inside a section is a block of its own like any other, since
     * the section's lines are cut around it, so where it stood is recorded with it: a viewer folds it away with its
     * section and leaves the ones between sections alone.
     */
    public data class Comment(
        val text: String,
        val style: CommentStyle,
        val placement: CommentPlacement = CommentPlacement.BETWEEN_SECTIONS,
        /**
         * Whether it was written inside a `{start_of_tab}` or a `{start_of_grid}` that has a line of its own, which
         * makes it a note about the tablature or the grid: it says nothing where they are not shown.
         */
        val isInTabOrGrid: Boolean = false,
        /** Whether that environment is a `{start_of_tab}`, whose comments go with it wherever the tab is not shown. */
        val isInTab: Boolean = false,
        /**
         * The selector of the `{start_of_tab}` or the delegated environment (`{start_of_abc-piano}`) it was written in
         * (see [ChordProLine.Tab.selector]), which shows the comment with it.
         */
        val selector: String? = null,
    ) : ChordProBlock

    /**
     * `{transpose: N}` somewhere after the song has begun: from here on the chords are read [semitones] away from
     * where the song's own transposition ([ChordProMetadata.transpose], the `{transpose}` it opens with) puts them —
     * a key change written as a directive. 0 is back to that. The transposition applies it.
     *
     * [key] is the song's `{key}` for a viewer to name the change by, null where the song declares none: as the file
     * writes it in a parsed song, like the chords after it, and moved with them by the transposition, which makes it the
     * key the song is in from here on.
     */
    public data class Transpose(val semitones: Int, val key: String? = null) : ChordProBlock

    /**
     * `{tempo}` or `{time}` after the song has begun: from here on it is played at [tempo] in [time], both as the file
     * writes them and both complete, the one that did not change carried over, null where the song names none, even
     * further down. Complete rather than a change of one value, so that a reader of any one stretch needs no walk back
     * to the start. Like [Transpose] it cuts the section it stands in.
     */
    public data class Timing(val tempo: String?, val time: String?) : ChordProBlock

    /** {column_break} / {new_page} and friends: a hint that the layout may break here. */
    public data object Break : ChordProBlock

    /**
     * `{chord}`: the diagram of the chord [name], drawn where the directive stands. Like an [Image] it cuts the section it
     * is written in. A shape it gives the chord as well is one of [ChordProMetadata.definitions].
     */
    public data class ChordDiagram(val name: String) : ChordProBlock

    /**
     * `{image}`: a picture drawn where the directive stands, between lines like a [Break] (it cuts the section it is
     * written in, and outside one it is a block of its own, so a song can be a header and a picture alone).
     *
     * [src] is the file the picture is read from, as the song names it (a bare name is looked up beside the song): the
     * `src=` attribute, the first word of the short form `{image: x.png}`, or for `{image: id=a}` the `src` of the last
     * `{image: id=a src=…}` before it, else of any in the song. A directive that names no file, or an `id` nothing
     * defined, is no block at all.
     *
     * Drawn: [width] and [height] (points, or a percentage of the width the image may take), [scale] (a factor,
     * `50%` already read as 0.5), [alignment], and [title]; each is null where the file leaves it out or writes
     * something unreadable. Kept but not drawn, in [attributes] only: `x`, `y`, `spread`, `border`, `trbl`, `href`,
     * and `anchor`. A non-`float` anchor puts the picture on the page background in ChordPro, behind the text, which a
     * reader of a song cannot follow, so the picture is read where it stands like any other.
     *
     * [attributes] is every attribute the directive writes, keys lowercased, values unquoted, the first of a repeated
     * key winning. A bare word that is a flag (`center`, `border`) has an empty value, and the short form's file is
     * there as `src`.
     */
    public data class Image(
        val src: String,
        val width: ImageLength? = null,
        val height: ImageLength? = null,
        val scale: Double? = null,
        val alignment: ImageAlignment? = null,
        val title: String? = null,
        val attributes: Map<String, String> = emptyMap(),
        /**
         * The drawing the song writes out itself (`{start_of_svg}`) that stands here, named by its `id` or in the place its
         * block is written, or null for a file: a picture that has one has an empty [src].
         */
        val svg: SvgSource? = null,
    ) : ChordProBlock
}

/** A width or a height an `{image}` asks for. */
public sealed interface ImageLength {

    /** In typographic points, as ChordPro measures a page. */
    public data class Points(val points: Double) : ImageLength

    /** A percentage of the width available to the image, 100 being all of it. */
    public data class Percent(val percent: Double) : ImageLength
}

/** Where an `{image}` narrower than its column stands in it; ChordPro's own default is [CENTER]. */
public enum class ImageAlignment { LEFT, CENTER, RIGHT }

/**
 * What a section of a song *is*. Deliberately not how its lines are written down: `{start_of_tab}` and
 * `{start_of_grid}` say that the lines inside them are tablature or a chord grid, which is a display mode rather
 * than a part of the song, and they are carried by [ChordProLine.Tab] and [ChordProLine.Grid] instead. A solo can
 * then be one section holding a line of chords and the tablature under it, rather than three sections in a row.
 */
public sealed interface SectionType {

    public data object Verse : SectionType

    public data object Chorus : SectionType

    public data object Bridge : SectionType

    /** {start_of_<name>} for any other name, e.g. "intro", "solo", "outro", "pre-chorus". */
    public data class Custom(val name: String) : SectionType

    /** Lines outside any environment, grouped by blank lines. Rendered like a verse without a label. */
    public data object Paragraph : SectionType
}

public enum class CommentStyle { PLAIN, ITALIC, BOX }

/** Which section a [ChordProBlock.Comment] was written in. */
public enum class CommentPlacement {

    /**
     * Outside every environment, or among lines that are in none, where it belongs to no section; also inside a
     * section that ended up with no line, since there is nothing for it to belong to.
     */
    BETWEEN_SECTIONS,

    /** Inside a section before its first line, so it belongs to the [ChordProBlock.Section] that follows it. */
    START_OF_SECTION,

    /**
     * Inside a section after a line of it, so it belongs to the [ChordProBlock.Section] before it — and to the
     * continuation after it, where one follows.
     */
    IN_SECTION,
}
