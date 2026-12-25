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
 * The song a web page names in its title, or in the line it heads the song with: the song's name wrapped in what the
 * site says about itself, "Wonderwall Chords (ver 2) by Oasis @ Ultimate-Guitar.Com". Only ever a suggestion for a song
 * whose text declares no title or artist of its own.
 */
public data class PageTitle(
    val title: String,
    val artist: String?,
) {

    /**
     * This title and artist checked against the rest of their page: its own title [pageTitle], as the browser shows it, and
     * the [names] its other lines hold. See [PageTitleWitness] for what the page settles.
     */
    public fun witnessed(pageTitle: String?, names: List<String>): PageTitle = PageTitleWitness(pageTitle, names).settled(this)

    /**
     * This title and artist, read artist first from a heading of two names, the other way round where the page's own title
     * [pageTitle] or the converted [song] shows which of them is sung ([PageTitleOrder]). [text] is the page's kept text.
     */
    public fun ordered(text: String, pageTitle: String?, song: String): PageTitle = PageTitleOrder.settled(this, text, pageTitle, song)

    public companion object {

        /**
         * What [text], a page's own title, names, as [PageHeading] reads it once the site's name is left off its end: the
         * title, and the artist where it reads "<title> <page kind> by <artist>". Unlike in the line heading the song
         * ([ofHeading]) a dash is never split, and what stands behind a dash after the page's kind is no artist: a page's
         * title puts its two names in either order, and its site's name there as often as either. Null for no text.
         */
        public fun of(text: String?): PageTitle? {
            val spaced = PageHeading.spaced(text.orEmpty()).ifEmpty { return null }
            val named = spaced.substringBefore(" @ ").substringBeforeLast(" | ").replace(SITE_SUFFIX, "")
            val heading = PageHeading.of(named)
            // A title that was nothing but the words for the page's kind ("Chords") is still what the page called it.
            if (heading.title.isEmpty()) return PageTitle(title = spaced, artist = null)
            return PageTitle(title = heading.title, artist = heading.artist?.takeUnless { isAfterDash(named, it) }?.let(PageCategory::withoutCategory))
        }

        /**
         * What [line], the one a page heads its song with, names; the artist first of two names a dash or a colon joins,
         * as a chord sheet's title is read ([ChordSheetTitles]), unless [isArtistKnown], as another line then says which of
         * the two is the artist's ([witnessed]).
         */
        public fun ofHeading(line: String, isArtistKnown: Boolean): PageTitle? {
            if (line.isBlank()) return null
            val (title, artist) = if (isArtistKnown) PageHeading.of(line).let { it.title to it.artist } else ChordSheetTitles.split(line)
            return PageTitle(title = title, artist = artist?.let(PageCategory::withoutCategory))
        }

        /**
         * The artist a line naming only the artist gives ("Oasis", "As recorded by Oasis", "von Oasis", "Artist: Oasis"), without the leading
         * "by" or the label of one or two words before a colon that a page puts there, in whatever language (a name
         * holds no colon that early), and the page kind words where they end it, as in a title. Null for a line with
         * nothing left, or with a [PageCategory] alone.
         */
        public fun artistOf(line: String): String? {
            val spaced = PageHeading.spaced(line)
            val name = BY.matchEntire(spaced)?.groupValues?.drop(1)?.first { it.isNotEmpty() } ?: LABELLED.matchEntire(spaced)?.groupValues?.get(1) ?: spaced
            val trimmed = name.trim { it.isWhitespace() || it in SEPARATORS }
            return PageHeading.withoutKind(trimmed).ifEmpty { trimmed }.ifEmpty { null }?.let(PageCategory::withoutCategory)
        }

        /** Whether [line] credits who wrote the song's words and music, by a label of its own (`Autor: Dana Levi`). */
        public fun isWritersCredit(line: String): Boolean = ChordSheetMetadata.metadata(line)?.first == ChordSheetMetadata.WRITERS

        private fun isAfterDash(text: String, name: String) = text.substringBeforeLast(name).trimEnd().lastOrNull()?.let { it in SEPARATORS } == true

        /** A trailing " - example.com" naming the site. */
        private val SITE_SUFFIX = Regex("""\s+[-–—]\s+\S+\.[a-z]{2,}\S*$""", RegexOption.IGNORE_CASE)
        private const val SEPARATORS = "-–—:|,"
        private val BY = Regex("""^(?:(?:[Aa]s )?(?:[Rr]ecorded|[Pp]erformed|[Ss]ung) )?[Bb][Yy]\s+(.+)$|^(?:von|par|por) (.+)$""")
        private val LABELLED = Regex("""^\p{L}+(?:\s\p{L}+)?\s?:\s*(.+)$""")
    }
}
