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
import com.pandulapeter.campfire.chordpro.convert.ChordSheetText.headerValue
import com.pandulapeter.campfire.pageSong.textLinesOf

/**
 * The header of a text that has its chords in brackets, and is ChordPro by them, but names its song in plain lines on top,
 * as a text file typed by hand does:
 *
 * ```
 * Riverlight
 * The Invented Band
 * Key: G
 * ```
 *
 * The title may stand alone over the labels, and may be labelled too (`Title: Riverlight`). A bare line is one only right over
 * a labelled line (a key, a tempo, a capo, an artist), where no lyric stands. Without it a first line may as well be the first
 * lyric or a remark, and two names on it or on two lines come in either order, so all of those stay lines of the song. So does
 * a line under a label no field of a header holds (`Style: Folk`), which stands as written under the header made of the rest.
 * One saying more than its field does (`Capo: 2 (or 4 with D shapes)`) is both read and kept, and one naming several values of
 * it (`Capo: 2 or 4`) only kept.
 */
internal object ChordProPlainHeader {

    /** [text] with its plain header written as directives, or null where it has none, or names its song already. */
    fun written(text: String): String? {
        if (ChordProParser.parseMetadata(text).title != null) return null
        val lines = textLinesOf(text)
        val start = lines.indexOfFirst { it.isNotBlank() }
        val header = if (start < 0) null else headerAt(lines, start)
        // A text of several songs is not one of its first song's name.
        if (header == null || hasHeaderAfter(lines, header.end)) return null
        return (header.directives + "" + (header.kept + lines.drop(header.end)).dropWhile { it.isBlank() }).joinToString("\n")
    }

    /** The [directives] a header makes, its lines [kept] as written since no directive holds all they say, and the index of the line after it. */
    private class Header(val directives: List<String>, val kept: List<String>, val end: Int)

    private fun hasHeaderAfter(lines: List<String>, from: Int) =
        (from until lines.size).any { index -> lines[index].isNotBlank() && lines.getOrNull(index - 1)?.isBlank() == true && headerAt(lines, index) != null }

    private fun headerAt(lines: List<String>, start: Int): Header? {
        // Judged as the converter renders them, so that a line taken for a label here is one to it too.
        val rendered = (start until lines.size).asSequence().map { render(lines[it]) }
        val names = namesOf(rendered.take(MAX_NAMES + 1).map { it.text.trim() }.toList()) ?: return null
        val rows = rendered.drop(names.size).take(MAX_LABELS)
            .takeWhile { (isLabelled(it.text) || isRemark(it.text)) && '[' !in it.text && '{' !in it.text && !isSeveralLabels(it.text) }.toList()
            .let { rows -> if (isOverItsValue(rows.lastOrNull(), lines.getOrNull(start + names.size + rows.size))) rows.dropLast(1) else rows }
        if (rows.none { isLabelled(it.text) }) return null
        val first = start + names.size
        val kept = rows.indices.filter { index -> rows[index].text.let { !isLabelled(it) || !isEmptyLabel(it) && !ChordSheetMetadata.isReadWhole(it) } }
        val valued = rows.filter { row -> row.text.let { isLabelled(it) && !isEmptyLabel(it) && ChordSheetMetadata.isReadClearly(it) } }
        val fields = SongHeader.fields(valued, valued.map(::featuresOf), valued.map { LineKind.METADATA })
        // A second tempo is a change further on, and chords named as they sound over a capo would have to be moved.
        if (fields.changes.isNotEmpty() || fields.soundingCapo > 0) return null
        val entries = SongHeader.entries(SongHeader.noTitle, fields.entries)
        val hasTitle = entries.any { it.startsWith("{title: ") }
        val hasArtist = entries.any { it.startsWith("{artist: ") }
        if (hasTitle == names.isNotEmpty() || hasArtist && names.size == MAX_NAMES) return null
        val directives = listOfNotNull(names.getOrNull(0)?.let { "{title: ${headerValue(PageHeading.withoutKind(it))}}" }, names.getOrNull(1)?.let { "{artist: ${headerValue(SongHeader.creditName(it) ?: it)}}" }) + entries
        return Header(directives, kept = kept.map { lines[first + it] }, end = first + rows.size)
    }

