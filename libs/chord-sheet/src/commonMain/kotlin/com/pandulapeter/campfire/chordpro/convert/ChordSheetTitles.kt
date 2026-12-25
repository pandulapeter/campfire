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
     * title alone once more is one too where a blank line or a metadata line follows it, which a song opening with its
     * title sings on after, and no line but the [header]'s stands before it.
     */
    fun restated(lines: List<Rendered>, kinds: List<LineKind>, title: String, artist: String?, header: Set<Int> = emptySet()): Set<Int> {
        val names = (if (artist != null) listOf(title, artist) else title.trim().split(restatement).takeIf { it.size == 2 }.orEmpty()).map(::comparable).toSet()
        val song = kinds.indexOfFirst { it.isSongStructure }
        if (song < 0) return emptySet()
        var isUnderHeader = true
        return (0 until song).filter { index ->
            val text = lines[index].text.trim()
            val isRestated = kinds[index] == LineKind.LYRIC && (
                names.size == 2 && text.split(restatement).let { parts -> parts.size == 2 && parts.map(::comparable).toSet() == names } ||
                    isUnderHeader && comparable(text) == comparable(title) && kinds[index + 1].let { it == LineKind.BLANK || it == LineKind.METADATA }
                )
            if (kinds[index] == LineKind.LYRIC && !isRestated && index !in header) isUnderHeader = false
            isRestated
        }.toSet()
    }

    /**
     * Whether [line] is a web page's heading naming the page's kind (`Riverlight Chords`, `אקורדים לשיר …`), which the
     * ChordPro app never prints: the text printed beside it is the page's (an advertisement, a control), not a subtitle.
     */
    fun isPageHeading(line: String) = PageHeading.of(line).isOfPage

    private fun comparable(text: String) = text.trim().lowercase().replace(spaces, " ")

    private val restatement = Regex("\\s*:\\s+|\\s+[-\u2013\u2014]\\s+")
    private val spaces = Regex("\\s+")
}
