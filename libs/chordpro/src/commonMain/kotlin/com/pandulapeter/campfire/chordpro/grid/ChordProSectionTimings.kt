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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProMetaItems
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * The tempo and the time signature of a chart's sections, read and set. A section's own are the standard `{tempo}` and
 * `{time}` lines standing directly before its `{start_of_grid}`, so that every ChordPro program reads them as the change
 * they are, and the section edits ([ChordProGridSections]) carry them with it. A line in the body holds from where it
 * stands until the next one, so every edit here and there keeps every other section in the tempo and time signature it
 * played in, writing a line before one that would otherwise change ([withTimingsKept]). The section opening the song's
 * body has none of its own: a line before it would be the header's, so its tempo and time signature are the song's.
 *
 * A hidden grid is heard nowhere but under the parts sung over it, each in the time signature in force at the part, so
 * its time signature is its first singing part's ([ChordProBlockTimings]), read and set there: what its sheet shows and
 * sets is what is heard.
 */
public object ChordProSectionTimings {

    /** The tempo and time signature of every grid of [text] holding a line, by its environment, as [GridSection]s are listed. */
    public fun timingsOf(text: String): List<GridSectionTiming> = timingsOf(ChordProTextReading(text))

    /** [timingsOf] for the text [reading] read. */
    public fun timingsOf(reading: ChordProTextReading): List<GridSectionTiming> {
        val lines = reading.lines
        val inForce = inForceOf(reading.song)
        val singers = firstSingersOf(reading)
        val singerTimings = if (singers.isEmpty()) emptyList() else ChordProBlockTimings.timingsOf(reading)
        return reading.gridSpans.map { span ->
            val isOpening = isOpening(lines, span)
            val own = if (isOpening) emptyList() else ownLinesOf(lines, span).map { readableKindOf(lines[it]) }
            val singer = singers[span.environment]?.let(singerTimings::getOrNull)
            GridSectionTiming(
                tempo = inForce[span.environment]?.tempo,
                time = singer?.time ?: inForce[span.environment]?.time,
                hasOwnTempo = Field.TEMPO in own,
                hasOwnTime = singer?.hasOwnTime ?: (Field.TIME in own),
                isOpening = isOpening,
            )
        }
    }

    /**
     * The block that first sings over each hidden grid of [reading], by the grid's environment: where the grid is first
     * heard, so where its time signature is read and set. A hidden grid no part sings over has none.
     */
    private fun firstSingersOf(reading: ChordProTextReading): Map<Int, Int> {
        val hidden = ChordProGrids.gridsOf(reading.song).filter { it.isHidden }.mapTo(mutableSetOf()) { it.environment }
        if (hidden.isEmpty()) return emptyMap()
        val singers = mutableMapOf<Int, Int>()
        reading.blocks.forEachIndexed { index, block ->
            val grid = block.section?.let(reading::played)?.takeIf { it in hidden }
            if (grid != null && grid !in singers) singers[grid] = index
        }
        return singers
    }

    /**
     * [text] with the grid [environment] played at [tempo] (as `{tempo}` writes one), every other section as it was: a
     * line of its own before it, or, where it opens the song, the song's own tempo. A tempo it would play without a line
     * of its own, and a null one, take its line away. A song naming no tempo is given [songTempo] in its header first,
     * since the body's first line would otherwise be read as the whole song's.
     */
    public fun withTempo(text: String, environment: Int, tempo: String?, songTempo: String): String =
        withValue(text, environment, Field.TEMPO, tempo?.trim()?.takeIf(Field.TEMPO::isReadable), songTempo)

    /**
     * [text] with the grid [environment] played in [time] (as `{time}` writes one), as [withTempo] sets a tempo; a hidden
     * grid's is its first singing part's, set as [ChordProBlockTimings.withTime] sets a part's.
     */
    public fun withTime(text: String, environment: Int, time: String?, songTime: String): String {
        val singer = firstSingersOf(ChordProTextReading(text))[environment]
        if (singer != null) return ChordProBlockTimings.withTime(text, singer, time, songTime)
        return withValue(text, environment, Field.TIME, time?.trim()?.takeIf(Field.TIME::isReadable), songTime)
    }

