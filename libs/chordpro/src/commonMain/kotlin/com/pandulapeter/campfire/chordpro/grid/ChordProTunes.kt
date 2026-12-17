/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingNormalization
import com.pandulapeter.campfire.chordpro.backing.StyleLines
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.SectionType

/** The ABC tunes of a song, numbered as [ChordProPlays.playsOf] finds them. */
public object ChordProTunes {

    /**
     * Every `{start_of_abc}` run of [song] holding a line, in order, by [PlayableTune.environment] (the parser's
     * [ChordProLine.Verbatim.tune], as the text edits count them): read from the song's own blocks, a recalled chorus
     * none, one tune however many blocks a `{comment}` or a `{tempo}` inside it cuts it into.
     */
    public fun tunesOf(song: ChordProSong): List<WrittenTune> = runsOf(song).map { WrittenTune(it.text, it.transpose) }

    /**
     * The pieces each tune of [song] is drawn as, by its environment ([tunesOf]): its lines cut at a blank line and where
     * they cross into the next section block (as a `{tempo: …}` inside the tune cuts its section), each with the offset
     * of its first line in the tune's [WrittenTune.text], so a note heard in the tune is found in the piece drawing it.
     */
    public fun piecesOf(song: ChordProSong): List<List<TunePiece>> = runsOf(song).map { it.pieces() }

    /**
     * The name each tune of [song] is found by, by its environment ([tunesOf]): a tune that is its section's own is named
     * by the section's label (`{start_of_abc: label="Amazing Grace"}`), else by its first `T:` title, and one inside a
     * larger section by its title alone, since that section's label names the section; a tune with neither has none.
     */
    public fun namesOf(song: ChordProSong): Map<Int, String> = runsOf(song)
        .withIndex()
        .mapNotNull { (environment, run) ->
            val title = run.text.lineSequence().firstOrNull { it.startsWith(TITLE_FIELD) }?.removePrefix(TITLE_FIELD)
            val label = run.section.label.takeIf { run.section.isTuneOwn }
            (label ?: title)?.trim()?.takeIf { it.isNotEmpty() }?.let { environment to it }
        }
        .toMap()

    /**
     * The style each tune of [text] plays, by its environment ([tunesOf]): the first `{x_campfire_style}` line inside its
     * `{start_of_abc}` block naming one, as a writer writes a name, or null where none does, when it plays the song's.
     * Read without a parse, as a grid's is (`ChordProGridSections.stylesOf`); the parser keeps the line out of the tune.
     */
    public fun stylesOf(text: String): List<String?> = TuneEnvironmentSpan.spansOf(text).map { span -> span.directives.firstNotNullOfOrNull(StyleLines::nameOn) }

    /** What plays the melody of a tune naming no instrument, or one Campfire does not play: a stored default, never changed. */
    public val DEFAULT_INSTRUMENT: BackingInstrument = BackingInstrument.VIBRAPHONE

    /**
     * What plays the melody of each tune of [text], by its environment ([tunesOf]): the instrument the first
     * `{x_campfire_tune}` line inside its `{start_of_abc}` block naming one names, a melodic one a style's track plays,
     * else [DEFAULT_INSTRUMENT]. Read without a parse, as [stylesOf] is.
     */
    public fun instrumentsOf(text: String): List<BackingInstrument> = TuneEnvironmentSpan.spansOf(text).map { span ->
        span.directives.firstNotNullOfOrNull(TuneInstrumentLines::nameOn)?.let(TuneInstrumentLines::instrumentOf) ?: DEFAULT_INSTRUMENT
    }

    /** The tune of [text] whose block holds the written line [line] (its start line too), by its environment, or null. */
    public fun environmentAt(text: String, line: Int): Int? =
        TuneEnvironmentSpan.spansOf(text).firstOrNull { line in it.start..it.lastLine }?.environment

    /** The tune each written line of [text] stands in, as [environmentAt] finds one's. */
    public fun environmentsIn(text: String): Map<Int, Int> = buildMap {
        TuneEnvironmentSpan.spansOf(text).forEach { span -> (span.start..span.lastLine).forEach { put(it, span.environment) } }
    }

