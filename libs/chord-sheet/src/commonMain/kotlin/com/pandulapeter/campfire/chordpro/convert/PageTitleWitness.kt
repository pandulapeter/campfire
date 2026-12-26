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
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass

/**
 * What the rest of a page says of the title and artist read from its heading, where the line alone cannot tell. A heading
 * is cut only where the page shows its pieces apart: a name standing alone, on another of the page's lines ([names]) or
 * between the joints of the page's own title ([pageTitle], as the browser shows it), or two names credited there
 * (`Riverlight by Dana Levi`). It is split where the page's own title sets both halves apart, where the page credits one
 * side of a comma to the other, and before its known artist; and trimmed to the half that stands so where the other holds
 * nothing but the page's words. The page's own title also spells what the heading sets in capitals.
 */
internal class PageTitleWitness(pageTitle: String?, names: List<String>) {

    private val whole = PageHeading.spaced(pageTitle.orEmpty()).take(MAX_TITLE)
    private val opening = PageHeading.of(whole)
    private val lines = names.filter { it.length <= MAX_TITLE }

    /** The names [whole] sets apart, the longest first, a title among them without the brackets about its record ([PageHeading.withoutAside]). */
    private val parts = (listOfNotNull(opening.title, opening.artist) + whole.split(joint).flatMap { part -> PageHeading.of(part).let { listOfNotNull(PageHeading.withoutAside(it.title), it.artist) } })
        .filter { part -> part.any(Char::isLetter) }.distinct().sortedByDescending { it.length }
    private val partNames = parts.map(::comparable).toSet()
    private val lineNames = lines.flatMap(::namesOf).map(::comparable).toSet()

    /** What the page says between two stops, where a credit of two names may end. */
    private val clauses by lazy { (lines + whole).flatMap { it.split(stop) }.map { comparable(PageHeading.withoutKind(it)) }.filter { ' ' in it }.distinct() }

    /** What [line] may name: whom it credits, or all of it unless it is a label's line or a numbered part's. */
    private fun namesOf(line: String): List<String> {
        val credited = ChordSheetMetadata.metadata(line)?.takeIf { it.first in creditNames }?.second
        val named = line.trim().replace(by, "")
        return listOfNotNull(credited, named.takeIf { ':' !in it && it.none(Char::isDigit) })
    }

    private fun isAlone(name: String) = comparable(name).let { it.length > 1 && it.any(Char::isLetter) && (it in partNames || it in lineNames) } && !PageHeading.isOnlyKind(name)

    /** Whether the page credits [title] to [artist] by one of the [credits]. */
    private fun isCredited(title: String, artist: String, credits: List<String> = byWords): Boolean {
        val (song, name) = comparable(title) to comparable(artist)
        if (song.isEmpty() || name.isEmpty()) return false
        val pairs = credits.map { "$song $it $name" }
        return clauses.any { clause -> pairs.any { clause.endsWith(it) && (clause.length == it.length || clause[clause.length - it.length - 1] == ' ') } }
    }

    /** [found] as the page settles it. */
    fun settled(found: PageTitle): PageTitle {
        val title = PageHeading.spaced(found.title).let { if (whole.isEmpty()) it else PageHeading.withoutAside(it) }
        if (title.none(Char::isLetter) || title.length > MAX_TITLE) return found
        val known = found.artist?.let(::trimmedArtist)
        // Of `Akkorde Riverlight - Dana Levi`, read artist first, the side the page's kind stands before is the title.
        known?.let { PageHeading.behindKind(it) }?.takeIf(::isAlone)?.let { return PageTitle(title = spelled(it), artist = PageCategory.withoutCategory(spelled(title))) }
        val bare = known?.let { PageHeading.without(title, it) } ?: title
        val (named, second) = setApart(PageHeading.behindKind(bare)?.takeIf(::isAlone) ?: bare, known)
        val artist = known ?: second
        return PageTitle(title = spelled(trimmedTitle(named, artist)), artist = artist?.let(::spelled))
    }

