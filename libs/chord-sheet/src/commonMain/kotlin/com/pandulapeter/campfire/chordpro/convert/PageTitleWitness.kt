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

import com.pandulapeter.campfire.chordpro.convert.PageHeading.Companion.APOSTROPHES
import com.pandulapeter.campfire.chordpro.convert.PageHeading.Companion.comparable

/**
 * What the rest of a page says of the title and artist read from its heading, where the line alone cannot tell: the
 * page's own title ([pageTitle], as the browser shows it) sets the two apart that the heading runs together, and spells
 * what the heading sets in capitals; and a name that ends the title in brackets is the artist where another of the page's
 * lines ([names]) holds nothing else.
 */
internal class PageTitleWitness(pageTitle: String?, names: List<String>) {

    private val whole = PageHeading.spaced(pageTitle.orEmpty()).take(MAX_TITLE)
    private val opening = PageHeading.of(whole)

    /** The names [whole] sets apart, the longest first. */
    private val parts = (listOfNotNull(opening.title, opening.artist) + whole.split(joint).flatMap { part -> PageHeading.of(part).let { listOfNotNull(it.title, it.artist) } })
        .filter { part -> part.any(Char::isLetter) }.distinct().sortedByDescending { it.length }
    private val partNames = parts.map(::comparable).toSet()
    private val lineNames = names.filter { it.length <= MAX_TITLE }.flatMap(::namesOf).map(::comparable).toSet()

    /** What [line] may name: whom it credits, or all of it unless it is a label's line or a numbered part's. */
    private fun namesOf(line: String): List<String> {
        val credited = ChordSheetMetadata.metadata(line)?.takeIf { it.first in creditNames }?.second
        val named = line.trim().replace(by, "")
        return listOfNotNull(credited, named.takeIf { ':' !in it && it.none(Char::isDigit) })
    }

    /** [found] as the page settles it. */
    fun settled(found: PageTitle): PageTitle {
        val title = PageHeading.spaced(found.title)
        if (title.none(Char::isLetter) || title.length > MAX_TITLE) return found
        val bare = found.artist?.let { PageHeading.without(title, it) } ?: title
        val apart = setApart(bare, isArtistKnown = found.artist != null)
        val artist = found.artist ?: apart.second
        return PageTitle(title = spelled(apart.first), artist = artist?.let(::spelled))
    }

    /** [title] cut from the artist it runs into, and that artist where the page tells it. */
    private fun setApart(title: String, isArtistKnown: Boolean): Pair<String, String?> {
        opening.artist?.let { artist -> PageHeading.without(title, artist).takeIf { it != title }?.let { return it to artist } }
        if (!isArtistKnown) bracketed.matchEntire(title)?.destructured?.let { (named, tail) ->
            val name = comparable(tail)
            if (name.length > 1 && (name in partNames || name in lineNames) && name.split(' ').none { it in SongHeader.versionWords } && !PageHeading.isOnlyKind(tail)) return named to PageCategory.withoutCategory(tail)
        }
        title.indices.reversed().filter { title[it] == ' ' }.forEach { cut ->
            val first = title.substring(0, cut)
            val second = title.substring(cut + 1)
            if (!isJoined(first, second) && comparable(first).let { it.length > 1 && it in partNames } && comparable(second).let { it.length > 1 && it in partNames }) {
                return first to PageCategory.withoutCategory(second)
            }
        }
        // A link's text the copy ran onto the title with no space between, which the page's own title goes without.
        if (whole.contains(title, ignoreCase = true)) return title to null
        val clean = parts.firstOrNull { title.length > it.length && title.startsWith(it, ignoreCase = true) && title[it.length].isLetter() && title[it.length - 1].isLetter() }
        return (clean?.let { title.substring(0, it.length) } ?: title) to null
    }

    /** [name] as the page's own title spells it where it is set in capitals here and not there. */
    private fun spelled(name: String): String {
        if (name != name.uppercase() || name == name.lowercase()) return name
        val at = unquoted(whole).indexOf(unquoted(name), ignoreCase = true).takeIf { it >= 0 } ?: return name
        return whole.substring(at, at + name.length).takeIf { it != it.uppercase() && it != it.lowercase() } ?: name
    }

    private fun isJoined(first: String, second: String) = first.last() in JOINTS || second.first() in JOINTS

    /** A page writes an apostrophe straight in one place and curled in another. */
    private fun unquoted(text: String) = text.map { if (it in APOSTROPHES) '\'' else it }.joinToString("")

    private companion object {
        const val MAX_TITLE = 300
        const val JOINTS = "-–—:|,/("
        val joint = Regex(" ?[|•·] ?| [-–—]+ |: |/ | @ ")
        val bracketed = Regex("^(.+?)(?: ?[-–—])? ?\\(([^()]+)\\)$")
        val by = Regex("^by ", RegexOption.IGNORE_CASE)
        val creditNames = setOf("artist", "composer", "lyricist", ChordSheetMetadata.CREDIT, ChordSheetMetadata.WRITERS)
    }
}
