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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chordTokens
import com.pandulapeter.campfire.chordpro.convert.ChordSheetConverter.isHeading
import com.pandulapeter.campfire.chordpro.convert.ChordSheetText.headerValue

/**
 * The lines a caller knows to be about the song rather than in it ([Rendered.isDetail]): a page's key, credits, and
 * notes around the song, which its layout sets as a label on one line and its value on the next, and which would
 * otherwise be sung.
 */
internal object ChordSheetDetailLines {

    /** A song's [lines] without the details nothing in it reads, and those [before] and [after] its text. */
    class Settled(val lines: List<Rendered>, private val before: List<ChordSheetDetail>, private val after: List<ChordSheetDetail>) {

        /** The converted [song] with the fields it leaves empty filled from the details, and the others as comments under its header and at its end. */
        fun withNotes(song: String): String {
            if (before.isEmpty() && after.isEmpty() || song.isBlank()) return song
            val filled = ChordSheetDetailFields.Filled(song, before + after)
            val written = filled.song.trimEnd().lines()
            val header = written.takeWhile { line -> headerLine.containsMatchIn(line) }
            // A page names its song once more in its links and tabs, which is no note on it.
            val names = listOf("title", "artist").mapNotNull { name -> header.firstOrNull { it.startsWith("{$name: ") }?.substringAfter(": ")?.let(::wordsOf) }
            fun notes(details: List<ChordSheetDetail>) = details.mapNotNull(filled::noteOf).filter { wordsOf(PageHeading.withoutKind(it)) !in names + setOf(names.flatten().toSet()) }.map(::comment)
            val parts = listOf(header, notes(before), written.drop(header.size).dropWhile(String::isBlank), notes(after))
            return parts.filter { it.isNotEmpty() }.joinToString("\n\n", postfix = "\n") { it.joinToString("\n") }
        }

        private fun wordsOf(text: String) = text.lowercase().split(wordGap).filter { it.isNotEmpty() }.toSet()

        private fun comment(note: String) = "{comment: ${headerValue(note)}}"
    }

    /**
     * The [lines] with each detail label and the value on the detail line after it as one line (`Key` over `Eb major`), and
     * a detail put in other words than a label's as a labelled one ([reworded]). What still nothing reads is a comment, but
     * for a label or a number alone. A chord row or a chord's shape, a heading, and a line under a chord row stay
     * whatever they are marked as. The lines read after the conversion ([ChordSheetDetailFields.taken]) leave blank ones,
     * so that what stood on either side of them does not meet.
     */
    fun settled(lines: List<Rendered>): Settled {
        if (lines.none { it.isDetail }) return Settled(lines, emptyList(), emptyList())
        val joined = joined(withModes(lines))
        val taken = ChordSheetDetailFields.taken(joined)
        val sung = joined.indices.filter { !joined[it].isDetail && joined[it].text.isNotBlank() }
        val before = mutableListOf<ChordSheetDetail>()
        val after = mutableListOf<ChordSheetDetail>()
        var isArtistNamed = joined.any { it.isDetail && isArtist(it.text) }
        val kept = joined.mapIndexedNotNull { index, line ->
            val notes = if (sung.count { it < index } * 2 <= sung.size) before else after
            taken[index]?.let { detail ->
                notes += detail
                return@mapIndexedNotNull written(line, "")
            }
            val isSong = !line.isDetail || line.text.isBlank() || ChordSheetDefinitions.isShape(line.text) || chordTokens(line) != null ||
                isHeading(line.text) || index - 1 !in taken && joined.getOrNull(index - 1)?.let { it.text.isNotBlank() && chordTokens(it) != null } == true
            if (isSong) return@mapIndexedNotNull line
            if (isRead(line.text)) return@mapIndexedNotNull line.also { unreadParts(line.text)?.let { notes += ChordSheetDetail(it) } }
            val reworded = reworded(line.text)?.takeUnless { isArtistNamed && isArtist(it) }
            if (reworded != null) {
                if (isArtist(reworded)) isArtistNamed = true
                return@mapIndexedNotNull written(line, reworded)
            }
            if (!isSilent(line.text)) notes += ChordSheetDetailFields.scanned(line.text.trim())
            null
        }
        return Settled(kept, before, after)
    }

