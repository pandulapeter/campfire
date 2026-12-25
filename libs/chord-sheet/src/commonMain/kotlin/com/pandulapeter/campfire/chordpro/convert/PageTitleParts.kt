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
 * The song a page names in its own title alone, for a page with no line that heads the song: of the names that title sets
 * apart (`Songbook - Riverlight - Dana Levi`), those standing alone on a line over the song too, which a site's name does
 * not.
 */
internal object PageTitleParts {

    /**
     * The title, and the artist unless [artist] is known, that [pageTitle] and the lines opening the page's [text] both
     * hold: one name beside a known artist's, or two of them, title first unless the converted [song] sings the second
     * alone. Null for any other count, as nothing then tells which is which.
     */
    fun named(pageTitle: String, artist: String?, text: String, song: String): PageTitle? {
        val openings = text.lineSequence().filter(String::isNotBlank).take(MAX_LINES).takeWhile { !ChordSheetConverter.isSongPart(it) }.flatMap(::namesOf).map(::comparable).toSet()
        val parts = pageTitle.take(MAX_TITLE).split(joint).map { part -> PageHeading.spaced(part) }
        val names = parts.mapNotNull { part ->
            PageHeading.of(part).title.let { title -> listOfNotNull(title, PageHeading.withoutAside(title), PageHeading.beforeKind(part)) }.firstOrNull { name -> name.any(Char::isLetter) && !PageHeading.isOnlyKind(name) && comparable(name) in openings }
        }.distinctBy(::comparable)
        if (artist != null) {
            val others = names.filterNot { PageHeading.isSameName(it, artist) }
            return others.singleOrNull()?.takeIf { parts.any { part -> PageHeading.isSameName(part, artist) } }?.let { PageTitle(title = it, artist = artist) }
        }
        val (first, second) = names.takeIf { it.size == 2 } ?: return null
        val lyrics = song.lines().filterNot { it.startsWith('{') }.map { comparable(it.replace(chord, "")) }.filter { it !in openings }.joinToString(" ", " ", " ")
        val isSecondSung = " ${comparable(second)} " in lyrics && " ${comparable(first)} " !in lyrics
        val (title, performer) = if (isSecondSung) second to first else first to second
        return PageTitle(title = title, artist = PageCategory.withoutCategory(performer))
    }

    /** What a [line] over a song may name: all of it, or what it says besides the page's kind on either side. */
    private fun namesOf(line: String): List<String> = PageHeading.spaced(line).let { spaced -> listOfNotNull(spaced, PageHeading.of(spaced).title, PageHeading.behindKind(spaced)) }

    private const val MAX_TITLE = 300

    /** How many lines over a song may name it; more are a page's prose. */
    private const val MAX_LINES = 5
    private val joint = Regex(" [-–—|•] ")
    private val chord = Regex("\\[[^\\[\\]]*\\]")
}
