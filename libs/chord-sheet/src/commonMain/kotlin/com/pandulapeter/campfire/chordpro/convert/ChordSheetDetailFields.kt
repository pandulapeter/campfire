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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chordTokens
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter.isChordLine
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter.isHeading
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields.Field

/**
 * The lines about a song whose place among the others says so, rather than a label the song's header is read by, taken out
 * of the song and read once it is converted: a value of theirs fills a field the song leaves empty, and nothing else.
 * Handed to the header's reader as lines of its own they would have it look for a title to go with them, which where the
 * song opens with none is its first lyric.
 */
internal object ChordSheetDetailFields {

    /** The [song] with the fields it left empty filled from the details, and what is still to be said of them ([noteOf]). */
    class Filled(song: String, details: List<ChordSheetDetail>) {

        val song: String
        private val said: Map<Field, String>

        init {
            val metadata = ChordProParser.parseMetadata(song)
            val offered = mutableMapOf<Field, String>()
            for (detail in details) detail.values.forEach { (field, value) -> if (field !in offered) offered[field] = value }
            val missing = offered.filterKeys { ChordProMetadataFields.valueOf(metadata, it) == null }
            this.song = if (missing.isEmpty()) song else ChordProMetadataFields.set(song, missing)
            said = offered.mapValues { (field, value) -> ChordProMetadataFields.valueOf(metadata, field) ?: value }
        }

        /** The comment [detail] leaves in the song: none where the song now says all of it. */
        fun noteOf(detail: ChordSheetDetail): String? = detail.text.takeIf { detail.isNote || detail.values.any { (field, value) -> !isSaid(field, value) } }

        private fun isSaid(field: Field, value: String) = said[field].orEmpty().let { if (field in names) it.contains(value, ignoreCase = true) else it == value }
    }

    /** Those of a song's [lines] that are read after its conversion, by their indices. */
    fun taken(lines: List<Rendered>): Map<Int, ChordSheetDetail> {
        val firstRow = lines.indexOfFirst { !it.isDetail && (chordTokens(it) != null || isHeading(it.text)) }
        // How many of the song's own lines open with each label: one telling who sings what names no artist (`Singer: Amen`).
        val cues by lazy { (firstRow.coerceAtLeast(0) until lines.size).filter { !lines[it].isDetail }.groupingBy { labelOf(lines[it]) }.eachCount() }
        fun isCue(index: Int) = labelOf(lines[index]).let { label -> label != null && (cues[label] ?: 0) > 1 }
        val placed = lines.indices.mapNotNull { index -> besideDetail(lines, index)?.let { index to it } }
            .filterNot { (index, detail) -> Field.ARTIST in detail.values && isCue(index) }
        return (placed + listOfNotNull(loneKey(lines, firstRow))).toMap()
    }

    /**
     * What the line at [index] says where it is not known to be a detail but stands right against one: the value behind a
     * label, or who performed the song in a sentence of its own (`As recorded by The Invented Band`; a bare "by" opens a
     * lyric too). The header's reader keeps what it reads itself. A capo is left where another line names one as well, as
     * it may be that line's, in words nothing reads.
     */
    private fun besideDetail(lines: List<Rendered>, index: Int): ChordSheetDetail? {
        val line = lines[index]
        fun isDetail(at: Int) = lines.getOrNull(at)?.let { it.isDetail && it.text.isNotBlank() && chordTokens(it) == null } == true
        if (line.isDetail || line.text.isBlank() || !isDetail(index - 1) && !isDetail(index + 1) || chordTokens(line) != null || isHeading(line.text)) return null
        val text = line.text.trim()
        val labelled = ChordSheetMetadata.metadata(text)?.takeIf { it.second.isNotBlank() }
        if (labelled != null && ChordSheetProfile.isInHeader(index)) return null
        val (name, value) = labelled ?: performedBy.matchEntire(text)?.let { "artist" to it.groupValues[1].replace(fullStop, "$1") } ?: return null
        if (name == "capo" && lines.indices.any { it != index && ChordSheetDetailValues.namesCapo(lines[it].text) }) return null
        return fieldOf(name, value)?.let { ChordSheetDetail(text, mapOf(it)) }
    }

    private fun labelOf(line: Rendered) = line.text.substringBefore(':', "").trim().lowercase().ifEmpty { null }

    /** The field [ChordSheetMetadata.metadata]'s [name] fills and the [value] a file keeps for it; null where it has not its shape. */
    private fun fieldOf(name: String, value: String): Pair<Field, String>? {
        val (field, kept) = when (name) {
            "key" -> Field.KEY to ChordSheetDetailValues.key(value)
            "time" -> Field.TIME to ChordSheetDetailValues.time(value)
            "tempo" -> Field.TEMPO to ChordSheetDetailValues.tempo(value)
            "capo" -> Field.CAPO to value
            "album" -> Field.ALBUM to value
            "artist" -> Field.ARTIST to value.takeIf { ChordSheetDetailLines.isName(it) && !isChordLine(it) }
            "composer" -> Field.COMPOSER to value.takeIf(ChordSheetDetailLines::isName)
            "lyricist" -> Field.LYRICIST to value.takeIf(ChordSheetDetailLines::isName)
            else -> return null
        }
        return if (kept == null) null else field to kept
    }

    /** The detail [text] nothing else reads: a comment, whose time signature, tempo, and capo the song still takes where it names none. */
    fun scanned(text: String): ChordSheetDetail {
        val values = buildMap {
            ChordSheetDetailValues.saidTime(text)?.let { put(Field.TIME, it) }
            ChordSheetDetailValues.saidTempo(text)?.let { put(Field.TEMPO, it) }
            ChordSheetDetailValues.saidCapo(text)?.let { put(Field.CAPO, it) }
        }
        return ChordSheetDetail(text, values, isNote = true)
    }

    /**
     * The key among the details before the [firstRow] of a song that stands on a line of its own under no label a key has
     * (`D minor`, or `Am` beside another detail), and with no sung line straight under it, whose chord it would be. Of
     * several each is a chord.
     */
    private fun loneKey(lines: List<Rendered>, firstRow: Int): Pair<Int, ChordSheetDetail>? {
        fun at(index: Int) = lines.getOrNull(index)?.takeIf { it.text.isNotBlank() }
        val keys = (0 until firstRow).filter { lines[it].isDetail }.mapNotNull { line -> ChordSheetDetailValues.loneKey(lines[line].text)?.let { line to it } }
        val (index, key) = keys.singleOrNull() ?: return null
        val text = lines[index].text.trim()
        val isBesideDetail = at(index - 1)?.isDetail == true || at(index + 1)?.isDetail == true
        if (at(index + 1)?.let { !it.isDetail && !isHeading(it.text) } == true || !isBesideDetail && ' ' !in text) return null
        return index to ChordSheetDetail(text, mapOf(Field.KEY to key), isNote = ChordSheetDetailValues.isModal(text))
    }

    private val performedBy = Regex("^(?:(?:as|originally|first) ){0,2}(?:recorded|performed|sung) by (.+)$", RegexOption.IGNORE_CASE)

    /** The full stop of a sentence, not an initial's. */
    private val fullStop = Regex("(\\p{L}{3})\\.$")
    private val names = setOf(Field.ARTIST, Field.COMPOSER, Field.LYRICIST, Field.ALBUM)
}
