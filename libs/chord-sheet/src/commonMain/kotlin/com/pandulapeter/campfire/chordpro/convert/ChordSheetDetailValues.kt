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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.ascii
import com.pandulapeter.campfire.chordpro.convert.ChordSheetPersianText.folded
import com.pandulapeter.campfire.chordpro.convert.ChordSheetPersianText.isSpaceOrMark
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass
import kotlin.math.roundToInt

/**
 * The values of a song's key, tempo, time signature, and capo in the forms sites write them in besides the bare one: with
 * a remark, in words, with no label at all, or several in a row. [ChordSheetMetadata] asks it for the value behind a label
 * and for a header line whose own shape says what it is.
 */
internal object ChordSheetDetailValues {

    /**
     * The key [value] names, as the file keeps it: a mode in words (`G minor`, `si bémol majeur`), the mode once more in
     * parentheses left out (`Am (minor)`), and the first of a list. Where the parentheses names the key of the shapes played (`Db (com forma
     * de C)`), that is the key, since the chords of the page are those shapes. Null for a value of any other form.
     */
    fun key(value: String): String? {
        ChordSheetPersianKeys.standard(value)?.let { return it }
        val remark = remark.find(value)?.groupValues?.get(1)
        val shapes = remark?.let { shapesKey.matchEntire(it.trim())?.groupValues?.get(1) }?.let(::oneKey)
        // Any other remark says something of the song a file is to keep (`E (capo 2, sounds in F#)`).
        if (remark != null && shapes == null && remark.trim().lowercase().let { it !in minors && it !in majors }) return null
        val names = value.replace(remarks, " ").split(keyList).map { it.trim(::isSpaceOrMark) }.filter { it.isNotEmpty() }
        if (names.isEmpty()) return null
        val keys = names.map { oneKey(it) ?: return null }
        return shapes ?: keys.first()
    }

    private fun oneKey(text: String): String? {
        val name = ascii(text.trim())
        val match = keyWithMode.matchEntire(name) ?: return name.takeIf { bareKey.matches(it) }
        val (note, sign, mode) = match.destructured
        if (note.length == 1 && note.single().isLowerCase() && mode.isEmpty()) return null
        val letter = latinNotes[note.lowercase()] ?: note.uppercase()
        return letter + when (sign.lowercase()) { "" -> ""; "#", in sharps -> "#"; else -> "b" } + if (mode.lowercase() in minors) "m" else ""
    }

    /** The whole beats a minute [value] opens with, a decimal rounded; null where it is no tempo a metronome counts. */
    fun tempo(value: String): String? =
        tempo.find(folded(value))?.groupValues?.get(1)?.replace(',', '.')?.toDouble()?.roundToInt()?.takeIf { it in TEMPOS }?.toString()

    /** The time signature [value] opens with, whatever remark follows it (`6/8 slow`); null for none. */
    fun time(value: String): String? = meter.find(folded(value.trim(::isSpaceOrMark)))?.value

    /**
     * What a line of a song's header with no label is the value of: a time signature alone, a tempo with its unit or its
     * note (`96.5 bpm`, `Slowly Q=72`, `= 130` from [SLOW] up), or a capo in other words than `Capo 2` ([capo]).
     */
    fun unlabelled(text: String): Pair<String, String>? {
        val line = folded(text.trim(::isSpaceOrMark))
        (bareTempo.matchEntire(line) ?: notedTempo.matchEntire(line))?.let { return tempo(it.groupValues[1])?.let { beats -> "tempo" to beats } }
        // The note's sign lost on copy leaves the number alone, which a chart of something else has too where it is small.
        bareCount.matchEntire(line)?.let { return tempo(it.groupValues[1])?.takeIf { beats -> beats.toInt() >= SLOW }?.let { beats -> "tempo" to beats } }
        return capo(line)?.let { "capo" to it }
    }

    /** The time signature a line holds alone (`6/8`), which only a line known to hold a detail does: elsewhere it may count the page. */
    fun bareTime(text: String): String? = folded(text.trim(::isSpaceOrMark)).takeIf(bareMeter::matches)