    private fun withValue(text: String, environment: Int, field: Field, value: String?, songValue: String): String {
        val span = GridEnvironmentSpan.spansOf(text).getOrNull(environment) ?: return text
        val lines = ChordProLines.splitLines(text)
        val others = List(GridEnvironmentSpan.spansOf(text).size) { it.takeUnless { it == environment } }
        if (isOpening(lines, span)) {
            val current = inForceOf(text)[environment]?.of(field)
            if (value == null || field.isSame(current, value)) return text
            val set = withHeaderValue(text, field, value)
            // A song naming none is given its own: every part with no value before it plays in the song's, as it did.
            return if (current == null) set else withTimingsKept(text, set, others)
        }
        val existing = ownLinesOf(lines, span).firstOrNull { readableKindOf(lines[it]) == field }
        val without = if (existing == null) text else ChordProLines.joinLines(lines.filterIndexed { index, _ -> index != existing }, text)
        val edited = when {
            value == null || field.isSame(inForceOf(without)[environment]?.of(field), value) -> without
            else -> withOwnLine(withSongValue(without, field, songValue), environment, field, value)
        }
        if (edited == text) return text
        val kept = withTimingsKept(text, edited, others)
        return if (value == null && existing != null) withRestoringLineDropped(kept, environment + 1, field) else kept
    }

    /**
     * [text] without the own line of [field] of the grid [environment] where it plays that value without it: the line a
     * set wrote so that the grid kept its value, which a clear leaves repeating what is in force.
     */
    private fun withRestoringLineDropped(text: String, environment: Int, field: Field): String {
        val span = GridEnvironmentSpan.spansOf(text).getOrNull(environment) ?: return text
        val lines = ChordProLines.splitLines(text)
        val own = ownLinesOf(lines, span).lastOrNull { readableKindOf(lines[it]) == field } ?: return text
        val value = valueOf(lines[own]) ?: return text
        val without = ChordProLines.joinLines(lines.filterIndexed { index, _ -> index != own }, text)
        return if (field.isSame(inForceOf(without)[environment]?.of(field) ?: field.unnamedValue, value)) without else text
    }

    /**
     * [after], a section edit of [before], with every section of it that [origins] names (by its environment in [before],
     * null for none to keep) in the tempo and time signature it played in there: a line of its own written before each
     * that would play otherwise, in order, since a line changes the sections after it too. A section that comes to open
     * the song brings its own lines into the header as the song's, and sets the header's where it played in another.
     */
    internal fun withTimingsKept(before: String, after: String, origins: List<Int?>): String {
        val wanted = inForceOf(before)
        var text = withOpeningLinesInHeader(after) { GridEnvironmentSpan.spansOf(it).firstOrNull()?.let { span -> span.drawnFrom(ChordProLines.splitLines(it)) } }
        var inForce = inForceOf(text)
        // Read again only after a line is written, so that a long chart's grids are not found again for each of them.
        var spans = GridEnvironmentSpan.spansOf(text)
        var lines = ChordProLines.splitLines(text)
        spans.indices.forEach { environment ->
            val want = origins.getOrNull(environment)?.let(wanted::get) ?: return@forEach
            Field.entries.forEach { field ->
                val current = inForce[environment]?.of(field)
                val value = field.keptValueOf(want, current) ?: return@forEach
                val span = spans[environment]
                if (field.isSame(current, value)) return@forEach
                text = if (isOpening(lines, span)) withHeaderValue(text, field, value) else withOwnLine(text, environment, field, value)
                spans = GridEnvironmentSpan.spansOf(text)
                lines = ChordProLines.splitLines(text)
                inForce = inForceOf(text)
            }
        }
        return text
    }

