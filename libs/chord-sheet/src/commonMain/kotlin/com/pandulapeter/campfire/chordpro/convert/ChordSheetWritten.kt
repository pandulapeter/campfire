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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isChordOrLatinName
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter.isChordLine
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives

/** Which texts are written in ChordPro already, and which web pages hold a chord sheet all the same. */
internal object ChordSheetWritten {

    /**
     * Whether [text] is ChordPro by what [ChordSheetConverter.isChordPro] says of it, less the lines [countOverLyrics]
     * finds to be rows of bracketed chords spaced over the lyrics.
     */
    fun isChordPro(text: String, countOverLyrics: (List<String>) -> Int): Boolean {
        if (ChordProTextExport.isExport(text)) return false
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.any { line ->
                ChordProDirectives.isKnownDirective(line.trim()) || ChordProDirectives.brackets(line).any {
                    it.content.none(Char::isWhitespace) && isChordOrLatinName(it.content) &&
                        line.getOrNull(it.range.last + 1)?.let { next ->
                            next in 'A'..'Z' || next in 'a'..'z' || next in '\u00c0'..'\u024f' || next in '\u0370'..'\u04ff'
                        } == true
                }
            }) return true
        val inline = lines.count { line -> ChordProDirectives.brackets(line).any { chord(it.content) } }
        if (inline == 0 || inline * 2 < lines.size) return false
        return (inline - countOverLyrics(text.lines())) * 2 >= lines.size
    }

    /**
     * Whether a document of [lines] is a ChordPro file's own text printed out: one that names its song in a directive, or
     * writes many. A book of songs may hold a line in braces (`{c}`), and one of chords in brackets among the words is laid
     * out as any other ([ChordSheetInlineBrackets]).
     */
    fun isPrinted(lines: List<Rendered>): Boolean {
        val directives = lines.map { it.text.trim() }.filter(ChordProDirectives::isKnownDirective)
        if (directives.isEmpty()) return false
        val areMany = directives.size * MOST_LINES_PER_DIRECTIVE >= lines.count { it.text.isNotBlank() }
        return (areMany || directives.any(titleDirective::containsMatchIn)) &&
            !ChordProTextExport.isExport(lines.joinToString("\n") { it.text })
    }

    /**
     * Whether [text], a page's or cut from one, holds a song with its chords in brackets among the words, two lines of it
     * at least and no fewer than its chord rows.
     */
    fun holdsInlineChords(text: String): Boolean {
        val lines = text.lines()
        val inline = lines.count { line ->
            val found = ChordProDirectives.brackets(line)
            found.any { chord(it.content) } && line.length > found.sumOf { it.range.count() + 1 }
        }
        return inline >= 2 && inline >= lines.count(::isChordLine)
    }

    /**
     * Whether [lines], a page's with chords in brackets among its words, hold parts of a chord sheet beside them: a chord
     * row, a tab, or a heading no sung line would be. One with a directive is ChordPro all the same.
     */
    fun isMixed(lines: List<String>) = lines.none { ChordProDirectives.isKnownDirective(it.trim()) } &&
        (lines.any { it.isNotBlank() && (isChordLine(it) || ChordSheetHeadings.parse(it)?.isAmbiguous == false) } ||
            ChordSheetStaves.tabStrings(lines).any { it })

    /** The chord sheet a web page writes among directives: its [text] with each of them a blank line, and the [header] they make. */
    class Sheet(val text: String, val header: List<String>) {
        val title = valueOf("title")?.let { PageTitle(it, valueOf("artist")) }

        /** The converted [song] under the [header], which wins over what the sheet's own lines say of the same. */
        fun headed(song: String): String {
            if (header.isEmpty()) return song
            val lines = song.lines()
            val entries = lines.takeWhile { directive(it)?.first in headerNames }
            val names = header.mapTo(mutableSetOf()) { directive(it)?.first }
            val body = lines.drop(entries.size).dropWhile(String::isBlank)
            return (header + entries.filter { directive(it)?.first !in names } + "" + body).joinToString("\n")
        }

        private fun valueOf(name: String) = header.firstNotNullOfOrNull { line -> directive(line)?.takeIf { it.first == name }?.second }
    }

    /**
     * The chord sheet [text], a web page's, writes among its directives, or null where it is ChordPro. A directive is
     * evidence only of what it directs: a page breaking its columns, or naming its song over the first chords, may still
     * set its chords in rows over the words, which one with a chord in brackets, or with a directive writing a line of
     * the song (a section, a comment, a key in its middle), does not.
     */
    fun sheetOf(text: String): Sheet? {
        val lines = text.lines()
        val directives = lines.indices.filter { ChordProDirectives.isKnownDirective(lines[it].trim()) }
        if (directives.isEmpty() || lines.any { line -> ChordProDirectives.brackets(line).any { chord(it.content) } }) return null
        val firstRow = lines.indexOfFirst(::isChordLine)
        val header = directives.mapNotNull { index ->
            val (name, value) = directive(lines[index]) ?: return null
            if (name in layoutNames) return@mapNotNull null
            if (name !in metadataNames || index > firstRow) return null
            lines[index].trim().takeIf { value.isNotEmpty() }
        }
        val rest = lines.mapIndexed { index, line -> if (index in directives) "" else line }.joinToString("\n")
        return if (ChordSheetStructure.hasSongStructure(rest)) Sheet(rest, header) else null
    }

    /** The full name and the value of the directive on [line], or null for none. */
    private fun directive(line: String): Pair<String, String>? = directive.matchEntire(line.trim())?.destructured?.let { (name, value) ->
        name.lowercase().let { shortNames[it] ?: it } to value
    }

    private val directive = Regex("\\{\\s*([A-Za-z_]+)\\s*:?\\s*(.*?)\\s*\\}")
    private val shortNames = mapOf("t" to "title", "st" to "subtitle", "lang" to "language")
    private val metadataNames = setOf(
        "title", "subtitle", "artist", "composer", "lyricist", "arranger", "album", "year",
        "copyright", "key", "capo", "tempo", "time", "duration", "tag", "language",
    )
    private val headerNames = metadataNames + "define"
    private val layoutNames = setOf("column_break", "colb", "columns", "col", "new_page", "np", "new_physical_page", "npp")

    private val titleDirective = Regex("^\\{\\s*(?:title|t)\\b", RegexOption.IGNORE_CASE)

    /** How many printed lines a ChordPro file naming no title has at most for each of its directives. */
    private const val MOST_LINES_PER_DIRECTIVE = 60
}