    /**
     * The fret of a short line naming a capo anywhere in it and one number, after it (`Capo kell az 1. bundra!`,
     * `Standard tuning, capo on 4th`, `(Capo 5)`): a number before it, or a second one, counts something else.
     */
    private fun capo(line: String): String? {
        if (line.split(' ').count { it.isNotEmpty() } > CAPO_WORDS) return null
        val word = capoWord.find(line) ?: return null
        // A digit on a letter is a chord's (`the C9 shape`).
        val fret = number.find(line, word.range.last + 1)?.takeIf { !line[it.range.first - 1].isLetter() && line[it.range.first - 1] !in "#♯♭" }
            ?.value?.toIntOrNull()?.takeIf { it in FRETS } ?: return null
        return fret.toString().takeIf { number.findAllInOnePass(line).count() == 1 && capoWord.find(line, word.range.last + 1) == null && negation.find(line.substring(0, word.range.last + 1)) == null }
    }

    /**
     * The values of a header line that holds several with something between them, `Niveau facile · la mineur · capo 3 ·
     * 106 bpm, 3/4` or `The Invented Band, An Album, 1984, 4/4, Mineur, Mi, 83bpm`; null where fewer than two of its parts
     * have a value's shape. A part of no such shape may be the song's title, so only on a line known to hold details
     * ([isDetail]) is it left out with the line as the site's own word about the page. A bare note's letter is no such value, since a row of them lists chords.
     */
    fun summary(text: String, isDetail: Boolean): List<Pair<String, String>>? {
        val parts = parts(text)
        if (parts.size !in 2..MAX_PARTS) return null
        val values = parts.mapNotNull(::valueOf)
        if (!isDetail && values.size < parts.size) return null
        if (isDetail) return parts.filterNot(::isBareKey).mapNotNull(::valueOf).distinctBy { it.first }.takeIf { values.size >= 2 && it.isNotEmpty() }
        // A database's row names the note and its mode apart, in either order.
        val mode = parts.singleOrNull(::isMode)
        val note = parts.singleOrNull(::isNote)
        val key = if (mode != null && note != null && values.none { it.first == "key" }) oneKey("$note $mode")?.let { "key" to it } else null
        return (values + listOfNotNull(key)).distinctBy { it.first }.takeIf { it.size >= 2 }
    }

    /** The parts of a [summary] row that say none of its values, as written. */
    fun unread(text: String): List<String> {
        val parts = parts(text)
        return parts.filter { part -> valueOf(part) == null || isBareKey(part) }
    }

    /** What a row of details holds between its separators. */
    fun parts(text: String) = folded(text.trim()).split(rowGap).flatMap { it.split(", ", ",") }.map { it.trim(::isSpaceOrMark) }.filter { it.isNotEmpty() }

    private fun valueOf(part: String): Pair<String, String>? = unlabelled(part) ?: bareTime(part)?.let { "time" to it }
        ?: ChordSheetMetadata.metadata(part)?.takeIf { (it.second.isNotBlank() || it.first == "album") && ':' in part || it.first == ChordSheetMetadata.NO_CAPO }
            ?.takeIf { (name, value) -> name != "key" || isKey(value) }
        ?: keyWithMode.matchEntire(ascii(part))?.takeIf { it.groupValues[3].isNotEmpty() }?.let { oneKey(part) }?.let { "key" to it }

    /** A key a site's row names with no label is the one a recording sounds in, whatever capo stands beside it and whatever chords stand under it. */
    private fun isBareKey(part: String) = ':' !in part && valueOf(part)?.first == "key"

    /** Whether a key's label is followed by one (not `Key: Original`). */
    private fun isKey(value: String) = oneKey(value) != null || ChordSheetChordWords.isChordOrLatinName(ascii(value))

    private fun isMode(part: String) = part.lowercase().let { it in minors || it in majors }

