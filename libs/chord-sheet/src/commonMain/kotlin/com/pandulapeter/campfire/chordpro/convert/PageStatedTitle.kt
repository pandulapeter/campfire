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
 * The song a page states for search engines in its own data (schema.org's `MusicRecording`, `MusicComposition`, and
 * `SheetMusic`), which needs no guessing from how the page is set, in any language. A page states the songs it only links
 * to the same way, and some state another song altogether, so one is believed only where the page's own title names it too.
 */
internal object PageStatedTitle {

    /**
     * The one of the [stated] songs that [pageTitle] names, each read as a page's title is, since some state the page's
     * words with the name (`Riverlight chords by Dana Levi`); null where it names none. Of several, as a song the page
     * links to may be named by a word of its title, its artist, or the site, it is one whose artist the title names too, then
     * one named beside the artist and the site rather than in them, then the one naming most of it.
     */
    fun of(stated: List<PageTitle>, pageTitle: String): PageTitle? {
        val whole = pageTitle.words()
        // What is left of the page's title without its kind still holds a title that ends in such a word ("Two Chords").
        val named = PageTitle.of(pageTitle)?.title.orEmpty().words()
        return stated.mapNotNull { song ->
            val read = PageTitle.of(song.title) ?: return@mapNotNull null
            val artist = (song.artist ?: read.artist)?.let(PageHeading::spaced)?.ifEmpty { null }?.let(PageCategory::withoutCategory)
            val bare = if (song.title.words() in named) PageHeading.spaced(song.title) else read.title
            val title = artist?.let { PageHeading.without(bare, it) } ?: bare
            // Two names still joined are as likely the artist and the title as a title of two halves.
            PageTitle(title, artist).takeIf { title.any(Char::isLetterOrDigit) && title.words() in whole && PageHeading.sides(title) == null && !PageHeading.isOnlyKind(title) }
        }.filterNot { it.isItsArtistAlone(whole, named) }
            .maxWithOrNull(compareBy({ it.artist != null && it.artist.words() in whole }, { it.title.words() in named }, { it.title.words().length }))
    }

    /** Whether this song is named after its artist and the page's title, holding that name once beside another song's, means the artist. */
    private fun PageTitle.isItsArtistAlone(whole: String, named: String): Boolean {
        val name = title.words()
        return artist?.words() == name && named != name && whole.indexOf(name) == whole.lastIndexOf(name)
    }

    /** Whether [pageTitle] names [song], and its artist where it has one, word for word. */
    fun isNamed(song: PageTitle, pageTitle: String) = pageTitle.words().let { whole -> song.title.words() in whole && (song.artist == null || song.artist.words() in whole) }

    /** The words of [this] between spaces, so that one text holds another only word for word. */
    private fun String.words() = " ${PageHeading.comparable(this)} "
}