    /**
     * Where the grid [span] stands with its own lines ([ownLinesOf]) and the strokes drawn on it: the first of them, else its start line. What a section
     * edit takes with it.
     */
    internal fun blockStartOf(lines: List<String>, span: GridEnvironmentSpan): Int =
        if (isOpening(lines, span)) span.drawnFrom(lines) else ownLinesOf(lines, span).firstOrNull() ?: span.drawnFrom(lines)

    /** The `{tempo}` and `{time}` lines standing directly before the grid [span]'s start line and its strokes, top down. */
    private fun ownLinesOf(lines: List<String>, span: GridEnvironmentSpan): List<Int> {
        val end = span.drawnFrom(lines)
        return (startAbove(lines, end) until end).toList()
    }

    /**
     * The first of the `{tempo}` and `{time}` lines of [lines] standing directly above the line [line], from [from] on, [line]
     * itself where there are none.
     */
    internal fun startAbove(lines: List<String>, line: Int, from: Int = 0): Int {
        var first = line
        while (first > from && kindAt(lines, first - 1) != null) first--
        return first
    }

    private fun isOpening(lines: List<String>, span: GridEnvironmentSpan) = ChordProHeaderLayout.bodyStartIndex(lines) >= span.drawnFrom(lines)

    /** [text] with a `{tempo}` or `{time}` line of [value] directly before the grid [environment], replacing its own one. */
    private fun withOwnLine(text: String, environment: Int, field: Field, value: String): String {
        val span = GridEnvironmentSpan.spansOf(text)[environment]
        val lines = ChordProLines.splitLines(text).toMutableList()
        val line = "{${field.directiveName}: $value}"
        val existing = ownLinesOf(lines, span).firstOrNull { readableKindOf(lines[it]) == field }
        if (existing == null) lines.add(span.drawnFrom(lines), line) else lines[existing] = line
        return ChordProLines.joinLines(lines, text)
    }

    /**
     * [text] with a header line of [field] where the song names none of it anywhere, reading [songValue]: the first
     * body line of a field the header lacks is read as the whole song's, not as a change.
     */
    internal fun withSongValue(text: String, field: Field, songValue: String): String {
        val metadata = ChordProParser.parse(text).metadata
        val named = if (field == Field.TEMPO) metadata.tempo else metadata.time
        return if (named == null) ChordProMetadataFields.declare(text, mapOf(field.metadataField to songValue)) else text
    }

    /**
     * [text] with its header's [field] reading [value]: its readable line rewritten, or an empty one filled in, else a
     * line added there. One the parser cannot read (`{tempo: Moderato}`) stays, since it reads the added line past it.
     */
    internal fun withHeaderValue(text: String, field: Field, value: String): String {
        val lines = ChordProLines.splitLines(text).toMutableList()
        val header = (0 until ChordProHeaderLayout.bodyStartIndex(lines)).filter { kindAt(lines, it) == field }
        val written = header.firstOrNull { readableKindOf(lines[it]) == field } ?: header.firstOrNull { valueOf(lines[it]) == null }
        if (written == null) {
            lines.add(ChordProHeaderLayout.metadataInsertionIndex(lines, field.directiveName), "{${field.directiveName}: $value}")
        } else {
            // The line set as a text of its own, which keeps its spelling and every other line of the field.
            lines[written] = ChordProMetadataFields.set(lines[written], mapOf(field.metadataField to value))
        }
        return ChordProLines.joinLines(lines, text)
    }

    /**
     * [text] with the lines a section moved to the song's opening brought with it (a header's second line of a field,
     * standing directly before that section, which the parser would pass over) made the header's own value; one the
     * parser takes already, or cannot read, stays where it is. The section is the one starting at the line [firstStartOf]
     * finds in a text, where one is there.
     */
    internal fun withOpeningLinesInHeader(text: String, firstStartOf: (String) -> Int?): String {
        var result = text
        Field.entries.forEach { field ->
            val lines = ChordProLines.splitLines(result)
            val start = firstStartOf(result)?.takeIf { ChordProHeaderLayout.bodyStartIndex(lines) >= it } ?: return result
            val first = startAbove(lines, start)
            // A line the parser cannot read takes no part: it is nobody's value, and is kept as the words it is.
            val header = (0 until start).filter { kindAt(lines, it) == field && (readableKindOf(lines[it]) == field || valueOf(lines[it]) == null) }
            val brought = header.lastOrNull { readableKindOf(lines[it]) == field }?.takeIf { it >= first && it != header.first() } ?: return@forEach
            val value = valueOf(lines[brought]) ?: return@forEach
            val passedOver = header.drop(1).toSet()
            result = withHeaderValue(ChordProLines.joinLines(lines.filterIndexed { index, _ -> index !in passedOver }, result), field, value)
        }
        return result
    }

