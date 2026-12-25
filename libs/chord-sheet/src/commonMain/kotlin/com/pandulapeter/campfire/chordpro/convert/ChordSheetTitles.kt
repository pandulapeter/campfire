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
 * The song the first line of a chord sheet names: as [PageHeading] reads it, and two names joined by a dash
 * (`The Invented Band - Riverlight`) as the artist first, although both orders are common, unless one of the two is a
 * [PageCategory]. A parenthesized tail ("Hallelujah (Live)") is part of the title as often as it names someone, so it is
 * kept, and what a colon follows is a label as often as an artist, so only a caller sure of its line splits it there.
 */
internal object ChordSheetTitles {
    /** The title [line] names, and the artist where it names one too. */
    fun split(line: String): Pair<String, String?> {
        val heading = PageHeading.of(line)
        if (heading.artist != null) return heading.title to heading.artist
        val (first, second) = PageHeading.sides(heading.title)?.takeIf { (first, _) -> !heading.title.startsWith("$first:") } ?: return heading.title to null
        return if (PageCategory.isCategory(second) || PageCategory.isServicePart(second)) first to null else second to first.takeUnless(PageCategory::isCategory)
    }

    /**
     * The lines before the song's first chord row, heading, tab, or grid that name nothing but its [title] and [artist], in
     * either order with a dash or a colon between them (`Artist - Title`, `Artist: Title`): a page restating the header it
     * opened with, which would otherwise open the song as its first lyric. With no [artist], a [title] that is itself two
     * names joined so (`Artist: Title`, a header nothing tells the order of) is restated by its two names either way. The
     * title alone once more is one too where a blank line, a metadata line, or the artist follows it, which a song opening
     * with its title sings on after, and no line but the [header]'s and such ones stands before it. There a page also
     * restates them in its own words (`Riverlight Chords`, `Riverlight by Dana Levi`), the artist over the title, or the
     * artist alone, before a blank line or under a line that is left out.
     */
    fun restated(lines: List<Rendered>, kinds: List<LineKind>, title: String, artist: String?, header: Set<Int> = emptySet()): Set<Int> {
        val names = (if (artist != null) listOf(title, artist) else title.trim().split(restatement).takeIf { it.size == 2 }.orEmpty()).map(::comparable).toSet()
        val song = kinds.indexOfFirst { it.isSongStructure }
        if (song < 0) return emptySet()
        var isUnderHeader = true
        // The line before the first is none. A song named as its artist is may sing that name over and over.
        var lastNaming = NONE
        val performer = artist?.takeUnless { PageHeading.isSameName(it, title) }
        fun isTitleAt(index: Int) = comparable(lines[index].text) == comparable(title)
        fun isArtistAt(index: Int) = isArtist(lines[index].text, performer)
        return (0 until song).filter { index ->
            val text = lines[index].text.trim()
            val isRestated = kinds[index] == LineKind.LYRIC && (
                names.size == 2 && text.split(restatement).let { parts -> parts.size == 2 && parts.map(::comparable).toSet() == names } ||
                    isUnderHeader && isTitleAt(index) && (kinds[index + 1].let { it == LineKind.BLANK || it == LineKind.METADATA } || isArtistAt(index + 1) || index > 0 && index - 1 !in header && isArtistAt(index - 1)) ||
                    isUnderHeader && isArtistAt(index) && (kinds[index + 1] == LineKind.BLANK || lastNaming == index - 1 || isTitleAt(index + 1)) ||
                    isUnderHeader && isInPagesWords(text, title, artist)
                )
            if (isRestated || index in header) lastNaming = index
            if (kinds[index] == LineKind.LYRIC && !isRestated && index !in header) isUnderHeader = false
            isRestated
        }.toSet()
    }

    /** Whether [line] names the [artist] of the song and nothing else but what the page holds. Behind a label the name is a credit's, which says more. */
    private fun isArtist(line: String, artist: String?) = artist != null && ':' !in line && listOfNotNull(PageTitle.artistOf(line), PageHeading.behindKind(line.trim())).any { PageHeading.isSameName(it, artist) }

    /** Whether [line] says no more than [title] and [artist] do, with the words for what a page holds or a "by" between the two that no lyric has. */
    private fun isInPagesWords(line: String, title: String, artist: String?): Boolean {
        val heading = PageHeading.of(line)
        if (PageHeading.comparable(heading.title) == PageHeading.comparable(title)) return heading.isOfPage && (heading.artist == null || artist != null && PageHeading.isSameName(heading.artist, artist))
        return artist != null && heading.artist == null && line.contains(artist, ignoreCase = true) && PageHeading.comparable(PageHeading.without(heading.title, artist)) == PageHeading.comparable(title)
    }

    /**
     * Whether [line] is a web page's heading naming the page's kind (`Riverlight Chords`, `אקורדים לשיר …`), which the
     * ChordPro app never prints: the text printed beside it is the page's (an advertisement, a control), not a subtitle.
     */
    fun isPageHeading(line: String) = PageHeading.of(line).isOfPage

    private fun comparable(text: String) = text.trim().lowercase().replace(spaces, " ")

    private const val NONE = -2
    private val restatement = Regex("\\s*:\\s+|\\s+[-\u2013\u2014]\\s+")
    private val spaces = Regex("\\s+")
}
