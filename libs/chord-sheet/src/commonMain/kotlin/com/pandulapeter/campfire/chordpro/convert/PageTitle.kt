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

    /** Whether this title and [other] are the same words, however each is written. */
    public fun isSameTitle(other: String): Boolean = PageHeading.comparable(title) == PageHeading.comparable(other)

    /** Whether the page's own title [pageTitle] holds this title, and this artist where there is one, word for word. */
    public fun isNamedBy(pageTitle: String): Boolean = PageStatedTitle.isNamed(this, pageTitle)

    public companion object {

        /**
         * The song a page states in its own data for search engines, of the ones [stated] there: the one that the page's
         * own title [pageTitle] names too ([PageStatedTitle]); null where it names none of them.
         */
        public fun ofStated(stated: List<PageTitle>, pageTitle: String): PageTitle? = PageStatedTitle.of(stated, pageTitle)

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
            return PageTitle(title = PageHeading.withoutAside(heading.title), artist = heading.artist?.takeUnless { isAfterDash(named, it) }?.let(PageCategory::withoutCategory))
        }

        /**
         * What the page's own title [pageTitle] and the lines opening its [text] name together, for a [song] converted from
         * a page no line of which heads it, whose [artist] may be known ([PageTitleParts]). Null where they settle nothing.
         */
        public fun ofParts(pageTitle: String, artist: String?, text: String, song: String): PageTitle? = PageTitleParts.named(pageTitle, artist, text, song)

        /**
         * What [line], the one a page heads its song with, names; the artist first of two names a dash joins, as a chord
         * sheet's title is read ([ChordSheetTitles]), and of two a colon joins where the page's own title [pageTitle] holds
         * both, since what stands before a colon is as often a label. Neither is split where [isArtistKnown], as another
         * line then says which of the two is the artist's ([witnessed]).
         */
        public fun ofHeading(line: String, isArtistKnown: Boolean, pageTitle: String? = null): PageTitle? {
            if (line.isBlank()) return null
            val (title, artist) = if (isArtistKnown) PageHeading.of(line).let { it.title to it.artist } else ChordSheetTitles.split(line).let { named -> colonSides(named.first, pageTitle)?.takeIf { named.second == null } ?: named }
            return PageTitle(title = title, artist = artist?.let(PageCategory::withoutCategory))
        }

        /** The title behind the colon of [heading] and the artist before it, null where that is a label, a series, or a reply's mark, or [pageTitle] does not hold the two. */
        private fun colonSides(heading: String, pageTitle: String?): Pair<String, String?>? {
            val (name, title) = PageHeading.sides(heading)?.takeIf { (first, _) -> heading.startsWith("$first:") } ?: return null
            // A name in brackets behind the title is likelier its performer's, and the one in front its author's.
            val isName = name.none(Char::isDigit) && '(' !in title && !PageHeading.isOnlyKind(name) && PageHeading.withoutKind(name) == name &&
                !PageCategory.isCategory(name) && !ChordSheetMetadata.isLabel(name) && !REPLY.matches(name)
            val words = " ${PageHeading.comparable(pageTitle.orEmpty())} "
            return (title to name).takeIf { isName && listOf(name, title).all { " ${PageHeading.comparable(it)} " in words } }
        }

        /**
         * The artist a line naming only the artist gives ("Oasis", "As recorded by Oasis", "von Oasis", "Artist: Oasis"), without the
         * leading "by" or the label of one or two words before a colon that a page puts there, in whatever language (a name
         * holds no colon that early), and the page kind words where they end it, as in a title. A label the converter
         * knows is read with a semicolon or a tab behind it too. Null for a line with nothing left, or with a
         * [PageCategory] alone.
         */
        public fun artistOf(line: String): String? {
            val labelled = ChordSheetMetadata.metadata(if (':' in line) line else line.trim().replaceFirst("\t", ": "))?.takeIf { it.first == "artist" }?.second
            val spaced = PageHeading.spaced(labelled ?: line)
            val name = BY.matchEntire(spaced)?.groupValues?.drop(1)?.first { it.isNotEmpty() } ?: LABELLED.matchEntire(spaced)?.takeIf { labelled == null }?.groupValues?.get(1) ?: spaced
            val trimmed = name.trim { it.isWhitespace() || it in SEPARATORS }
            return PageHeading.withoutKind(trimmed).ifEmpty { trimmed }.ifEmpty { null }?.let(PageCategory::withoutCategory)
        }

        /** Whether [line] credits who wrote the song's words and music, by a label of its own (`Autor: Dana Levi`). */
        public fun isWritersCredit(line: String): Boolean = ChordSheetMetadata.metadata(line)?.first == ChordSheetMetadata.WRITERS

        private fun isAfterDash(text: String, name: String) = text.substringBeforeLast(name).trimEnd().lastOrNull()?.let { it in SEPARATORS } == true

        /** A trailing " - example.com" naming the site. */
        private val SITE_SUFFIX = Regex("""\s+[-–—]\s+\S+\.[a-z]{2,}\S*$""", RegexOption.IGNORE_CASE)

        /** What a forum or a mailing list sets before the title of a post. */
        private val REPLY = Regex("re|fwd?|req(?:uest)?", RegexOption.IGNORE_CASE)
        private const val SEPARATORS = "-–—:|,"
        private val BY = Regex("""^(?:(?:[Aa]s )?(?:[Rr]ecorded|[Pp]erformed|[Ss]ung) )?[Bb][Yy]\s+(.+)$|^(?:${PageHeading.BY}) (.+)$""")
        private val LABELLED = Regex("""^\p{L}+(?:\s\p{L}+)?\s?:\s*(.+)$""")
    }
}