    private fun isNote(part: String) = oneKey(part) != null && part.lowercase() !in minors

    private val TEMPOS = 20..300
    private const val SLOW = 40
    private val FRETS = 1..12
    private const val CAPO_WORDS = 8
    private const val MAX_PARTS = 10

    private val latinNotes = mapOf("do" to "C", "re" to "D", "ré" to "D", "mi" to "E", "fa" to "F", "sol" to "G", "la" to "A", "si" to "B")
    private val sharps = setOf("dièse", "diese", "diesis", "sostenido", "sustenido", "sharp", "diez", "дієз")
    private val flats = setOf("bémol", "bemol", "bemolle", "flat", "бемоль")
    private val minors = setOf(
        "m", "minor", "min", "moll", "mol", "mineur", "menor", "minore", "minoră", "mollová", "мінор", "минор", "μινόρε", "ελάσσονα", "מינור",
    )
    private val majors = setOf("major", "maj", "dur", "dúr", "majeur", "mayor", "maior", "maggiore", "majoră", "durová", "мажор", "ματζόρε", "μείζονα", "מז'ור", "מז׳ור")

    private val keyWithMode = Regex(
        "^([A-H]|do|ré|re|mi|fa|sol|la|si)(?:[ -]?(#|b(?!e)|" + (sharps + flats).joinToString("|") + "))?" +
            "(?:[ -]?(" + (minors + majors).sortedByDescending { it.length }.joinToString("|") + "))?$",
        RegexOption.IGNORE_CASE,
    )
    private val bareKey = Regex("^[A-H][#b]?m?$")
    private val keyList = Regex(" ?[,;/] ?| or ")
    private val remark = Regex("\\(([^()]*)\\)")
    private val remarks = Regex("\\([^()]*\\)")

    /** `com forma de C`, `in the shape of C`, `forme de Do`: the words for a chord's shape, then its key. */
    private val shapesKey = Regex("^(?:\\p{L}+ ){0,3}(?:shapes?|formas?|formes?|forma|formy|griffe?) (?:(?:of|de|di|do|da|w) )?([\\p{L}#♯♭]+)$", RegexOption.IGNORE_CASE)
    private val tempo = Regex("^[~≈]?\\s*([0-9]{1,3}(?:[.,][0-9]+)?)(?![0-9])")
    private val meter = Regex("^[0-9]{1,2}/(?:16|2|4|8)(?![0-9/])")
    private val bareMeter = Regex("^(?:[2-9]|1[0-9])/(?:16|2|4|8)$")
    private val bareTempo = Regex("^[~≈]?\\s*([0-9]{2,3}(?:[.,][0-9]+)?)\\s*BPM$", RegexOption.IGNORE_CASE)
    private val notedTempo = Regex("^(?:\\p{L}+(?: \\p{L}+)?\\s+)?(?:[Qq♩♪]\\.?|BPM|Tempo)\\s*=\\s*([0-9]{2,3}(?:[.,][0-9]+)?)$", RegexOption.IGNORE_CASE)
    private val bareCount = Regex("^=\\s*([0-9]{2,3}(?:[.,][0-9]+)?)$")
    private val number = Regex("[0-9]+")

    /** A capo's name inside a line, its ending a case's or a compound's (`capóval`, `kapodastr`). */
    private val capoWord = Regex(
        "(?:^|[^\\p{L}])(?:capo|capó|kapo|kápo|cejill[ao]|capotraste|capotasto|capodastro|capodastre|capodastru|kapodaster|kapodastr|קאפו|کاپو|каподастр|καπό)\\p{L}{0,3}(?!\\p{L})",
        RegexOption.IGNORE_CASE,
    )
    private val negation = Regex("(?:^|[^\\p{L}])(?:no|without|da|sin|senza|nincs|sem|ohne|kein|sans|fără|bez|zonder|geen|без|χωρίς|ללא)[^\\p{L}]", RegexOption.IGNORE_CASE)
    private val rowGap = Regex("\\s[·•|/]\\s|•")
}
