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
 * The shapes the first line of a copied chord page names its song in: `Riverlight Chords by The Invented Band`,
 * `Riverlight chords`, `The Invented Band - Riverlight`. A `by` is a credit only after the page's kind, since without
 * one it is as often part of the title ("Stand by Me"); a parenthesized tail ("Hallelujah (Live)") is part of the title
 * as often as it names someone, so it is kept. `Artist - Title` is read artist first, although both orders are common.
 */
internal object ChordSheetTitles {
    /** The title [line] names, and the artist where it names one too. */
    fun split(line: String): Pair<String, String?> {
        val text = line.trim()
        kindFirst(text)?.let { return it }
        val kind = pageKind.matchEntire(text)
        val rest = kind?.groupValues?.get(1)?.trim() ?: text
        kind?.groupValues?.get(2)?.trim()?.takeIf { it.isNotEmpty() }?.let { return rest to it }
        val parts = rest.split(dash, limit = 2)
        return if (parts.size == 2 && parts.all { it.isNotBlank() }) parts[1].trim() to parts[0].trim() else rest to null
    }

    /**
     * The lines before the song's first chord row, heading, tab, or grid that name nothing but its [title] and [artist], in
     * either order with a dash or a colon between them (`Artist - Title`, `Artist: Title`): a page restating the header it
     * opened with, which would otherwise open the song as its first lyric. With no [artist], a [title] that is itself two
     * names joined so (`Artist: Title`, a header nothing tells the order of) is restated by its two names either way.
     */
    fun restated(lines: List<Rendered>, kinds: List<LineKind>, title: String, artist: String?): Set<Int> {
        val names = (if (artist != null) listOf(title, artist) else title.trim().split(restatement).takeIf { it.size == 2 }.orEmpty()).map(::comparable).toSet()
        val song = kinds.indexOfFirst { it == LineKind.CHORD || it == LineKind.SECTION || it == LineKind.TAB || it == LineKind.GRID }
        if (song < 0 || names.size < 2) return emptySet()
        return (0 until song).filter { index ->
            kinds[index] == LineKind.LYRIC && lines[index].text.trim().split(restatement).let { parts -> parts.size == 2 && parts.map(::comparable).toSet() == names }
        }.toSet()
    }

    /**
     * The title and the artist of a heading that names the page's kind before the song, as a Hebrew or a Persian page
     * does: `אקורדים לשיר <title> של <artist>` or `آکورد آهنگ <title> از <artist>` ("chords for the song … by …"), with
     * lyrics or tabs for chords, or both. "For the song" is required, since a kind word alone before a name may as well
     * be the title's own; the artist follows the last "of", which a title holds more often than a name does. Null for
     * any other heading.
     */
    internal fun kindFirst(text: String): Pair<String, String?>? {
        val (match, ofWord) = kindFirstHeadings.firstNotNullOfOrNull { (heading, of) -> heading.matchEntire(text.trim())?.let { it to of } }
            ?: return null
        val named = match.groupValues[1].trim()
        val of = named.lastIndexOf(ofWord)
        return if (of > 0 && of + ofWord.length < named.length) {
            named.substring(0, of).trim() to named.substring(of + ofWord.length).trim()
        } else {
            named to null
        }
    }

    /**
     * Whether [line] is a web page's heading naming the page's kind (`Riverlight Chords`, `אקורדים לשיר …`), which the
     * ChordPro app never prints: the text printed beside it is the page's (an advertisement, a control), not a subtitle.
     */
    fun isPageHeading(line: String) = kindFirst(line) != null || pageKind.matchEntire(line.trim()) != null

    private fun comparable(text: String) = text.trim().lowercase().replace(spaces, " ")

    private val restatement = Regex("\\s*:\\s+|\\s+[-\u2013\u2014]\\s+")
    private val spaces = Regex("\\s+")

    private const val VERSION = "(?:\\(ver(?:sion)? *[0-9]+\\)|v[0-9]+)"
    private val pageKind = Regex(
        "^(.+?)(?: +$VERSION)? +(?:chords and lyrics|lyrics and chords|chords|tabs?|lyrics|akkordok|akkord|dalsz\u00f6vege|" +
            "dalsz\u00f6veg|acordes|cifra|accordi|akkorde|akordy)(?: +$VERSION)?(?: +(?:by|[-\u2013\u2014]) +(.+))?$",
        RegexOption.IGNORE_CASE,
    )
    private val dash = Regex(" +[-\u2013\u2014] +")

    /** "Chords", "lyrics", "tabs", or two of them joined by "and" (`\u05de\u05d9\u05dc\u05d9\u05dd \u05d5\u05d0\u05e7\u05d5\u05e8\u05d3\u05d9\u05dd`), then "for the song". */
    private val hebrewKindFirst = Regex(
        "^(?:\u05de\u05d9\u05dc\u05d9\u05dd|\u05d0\u05e7\u05d5\u05e8\u05d3\u05d9\u05dd|\u05d8\u05d0\u05d1\u05d9\u05dd)" +
            "(?: \u05d5(?:\u05de\u05d9\u05dc\u05d9\u05dd|\u05d0\u05e7\u05d5\u05e8\u05d3\u05d9\u05dd|\u05d8\u05d0\u05d1\u05d9\u05dd))? " +
            "\u05dc\u05e9\u05d9\u05e8:? +(.+)$",
    )
    private const val HEBREW_OF = " \u05e9\u05dc "

    /** "Chords" (for the guitar or the piano), "lyrics", or "tab", or two of them joined by "and", then "song" (`آهنگ`). */
    private const val PERSIAN_KIND = "(?:\u0622[\u06a9\u0643]\u0648\u0631\u062f(?: (?:\u06af\u06cc\u062a\u0627\u0631|\u067e\u06cc\u0627\u0646\u0648))?|" +
        "\u0645\u062a\u0646|\u062a\u0628\u0644\u0686\u0631)"
    private val persianKindFirst = Regex("^$PERSIAN_KIND(?: \u0648 $PERSIAN_KIND)? \u0622\u0647\u0646\u06af:? +(.+)$")
    private const val PERSIAN_OF = " \u0627\u0632 "

    private val kindFirstHeadings = listOf(hebrewKindFirst to HEBREW_OF, persianKindFirst to PERSIAN_OF)
}