    /** [title] cut from the artist it runs into, and that artist where the page tells it and it is not [known]. */
    private fun setApart(title: String, known: String?): Pair<String, String?> {
        opening.artist?.let { artist -> PageHeading.without(title, artist).takeIf { it != title }?.let { return it to artist } }
        if (known == null) bracketed.matchEntire(title)?.destructured?.let { (named, tail) ->
            if (isAlone(tail) && comparable(tail).split(' ').none { it in SongHeader.versionWords }) return named to PageCategory.withoutCategory(tail)
        }
        title.indices.reversed().filter { title[it] == ' ' }.forEach { cut ->
            val first = title.substring(0, cut)
            val second = title.substring(cut + 1)
            if (!isJoined(first, second)) {
                if (listOf(first, second).all { half -> comparable(half).let { it.length > 1 && it in partNames } }) return first to PageCategory.withoutCategory(second)
                if (known != null && PageHeading.isSameName(second, known) && isAlone(first)) return first to null
            } else if (known == null && first.endsWith(',')) {
                val named = first.dropLast(1)
                if (isCredited(named, second, byWords + ofWords)) return named to PageCategory.withoutCategory(second)
                if (isCredited(second, named, byWords + ofWords)) return second to PageCategory.withoutCategory(named)
            }
        }
        // A link's text the copy ran onto the title with no space between, which the page's own title goes without.
        if (whole.contains(title, ignoreCase = true)) return title to null
        val clean = parts.firstOrNull { title.length > it.length && title.startsWith(it, ignoreCase = true) && title[it.length].isLetter() && title[it.length - 1].isLetter() }
        return (clean?.let { title.substring(0, it.length) } ?: title) to null
    }

    /** [title] without the film, the page's words, or the version that the page also shows it without, beside its [artist] where one is known. */
    private fun trimmedTitle(title: String, artist: String?): String {
        val sides = title.split(joint)
        if (artist != null && sides.size > 1) lines.firstNotNullOfOrNull { line -> PageHeading.labelledTitle(line)?.let(::comparable)?.let { labelled -> sides.firstOrNull { comparable(it) == labelled } } }?.let { return it }
        val words = title.split(' ')
        val end = words.indexOfLast { word -> '(' in word || '[' in word || comparable(word) !in versionWords && !PageHeading.isOnlyKind(word) } + 1
        return (maxOf(end, 1) until words.size).map { words.take(it).joinToString(" ") }
            .firstOrNull { it.last() !in JOINTS && (comparable(it) in partNames || artist != null && isCredited(it, artist)) } ?: title
    }

    /** [artist] without the words crediting the name, and without what the page runs on behind it (an album, a link, a remark), where the page shows the name without it too and nowhere the two as one. */
    private fun trimmedArtist(artist: String): String {
        if (artist.length > MAX_TITLE) return artist
        // A credit's word before the name (`de Dana Levi`) in whatever language: small, where the page's own title sets the name apart without it.
        val words = PageHeading.spaced(artist).split(' ')
        words.indices.drop(1).firstOrNull { at -> words[at - 1].first().isLowerCase() && !words[at].first().isLowerCase() && comparable(words.drop(at).joinToString(" ")) in partNames }
            ?.let { return words.drop(it).joinToString(" ") }
        if (isAlone(artist)) return artist
        return artistTail.findAllInOnePass(artist).map { artist.substring(0, it.range.first).trim() }.firstOrNull { front -> front.any(Char::isLetter) && (isAlone(front) || isPerformer(front)) } ?: artist
    }

    private fun isPerformer(name: String) = comparable(name).let { performer -> clauses.any { clause -> byWords.any { clause.endsWith(" $it $performer") } } }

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
        val stop = Regex("[.!?] |[.!?]$|[;|()]| [-–—] |: ")
        val bracketed = Regex("^(.+?)(?: ?[-–—])? ?\\(([^()]+)\\)$")
        val by = Regex("^by ", RegexOption.IGNORE_CASE)
        val byWords = PageHeading.BY.split('|')

        /** The words that credit an artist too, but only where a comma shows two names, since titles are full of them. */
        val ofWords = listOf("di", "de", "van", "od")

        /** What sets a page's own words off behind an artist: a mark, a bracket about a record, or a link run on without a space. */
        val artistTail = Regex(
            " ?[+·•♬♫♪★]| [-–—] | ?[(\\[](?=(?:[Aa]lbum|[Oo]fficial|[Ll]ive|[Аа]льбом|אלבום))| (?=[^ ]*\\p{Ll}\\p{Lu})",
        )

        /** The words a page sets behind a title for the version of the song it holds. */
        val versionWords = SongHeader.versionWords + setOf("solo", "intro", "song", "free", "beginner", "intermediate", "advanced")
        val creditNames = setOf("artist", "composer", "lyricist", ChordSheetMetadata.CREDIT, ChordSheetMetadata.WRITERS)
    }
}