    /**
     * The title, or the title and the artist, that the [first] lines of a text name, none where they open with its labels, and
     * null where more names stand there than a header has. An artist is no `Label: value`, but for a credit (`Words: Someone`),
     * and a title is none where its label is one of [remarkLabels]: any other may be a title's own colon (`Love: A Song`).
     */
    private fun namesOf(first: List<String>): List<String>? {
        val names = first.takeWhile(::isName)
        val title = names.firstOrNull()?.takeUnless { ':' in it && it.substringBefore(':').trim().lowercase() in remarkLabels } ?: return emptyList()
        val artist = names.getOrNull(1)?.takeIf { ':' !in it || SongHeader.creditName(it) != null }
        return when {
            artist == null -> listOf(title)
            names.getOrNull(2)?.let { ':' !in it } == true -> null
            else -> listOf(title, artist)
        }
    }

    /** Whether [line] is a `Label: value` a header has no field for. */
    private fun isRemark(line: String) = ':' in line && isName(line)

    /** One of the lines [textLinesOf] parts a text into, as the converter reads it. */
    private fun render(line: String) = ChordSheetConverter.render(ChordSheet.ofPlainText(line).pages.single().lines.single()) { it }

    /** What [line] says as a line of the header, however many stand over it. */
    private fun featuresOf(line: Rendered) = LineFeatures.of(listOf(line)).single()

    private fun isLabelled(line: String) = isEmptyLabel(line) || !line.endsWith(':') &&
        (ChordSheetMetadata.metadata(line)?.second?.isNotBlank() == true || ChordSheetMetadata.labelledRow(line, isHeader = true) != null)

    /** Whether [line] is a label with nothing after it, as a template's are, which a value would make a labelled line. */
    private fun isEmptyLabel(line: String) = line.trimEnd().let { it.indexOf(':') == it.lastIndex && ChordSheetMetadata.metadata("$it 1") != null }

    /** Whether [row] is a label with its value on the line [under] it (`Tempo:` over `96.5 bpm`), which a header would part it from. */
    private fun isOverItsValue(row: Rendered?, under: String?) =
        row != null && under != null && isEmptyLabel(row.text) && ChordSheetSiteDetails.isValueOfLastLabel(row.text, under, after = null)

    /** Whether [line] names more after a comma (`Capo 2, Key: G`), which would be lost, since a label is read with one value. */
    private fun isSeveralLabels(line: String) = line.split(',', ';').drop(1).any { ChordSheetMetadata.metadata(it) != null && ChordSheetDetailValues.unlabelled(it) == null }

    /** Whether [line] may be a title or an artist: words, and neither a label, a heading, music, a ChordPro remark, nor an aside in parentheses. */
    private fun isName(line: String) = line.any(Char::isLetter) && line.none { it in "[]{}|" } && !line.startsWith('#') && !(line.startsWith('(') && line.endsWith(')')) && !line.endsWith(':') && !isLabelled(line) &&
        !ChordSheetConverter.isHeading(line) && !ChordSheetConverter.isChordRow(line)

    /** The title and the artist. */
    private const val MAX_NAMES = 2

    /** More labelled lines than any header holds, so that a text of nothing else is not read again from each of them. */
    private const val MAX_LABELS = 20

    /**
     * The labels, lowercase, a sheet prints over a song that no field holds, in the app's languages: its style, its strumming
     * or picking, a note on playing it, a transposition, and where it was found.
     */
    private val remarkLabels = setOf(
        "style", "genre", "stílus", "műfaj", "stil", "gen", "estilo", "género", "genere", "stile", "gênero", "styl", "gatunek", "žánr", "štýl", "žáner",
        "стиль", "жанр", "stijl", "στυλ", "είδος", "סגנון", "ז'אנר", "سبک", "ژانر",
        "strumming", "strum", "strumming pattern", "strum pattern", "suggested strumming", "suggested strumming pattern", "picking", "picking pattern",
        "fingerpicking", "rhythm", "pengetés", "pengetési minta", "ritmus", "ritm", "schlagmuster", "anschlagmuster", "zupfmuster", "rhythmus", "rasgueo",
        "ritmo", "rythme", "rythmique", "pennata", "plettrata", "batida", "levada", "dedilhado", "bicie", "rytm", "rytmus", "бій", "перебір", "ритм",
        "slagpatroon", "ritme", "ρυθμός", "פריטה", "מקצב", "ریتم گیتار",
        "note", "notes", "remark", "comment", "megjegyzés", "notă", "observații", "anmerkung", "hinweis", "notiz", "nota", "notas", "remarque", "remarques",
        "observação", "uwaga", "uwagi", "poznámka", "примітка", "opmerking", "σημείωση", "הערה", "توضیح", "نکته",
        "transpose", "transposed", "source", "link", "url", "http", "https",
    )
}