    /** The tempo and time signature in force at the first line of each grid of [text] holding a bar, by its environment. */
    private fun inForceOf(text: String): Map<Int, InForce> = inForceOf(ChordProParser.parse(text))

    private fun inForceOf(song: ChordProSong): Map<Int, InForce> =
        ChordProGrids.gridsOf(song).associate { it.environment to InForce(it.tempo, it.time) }

    /**
     * The tempo and time signature in force at one place, as the file writes them; null where the song names none the
     * parser can read, the header's own included: it is played in no such value, so none is ever written to keep it.
     */
    internal class InForce(tempo: String?, time: String?) {
        val tempo = tempo?.takeIf(Field.TEMPO::isReadable)
        val time = time?.takeIf(Field.TIME::isReadable)

        fun of(field: Field) = if (field == Field.TEMPO) tempo else time
    }

    /** [kindOf] the line [index] of [lines], null too for one the line above goes on in (`# a note \`), which is part of that line. */
    internal fun kindAt(lines: List<String>, index: Int): Field? =
        if (lines.getOrNull(index - 1)?.endsWith(ChordProContinuations.MARKER) == true) null else kindOf(lines[index])

    internal fun kindOf(line: String): Field? {
        val directive = ChordProDirectives.matchDirective(line.trim()) ?: return null
        return when (ChordProHeaderLayout.metadataKind(directive)) {
            ChordProVocabulary.TEMPO -> Field.TEMPO
            ChordProVocabulary.TIME -> Field.TIME
            else -> null
        }
    }

    /** [kindOf], null too for a line whose value the parser cannot read, which sets nothing: an edit leaves it as the words it is. */
    internal fun readableKindOf(line: String): Field? = kindOf(line)?.takeIf { it.isReadable(valueOf(line)) }

    internal fun valueOf(line: String) = ChordProDirectives.matchDirective(line.trim())
        ?.let { ChordProMetaItems.standardMeta(it) ?: it }?.value?.trim()?.takeIf { it.isNotEmpty() }

    /** @param unnamedValue What is played where the song names no value of the field. */
    internal enum class Field(val directiveName: String, val metadataField: ChordProMetadataFields.Field, val unnamedValue: String) {
        TEMPO(ChordProVocabulary.TEMPO, ChordProMetadataFields.Field.TEMPO, unnamedValue = ChordProTempo.UNNAMED.toString()),
        TIME(ChordProVocabulary.TIME, ChordProMetadataFields.Field.TIME, unnamedValue = ChordProTime.UNNAMED.let { (beats, unit) -> "$beats/$unit" }),
        ;

        /** Whether the parser reads [value], as it decides for every line of the field, the header's or the body's. */
        fun isReadable(value: String?) = value != null && metadataField.kind.isReadable(value)

        /**
         * The value a section that played in [wanted] is to be given where [current] is in force: what is played with none
         * named where it had none and now would have one, null where there is none either way.
         */
        fun keptValueOf(wanted: InForce, current: String?) = wanted.of(this) ?: unnamedValue.takeIf { current != null }

        /** Whether [written] plays as [value]: `{time: C}` is `4/4`, and a value missing plays as no other. */
        fun isSame(written: String?, value: String) = when (this) {
            TEMPO -> ChordProTempo.parse(written)?.let { it == ChordProTempo.parse(value) } == true
            TIME -> ChordProTime.parse(written)?.let { it == ChordProTime.parse(value) } == true
        }
    }
}
