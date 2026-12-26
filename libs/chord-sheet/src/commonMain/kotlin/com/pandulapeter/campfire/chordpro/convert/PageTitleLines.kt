/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

/**
 * The lines opening a page that its own title names too: [title], the song's, and [artist], its artist's, both positions
 * in the page's lines. A page sets the song's name apart twice, large over the song and between the marks of its title
 * (`Riverlight - Dana Levi | Songbook`), so the two together tell it from the site's words in any language.
 */
public class PageTitleLines private constructor(
    public val title: Int,
    public val artist: Int?,
    private val opening: List<Line>,
    private val titleLine: Line,
    private val artistLine: Line?,
    private val pageTitle: String,
) {

    /** A page's line as it prints it: its [size] beside the page's own text, null where the page told none, and whether it [isKept] as one of the song's. */
    public data class Line(val text: String, val size: Float?, val isHeading: Boolean, val isKept: Boolean) {

        internal val isPrinted get() = text.isNotBlank()
        internal val isProminent get() = isHeading || size != null && size >= PROMINENT
        internal val words = PageHeading.comparable(text)
    }

    /**
     * Whether these lines name the song better than the [title] and [artist] read from its page: where no title was read,
     * where only the artist is missing, or where that title stands on smaller lines alone and is either no part of the
     * page's own title or the artist here. Never where the two titles share a word, which name one song then, the one read
     * as it is printed over it.
     */
    public fun isBetterThan(title: String?, artist: String?): Boolean {
        val read = PageHeading.comparable(title.orEmpty()).ifEmpty { return true }
        if (read == titleLine.words) return artist == null && artistLine != null
        // A heading that is the artist's name, or a part of it, heads the artist's page.
        if (artist != null && PageHeading.comparable(artist).let { it.isNotEmpty() && (it isIn titleLine.words || titleLine.words isIn it) }) return false
        if (read.split(' ').any { it isIn titleLine.words }) return false
        val lines = opening.filter { read isIn it.words && it.words.length <= read.length + MAX_BESIDE }
        val isOnSmallerLines = lines.isNotEmpty() && lines.none { it.isHeading || (it.size ?: 1f) * PROMINENT > (titleLine.size ?: 1f) }
        return isOnSmallerLines && (!(read isIn pageTitle) || artist == null && read == artistLine?.words)
    }

    public companion object {

        /**
         * The lines of a page's [lines] that its own [pageTitle] names, null where it names none set apart from the text.
         * The title is the largest of the nearest such line to the song and the few over it, where a page sets its title
         * over a part's or a version's; the artist is right under it, or a heading right over it.
         */
        public fun of(pageTitle: String, lines: List<Line>): PageTitleLines? {
            val names = partsOf(pageTitle)
            val kept = lines.indices.filter { lines[it].isKept && lines[it].isPrinted }
            val opening = lines.indices.filter { lines[it].isPrinted && it <= (kept.getOrNull(MAX_SUNG - 1) ?: kept.lastOrNull() ?: return null) }
            val whole = PageHeading.comparable(pageTitle)

            fun isName(line: Line) = line.text.length <= MAX_NAME && line.text.any(Char::isLetter) && !PageHeading.isOnlyKind(line.text) && !PageCategory.isCategory(line.text) &&
                partsOf(line.text).let { parts -> parts.isNotEmpty() && parts.all { part -> names.any { it.isNamedBy(part) } } } &&
                // The whole of a title that runs the song's name into the site's says no more than that title does.
                (line.words != whole || names.size == 1)

            fun partOf(line: Line) = partsOf(line.text).minOf { part -> names.indexOfFirst { it.isNamedBy(part) } }

            // Whom the page's title credits the song to is its artist.
            fun isCredited(line: Line) = PageHeading.BY.split('|').any { "$it ${line.words}" isIn whole }

            val named = opening.indices.filter { at -> lines[opening[at]].let { it.isProminent && isName(it) && !isCredited(it) } }
            val nearest = named.lastOrNull() ?: return null
            // Of two as large the page's own title settles which is the song, naming it in an earlier part.
            val at = named.filter { nearest - it <= MAX_OVER }.maxWith(compareBy({ lines[opening[it]].size ?: 1f }, { -partOf(lines[opening[it]]) }, { it }))
            val title = lines[opening[at]]

            fun isArtist(line: Line) = isName(line) && line.text.none(Char::isDigit) && !(line.words isIn title.words) && !(title.words isIn line.words) &&
                // What a colon sets off behind the title says what the page is.
                !pageTitle.contains(": ${line.text.trim()}", ignoreCase = true)

            val under = opening.getOrNull(at + 1)?.takeIf { lines[it].let { line -> (line.isProminent || !line.isKept) && isArtist(line) } }
            val artist = under ?: opening.getOrNull(at - 1)?.takeIf { lines[it].isHeading && isArtist(lines[it]) }
            return PageTitleLines(opening[at], artist, opening.map(lines::get), title, artist?.let(lines::get), whole)
        }

        /** What [text] sets apart between its marks, without what it adds in brackets. */
        private fun partsOf(text: String) = text.replace(bracketed, " ").split(joint).map(PageHeading::comparable).filter(String::isNotEmpty)

        private fun String.isNamedBy(part: String) = this == part || startsWith("$part ") || endsWith(" $part")

        private infix fun String.isIn(words: String) = " $this " in " $words "

        /** How much larger than the page's text a line is that is set apart from it. */
        private const val PROMINENT = 1.15f

        /** How many printed lines over the nearest one naming the song a larger one may stand. */
        private const val MAX_OVER = 3

        /** How many of the song's own first lines may still name it: a title is often read as one of them. */
        private const val MAX_SUNG = 4

        /** Longer lines are a page's prose. */
        private const val MAX_NAME = 120

        /** What a line may say beside a title read from it (a year, a label), and still be the title's line. */
        private const val MAX_BESIDE = 20
        private val joint = Regex(" ?[|•·→@] ?| [-–—]+ |: |/ | / ")
        private val bracketed = Regex("[（(\\[][^()（）\\[\\]]*[）)\\]]")
    }
}
