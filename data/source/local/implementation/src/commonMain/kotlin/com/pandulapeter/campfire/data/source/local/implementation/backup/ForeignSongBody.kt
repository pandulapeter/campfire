/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter
import com.pandulapeter.campfire.chordpro.convert.ChordSheetLyrics
import com.pandulapeter.campfire.chordpro.convert.ChordSheetSectionLabels
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass
import com.pandulapeter.campfire.data.model.library.normalizedToNfc

/**
 * How the readers of other apps' text formats write a body that mixes ChordPro's directives and inline chords with
 * chords on rows over the lyrics, as OnSong's and ChordPro Manager's files do.
 */
internal object ForeignSongBody {

    /**
     * The body cut at its directive lines, which are written as they are, and every run between them set on its own:
     * the fragment converter takes no text holding a directive, so the whole body cannot go to it in one call. A
     * paragraph with chords in brackets is ChordPro already, and one without a chord row to set is lyrics, escaped. What a tab, a
     * grid, or another literal environment holds is written as it stands, its columns and blank lines included: a chord
     * row over a staff there lines up with its strings, not with a lyric.
     */
    fun chordProOf(lines: List<String>): String {
        val written = mutableListOf<String>()
        val run = mutableListOf<String>()
        var literalEnd: Set<String>? = null
        fun endRun() {
            val text = run.joinToString("\n").trim('\n')
            // The blank lines around a run part it from the directives beside it, as they did in the file.
            val before = run.takeWhile { it.isEmpty() }.size
            val after = if (text.isBlank()) 0 else run.takeLastWhile { it.isEmpty() }.size
            run.clear()
            repeat(minOf(before, 1)) { written += "" }
            if (text.isBlank()) return
            written += chordProOfRun(text)
            repeat(minOf(after, 1)) { written += "" }
        }
        for (line in lines) {
            val trimmed = line.trim()
            val isDirective = trimmed.startsWith("{") && trimmed.endsWith("}")
            val name = if (isDirective) DIRECTIVE_NAME.matchEntire(trimmed)?.groupValues?.get(1)?.lowercase() else null
            when {
                literalEnd != null && name !in literalEnd -> written += line.trimEnd()
                isDirective -> {
                    endRun()
                    written += trimmed
                    literalEnd = if (literalEnd == null) LITERAL_ENVIRONMENTS[name] else null
                }
                else -> run += line.trimEnd()
            }
        }
        endRun()
        return written.joinToString("\n")
    }

    /**
     * One run between directives, its paragraphs with chords in brackets kept as they are and every stretch of the
     * others converted together, so that a heading still opens the section under it: a song typed over years mixes the
     * two ways of writing chords from one verse to the next. The headings of what the converter leaves alone are written
     * as it writes them ([withSections]).
     */
    private fun chordProOfRun(text: String): String {
        val written = mutableListOf<String>()
        val stretch = mutableListOf<String>()
        var isInline = false
        fun endStretch() {
            if (stretch.isEmpty()) return
            val sheet = stretch.joinToString("\n\n")
            val converted = if (isInline) null else ChordSheetConverter.convertFragment(sheet, String::normalizedToNfc)?.trimEnd()
            written += converted ?: withSections(stretch, write = if (isInline) { line -> line } else ChordSheetLyrics::escaped)
            stretch.clear()
        }
        for (paragraph in text.split(PARAGRAPH_BREAK)) {
            val hasInlineChords = INLINE_CHORD.findAllInOnePass(paragraph)
                .any { it.groupValues[2].isNotEmpty() || ChordProChords.parse(it.groupValues[1]) != null }
            if (hasInlineChords != isInline) endStretch()
            isInline = hasInlineChords
            stretch += paragraph
        }
        endStretch()
        return written.joinToString("\n\n")
    }

    /** ChordPro [text] with every heading among its lines opening its section, and every other line as it is. */
    fun withSections(text: String): String = withSections(text.lines().joinToString("\n").split(PARAGRAPH_BREAK), write = { it })

    /**
     * [paragraphs] with every heading among their lines opening its section, which lasts until the next heading, or
     * written as a comment where it names no kind of section ChordPro has or has nothing under it: the section played
     * again. Every other line is written by [write].
     */
    private fun withSections(paragraphs: List<String>, write: (String) -> String): String {
        val written = mutableListOf<String>()
        var opened: ChordSheetSectionLabels.Heading? = null
        var openedAt = 0
        fun endSection() {
            val section = opened ?: return
            opened = null
            val end = written.indexOfLast { it.isNotEmpty() } + 1
            if (end == openedAt) written[openedAt - 1] = "{comment: ${section.label}}" else written.add(end, "{end_of_${section.type}}")
        }
        paragraphs.forEachIndexed { index, paragraph ->
            if (index > 0) written += ""
            paragraph.lines().forEachIndexed { lineIndex, line ->
                val heading = ChordSheetSectionLabels.headingOf(line, startsParagraph = lineIndex == 0)
                if (heading == null) {
                    written += write(line)
                } else {
                    endSection()
                    written += if (heading.type == null) "{comment: ${heading.label}}" else "{start_of_${heading.type}: ${heading.label}}"
                    if (heading.type != null) {
                        opened = heading
                        openedAt = written.size
                    }
                }
            }
        }
        endSection()
        return written.joinToString("\n")
    }

    private val PARAGRAPH_BREAK = Regex("""\n(?:[ \t]*\n)+""")

    private val DIRECTIVE_NAME = Regex("""\{\s*([A-Za-z_]+)\s*(?::.*)?\}""")

    /** The directives that open an environment ChordPro reads literally, each to the names of the ones that close it. */
    private val LITERAL_ENVIRONMENTS = listOf("tab" to "t", "grid" to "g", "abc" to null, "ly" to null, "svg" to null, "textblock" to null)
        .flatMap { (kind, short) ->
            val ends = setOfNotNull("end_of_$kind", short?.let { "eo$it" })
            listOfNotNull("start_of_$kind" to ends, short?.let { "so$it" to ends })
        }
        .toMap()

    /**
     * A bracket that may hold a chord. A section heading such as `[Chorus]` or `[Bridge]` has the same shape, so one is
     * taken for a chord only where it is set against a syllable or reads as a chord name, which keeps an annotated
     * `[G*]Down` as it is written.
     */
    private val INLINE_CHORD = Regex("""\[([A-G][^\]\s]*)](\S?)""")
}
