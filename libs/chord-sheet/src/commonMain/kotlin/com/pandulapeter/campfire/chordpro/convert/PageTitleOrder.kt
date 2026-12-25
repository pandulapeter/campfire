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

import com.pandulapeter.campfire.chordpro.convert.PageHeading.Companion.comparable

/**
 * Which of the two names in a page's heading is the title. [ChordSheetTitles] reads `A - B` artist first, since nothing on
 * the line tells, but the rest of the page may: the words of a title are sung in the song and those of its artist are
 * not, and a page's own title is the song where it names one of the two alone.
 */
internal object PageTitleOrder {

    /** [found] the other way round where the page's [text] heads the song with its two names and [pageTitle] or the [song] says so. */
    fun settled(found: PageTitle, text: String, pageTitle: String?, song: String): PageTitle {
        val artist = comparable(found.artist.orEmpty())
        val title = comparable(found.title)
        if (artist.isEmpty() || title.isEmpty() || !isGuessed(text, artist, title)) return found
        val isPageTitle = comparable(PageTitle.of(pageTitle)?.title.orEmpty()) == artist
        val lyrics = lyricsOf(song, setOf(artist, title))
        val isSung = " $artist " in lyrics && " $title " !in lyrics
        // One word is as easily a band's that is sung or that the page is titled by.
        return if (isPageTitle && isSung || (isPageTitle || isSung) && ' ' in artist) PageTitle(title = found.artist!!, artist = PageCategory.withoutCategory(found.title)) else found
    }

    /**
     * The words of the [song]'s lines, each between spaces. A line holding only a name of the heading ([names]) is as likely
     * a link the song kept, so it counts only in a paragraph with other words, and there with chords on it, a row of them
     * right over it, or where it comes back in one.
     */
    private fun lyricsOf(song: String, names: Set<String>): String {
        val lines = song.lines().filterNot { it.startsWith('{') }
        val words = lines.map { comparable(it.replace(chord, "")) }
        val isSung = BooleanArray(lines.size)
        var start = 0
        while (start < lines.size) {
            var end = start
            while (end < lines.size && lines[end].isNotBlank()) end++
            if ((start until end).any { words[it].isNotEmpty() && words[it] !in names }) isSung.fill(true, start, end)
            start = end + 1
        }
        val counts = words.filterIndexed { index, line -> isSung[index] && line in names }.groupingBy { it }.eachCount()
        return words.filterIndexed { index, line ->
            line !in names || isSung[index] && ('[' in lines[index] || index > 0 && words[index - 1].isEmpty() && '[' in lines[index - 1] || counts.getValue(line) > 1)
        }.joinToString(" ", " ", " ")
    }

    /** Whether the order is the one a line joining the two was read in, and no label names the artist. */
    private fun isGuessed(text: String, artist: String, title: String): Boolean {
        val lines = text.lines()
        return lines.any { line -> comparable(line).let { artist in it && title in it } && PageHeading.sides(PageHeading.of(line).title)?.let { (first, second) -> comparable(first) == artist && comparable(second) == title } == true } &&
            lines.none { line -> ChordSheetMetadata.metadata(line)?.let { (name, value) -> name == "artist" && comparable(value) == artist } == true }
    }

    private val chord = Regex("\\[[^\\[\\]]*\\]")
}