    /**
     * [text] with the tune [environment] playing [styleName] (a style's name or a built-in's id, written as a style's name
     * is written), a `{x_campfire_style}` line inside its block, the first after its `{start_of_abc}` line, as a grid's
     * ([ChordProGridSections.withSectionStyle]); or naming none where that is null or blank, its style lines taken out,
     * when it plays the song's style. Unchanged where the text holds no such tune.
     */
    public fun withTuneStyle(text: String, environment: Int, styleName: String?): String {
        val span = TuneEnvironmentSpan.spansOf(text).getOrNull(environment) ?: return text
        val wanted = styleName?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        if (span.directives.firstNotNullOfOrNull(StyleLines::nameOn) == wanted && span.directives.count(StyleLines::isStyleLine) <= 1) return text
        return GridSectionStyles.withStyle(text, span.directives, insertAt = span.start + span.startLineCount, styleName = wanted)
    }
}

/**
 * A tune as the song writes it: its ABC [text], its lines from its first to its last joined, and the semitones of the last `{transpose}` before it
 * ([transpose], 0 before the first), which move it as they move the chords around it.
 */
public data class WrittenTune(val text: String, val transpose: Int)

/** Whether this section is the one its `{start_of_abc}` opened, rather than a section that holds a tune among its lines. */
internal val ChordProBlock.Section.isTuneOwn get() = type == SectionType.Custom(ABC_ENVIRONMENT)

/**
 * A tune drawn in pieces ([ChordProTunes.piecesOf]): a piece's [text], its lines joined, and [at], where it starts in
 * the tune's whole text.
 */
public data class TunePiece(val text: String, val at: Int)

/**
 * A tune as the song's own blocks hold it: its [lines] (a blank one empty, null where they cross into the next section
 * block), the [transpose] in force at its first line, and that line's [section].
 */
private class TuneRun(val lines: List<String?>, val transpose: Int, val section: ChordProBlock.Section) {
    val text = lines.filterNotNull().dropWhile { it.isEmpty() }.dropLastWhile { it.isEmpty() }.joinToString("\n")

    fun pieces(): List<TunePiece> {
        val pieces = mutableListOf<TunePiece>()
        val piece = mutableListOf<String>()
        var offset = 0
        var pieceAt = 0
        fun flush() {
            if (piece.isNotEmpty()) pieces += TunePiece(piece.joinToString("\n"), pieceAt)
            piece.clear()
        }
        lines.forEach { line ->
            if (line.isNullOrEmpty()) {
                flush()
                // A blank line is a line of the tune's text once its first line has been read; a crossing is none.
                if (line != null && offset > 0) offset += 1
                return@forEach
            }
            if (piece.isEmpty()) pieceAt = offset
            piece += line
            offset += line.length + 1
        }
        flush()
        return pieces
    }
}

/**
 * The tunes of [song] in number order, each from its first line to its last: the blank lines between them kept, any
 * before or after dropped, and every line of another environment or outside the tune left out.
 */
private fun runsOf(song: ChordProSong): List<TuneRun> {
    var transpose = 0
    val starts = mutableMapOf<Int, Pair<Int, ChordProBlock.Section>>()
    val lines = mutableMapOf<Int, MutableList<String?>>()
    val sections = mutableMapOf<Int, ChordProBlock.Section>()
    song.blocks.forEach { block ->
        if (block is ChordProBlock.Transpose) transpose = block.semitones
        if (block !is ChordProBlock.Section) return@forEach
        var current: Int? = null
        block.lines.forEach { line ->
            val tune = (line as? ChordProLine.Verbatim)?.tune
            when {
                tune != null -> {
                    if (tune !in starts) starts[tune] = transpose to block
                    val tuneLines = lines.getOrPut(tune) { mutableListOf() }
                    if (sections.put(tune, block).let { it != null && it !== block }) tuneLines += null
                    tuneLines += line.text
                    current = tune
                }
                line is ChordProLine.Blank -> current?.let { lines.getValue(it) += "" }
                else -> current = null
            }
        }
    }
    return lines.keys.sorted().map { tune ->
        val (transposeAtStart, section) = starts.getValue(tune)
        TuneRun(lines.getValue(tune), transposeAtStart, section)
    }
}

private const val ABC_ENVIRONMENT = "abc"
private const val TITLE_FIELD = "T:"