    /** The [lines] with a note's name and the mode on the detail line right under it (`D` over `minor`) as one line. */
    private fun withModes(lines: List<Rendered>): List<Rendered> {
        fun isMode(index: Int): Boolean {
            val mode = lines.getOrNull(index)?.takeIf { it.isDetail } ?: return false
            return lines.getOrNull(index - 1)?.isDetail == true && ChordSheetDetailValues.isKey(note = lines[index - 1].text, mode = mode.text)
        }
        return lines.mapIndexedNotNull { index, line ->
            if (isMode(index)) null else if (isMode(index + 1)) written(line, "${line.text.trim()} ${lines[index + 1].text.trim()}") else line
        }
    }

    private fun joined(lines: List<Rendered>): List<Rendered> {
        val joined = mutableListOf<Rendered>()
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            val at = if (line.isDetail && line.text.isNotBlank()) (index + 1..lines.lastIndex).firstOrNull { lines[it].text.isNotBlank() } ?: lines.size else lines.size
            val value = lines.getOrNull(at)
            val both = if (line.isDetail && value?.isDetail == true) labelled(line.text, value.text) else null
            joined += if (both == null) line else written(line, both)
            index = if (both == null) index + 1 else at + 1
        }
        return joined
    }

    /** [label] and [value] as one line, where the first is a label alone and the second no label itself. */
    private fun labelled(label: String, value: String): String? {
        val name = label.trim().trimEnd(':', ' ')
        if (name.isEmpty() || name.split(' ').size > LABEL_WORDS || ':' in name || isRead(label) || reworded(label) != null || reworded(value) != null || isLabel(value.trim().trimEnd(':', ' ')) || isRead(value)) return null
        val both = "$name: ${value.trim()}"
        // A label with its colon stays with its value in a comment too.
        return both.takeIf { isValue(both, value) && (isRead(it) || reworded(it) != null) || label.trim().endsWith(':') && !isLabel(name) && !value.trim().endsWith(':') }
    }

    /** Whether [value] has the shape its label's field needs: these labels are ordinary words too (`Time`). */
    private fun isValue(labelled: String, value: String) = when (ChordSheetMetadata.metadata(labelled)?.first) {
        "key" -> ChordSheetDetailValues.key(value.trim()) != null
        "time" -> ChordSheetDetailValues.time(value) != null
        "tempo" -> ChordSheetDetailValues.tempo(value) != null
        else -> true
    }

    private fun isLabel(text: String) = text.lowercase() in fields || ChordSheetMetadata.isLabel(text)

    /** Whether a detail nothing reads says nothing either: a label or a number alone, or how every guitar is tuned. */
    private fun isSilent(text: String): Boolean {
        val bare = text.trim().trimEnd(':', ' ')
        return bare.none(Char::isLetter) || bare.equals("bpm", ignoreCase = true) || ':' !in bare && isLabel(bare) || ChordSheetDetailValues.parts(text).all(ChordSheetSiteDetails::isSilent)
    }

    private fun isRead(text: String) = ChordSheetMetadata.metadata(text)?.second?.isNotBlank() == true || ChordSheetMetadata.labelledRow(text, isHeader = true) != null ||
        ChordSheetDetailValues.summary(text, isDetail = true) != null

    /** What a row read only for some of its values says besides them (the album and year beside the tempo). */
    private fun unreadParts(text: String) = if (ChordSheetMetadata.labelledRow(text, isHeader = true) == null && ChordSheetDetailValues.summary(text, isDetail = true) != null) {
        ChordSheetDetailValues.unread(text).filter { it.any(Char::isLetterOrDigit) && !ChordSheetSiteDetails.isSilent(it) }.joinToString(", ").ifEmpty { null }
    } else {
        null
    }

    private fun isArtist(text: String) = ChordSheetMetadata.metadata(text)?.first == "artist"

    /**
     * A detail as a line labelled with a field's own name: under a label too ordinary to be read outside the details
     * (`Text: Dana Levi`), after a gap or a space for its colon (`Original key Em`), or in a sentence crediting a name,
     * which no lowercase letter opens (`As recorded by The Invented Band`). Null for any other line.
     */
    private fun reworded(text: String): String? {
        val line = text.trim().removeSurrounding("(", ")")
        if (line != text.trim() && isRead(line)) return line
        ChordSheetSiteDetails.labelledTuning(line)?.let { return it }
        ChordSheetDetailValues.bareTime(line)?.let { return "Time: $it" }
        if (year.matches(line)) return "$YEAR: $line"
        // The one value a row holds beside the site's own (`כיוון: E A D G B E • סולם: Am`).
        ChordSheetDetailValues.parts(line).let { parts -> parts.singleOrNull { !ChordSheetSiteDetails.isSilent(it) }?.takeIf { parts.size > 1 && isRead(it) } }?.let { return it }
        val label = (if (':' in line) line.substringBefore(':') else gap.find(line)?.let { line.substring(0, it.range.first) } ?: line).trim()
        val value = line.drop(label.length).trim { it.isWhitespace() || it == ':' }
        if (label.length < line.length && value.isNotEmpty()) {
            val field = fields[label.lowercase()] ?: label.takeIf { ':' !in line }
            if (field != null) "$field: $value".takeIf { isRead(it) && isValue(it, value) && (field != YEAR || year.matches(value)) && (field !in names || isName(value)) }?.let { return it }
        }
        openKey.matchEntire(line)?.groupValues?.get(1)?.let(ChordSheetDetailValues::key)?.let { return "Key: $it" }
        return credits.firstNotNullOfOrNull { (sentence, field) ->
            sentence.matchEntire(line)?.groupValues?.get(1)?.trim()?.takeIf(::isName)
                ?.let { "$field: $it" }
        }
    }

    /** Whether [value] may be the names a credit holds, rather than a count, a style, or a heading of two names. */
    internal fun isName(value: String) = value.firstOrNull()?.let { it.isLetter() && !it.isLowerCase() } == true && !dash.containsMatchIn(value) && ':' !in value &&
        value.split(',', '/', '&').all { it.trim().split(' ').size <= NAME_WORDS }

    private fun written(line: Rendered, text: String) = line.copy(text = text, positions = DoubleArray(text.length) { it.toDouble() }, bidi = null)

    private const val LABEL_WORDS = 4
    private const val NAME_WORDS = 6
    private const val ARTIST = "Artist"
    private const val WRITERS = "Written by"
    private const val COMPOSER = "Composer"
    private const val LYRICIST = "Lyricist"
    private const val ALBUM = "Album"
    private const val YEAR = "Year"
    private val names = setOf(WRITERS, COMPOSER, LYRICIST)
    private val gap = Regex("\t|  ")
    private val dash = Regex(" [-–—] ")
    private val wordGap = Regex("[^\\p{L}\\p{M}\\p{N}]+")
    private val year = Regex("(?:1[89]|20)[0-9]{2}")
    private val headerLine = Regex("^\\{(?:title|subtitle|artist|composer|lyricist|album|year|copyright|key|capo|tempo|time|meta|define): ")

    /** The labels of a detail in the app's languages that would be ordinary words outside the details, lowercase. */
    private val fields = mapOf(
        WRITERS to "writer/s|authors|compositores|autores|compositor(es)|auteurs|music/lyrics|lyrics/music|lyrics & music|lyrics and tune|lyrics & tune|δημιουργός|слова і музика|слова та музика|" +
            "музика і слова|στίχοι – μουσική|μουσική/στίχοι|στίχοι/μουσική",
        COMPOSER to "music|musik|musique|musica|música|melodie|melody|melodia|melodía|zene|dallam|muziek|compositora",
        LYRICIST to "words|text|tekst|tekst piosenki|lyrics|lyric|szöveg|testo|texto|paroles|letra|slova",
        ALBUM to "album|albumy|płyta|płyty|альбом|extrait de l'album|άλμπουμ|אלבום|آلبوم",
        YEAR to "anno|anno d'uscita|sortie|rok|rok wydania|año|ano|jahr|évjárat|année|an|рік|έτος|jaar|שנה|سال",
    ).flatMap { (field, labels) -> labels.split('|').map { it to field } }.toMap()

    /** A key right after its label (`Original key Em`, `گام لا مینور`). */
    private val openKey = Regex("^(?:(?:original |song )?key|tonacja|tonart|گام(?: اصلی)?) (.+)$", RegexOption.IGNORE_CASE)

    /** The sentences that credit a name, and the field each fills. */
    private val credits = listOf(
        "(?:as )?(?:(?:originally |first )?(?:recorded|performed|sung) by|by|interprété par|interpretada por|cantada por|gesungen von)" to ARTIST,
        "(?:(?:co-)?written (?:and (?:recorded|performed) )?by|(?:music and lyrics|lyrics and music) by|letra [ye] música d[eo]|composición de:?|נכתב על ידי|شاعر و آهنگساز)" to WRITERS,
        "(?:music by|composed by|musique de|musica di|música de|musik von)" to COMPOSER,
        "(?:words by|lyrics by|paroles de|testo di|letra de|text von)" to LYRICIST,
    ).map { (opening, field) -> Regex("^$opening (.+)$", RegexOption.IGNORE_CASE) to field }
}
