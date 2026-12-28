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
     * The key [value] names, as the file keeps it: a mode in words (`G minor`, `si bémol majeur`), the mode or the key once
     * more in parentheses left out (`Am (minor)`, `Cm (C minor)`), and the first of a list. Where the parentheses names the
     * key of the shapes played (`Db (com forma de C)`), that is the key, since the chords of the page are those shapes. Null
     * for a value of any other form.
     */
    fun key(value: String): String? {
        ChordSheetPersianKeys.standard(value)?.let { return it }
        val remark = remark.find(value)?.groupValues?.get(1)
        val shapes = remark?.let { shapesKey.matchEntire(it.trim())?.groupValues?.get(1) }?.let(::oneKey)
        val again = remark?.let { ChordSheetPersianKeys.standard(it) ?: oneKey(it) }
        // Any other remark says something of the song a file is to keep (`E (capo 2, sounds in F#)`, `Cm (C)`).
        if (remark != null && shapes == null && again == null && remark.trim().lowercase().let { it !in minors && it !in majors }) return null
        val names = value.replace(remarks, " ").split(keyList).map { it.trim(::isSpaceOrMark) }.filter { it.isNotEmpty() }
        if (names.isEmpty()) return null
        val key = names.map { oneKey(it) ?: return null }.first()
        return if (again != null && again != key) null else shapes ?: key
    }

    private fun oneKey(text: String): String? {
        val name = ascii(text.trim())
        val match = keyWithMode.matchEntire(name) ?: return name.takeIf { bareKey.matches(it) }
        val (note, sign, mode) = match.destructured
        if (note.length == 1 && note.single().isLowerCase() && mode.isEmpty()) return null
        val letter = latinNotes[note.lowercase()] ?: note.uppercase()
        return letter + when (sign.lowercase()) { "" -> ""; "#", in sharps -> "#"; else -> "b" } + if (mode.lowercase() in minors) "m" else ""
    }

    /**
     * The key a line holds alone: a letter's chord, or a note with its mode, which may be one a file has no key for
     * (`G mixolydian`, [isModal]) and is major or minor by its third. Null for any other line.
     */
    fun loneKey(text: String): String? {
        val name = ascii(text.trim())
        modalKey.matchEntire(name)?.destructured?.let { (note, mode) -> return note.replaceFirstChar(Char::uppercaseChar) + if (mode.lowercase() in minorModes) "m" else "" }
        return if (bareKey.matches(name) || keyWithMode.matchEntire(name)?.groupValues?.get(3).orEmpty().isNotEmpty()) oneKey(name) else null
    }

    /** The [value] of the field [name] as the file keeps it, null for a key, a time signature, or a tempo of any other form. */
    fun kept(name: String?, value: String): String? = when (name) {
        "key" -> key(value.trim())
        "time" -> time(value)
        "tempo" -> tempo(value)
        else -> value
    }

    /** Whether [text] is a [loneKey] in a mode besides major and minor. */
    fun isModal(text: String) = modalKey.matches(ascii(text.trim()))

    /** Whether [note], a letter alone, and [mode] are a key set on two lines. */
    fun isKey(note: String, mode: String) = noteLetter.matches(ascii(note.trim())) && mode.trim().lowercase().let { it in minors || it in majors || it in minorModes || it in majorModes }

    /** The whole beats a minute [value] opens with, a decimal rounded; null where it is no tempo a metronome counts. */
    fun tempo(value: String): String? =
        tempo.find(folded(value))?.groupValues?.get(1)?.replace(',', '.')?.toDouble()?.roundToInt()?.takeIf { it in TEMPOS }?.toString()

    /** The time signature [value] opens with, whatever remark follows it (`6/8 slow`); null for none. */
    fun time(value: String): String? = meter.find(folded(value.trim(::isSpaceOrMark)))?.value

    /**
     * What a line of a song's header with no label is the value of: a time signature alone, a tempo with its unit or its
     * note (`96.5 bpm`, `Slowly Q=72`, `= 130` from [SLOW] up), or a capo in other words than `Capo 2` ([saidCapo]).
     */
    fun unlabelled(text: String): Pair<String, String>? {
        val line = folded(text.trim(::isSpaceOrMark))
        if (line.none { it in '0'..'9' }) return null
        (bareTempo.matchEntire(line) ?: notedTempo.matchEntire(line))?.let { return tempo(it.groupValues[1])?.let { beats -> "tempo" to beats } }
        // The note's sign lost on copy leaves the number alone, which a chart of something else has too where it is small.
        bareCount.matchEntire(line)?.let { return tempo(it.groupValues[1])?.takeIf { beats -> beats.toInt() >= SLOW }?.let { beats -> "tempo" to beats } }
        // In a line of the header, not known to be a detail, a second number may count something else.
        return saidCapo(line)?.takeIf { wordsIn(line) <= CAPO_WORDS && number.findAllInOnePass(line).count() == 1 }?.let { "capo" to it }
    }

    /** The time signature a line holds alone (`6/8`), which only a line known to hold a detail does: elsewhere it may count the page. */
    fun bareTime(text: String): String? = folded(text.trim(::isSpaceOrMark)).takeIf(bareMeter::matches)

    /**
     * The fret a line says its capo is on, in any words (`Capo kell az 1. bundra!`, `played capoed at the 7th fret`): the
     * number after the capo's name, few words from it unless the whole line is short. Null where a second number offers
     * another fret (`2 or 4`), the number is a chord's (`the C9 shape`), or the line says there is none.
     */
    fun saidCapo(text: String): String? {
        val line = folded(text)
        val word = capoWord.find(line) ?: return null
        if (capoWord.find(line, word.range.last + 1) != null || negation.find(line.substring(0, word.range.last + 1)) != null) return null
        val after = line.substring(word.range.last + 1)
        val said = fretAfterCapo.find(after) ?: return null
        val (between, fret) = said.destructured
        val isFar = wordsIn(between) > CAPO_DISTANCE && wordsIn(line) > CAPO_WORDS
        return fret.toInt().takeIf { it in FRETS && !isFar && !otherFret.containsMatchIn(after.substring(said.range.last + 1)) }?.toString()
    }

    /**
     * Whether a line that says a capo ([saidCapo]) is as likely a sentence with the word in it: other words lead to its
     * number, more follow, and none of them is a fret (`capo green on river 3 stone`).
     */
    fun isCapoSentence(text: String): Boolean {
        val line = folded(text)
        val said = capoWord.find(line)?.let { fretAfterCapo.find(line.substring(it.range.last + 1)) } ?: return false
        val lead = said.groupValues[1].trim(::isSpaceOrMark)
        return "$lead ".replace(ChordSheetMetadata.capoPreposition, "").any(Char::isLetter) && !fretWord.containsMatchIn(line) &&
            wordsIn(line.substring(line.indexOf(said.value) + said.value.length).dropWhile { !it.isWhitespace() }) > 0
    }

    private fun wordsIn(text: String) = text.split(' ').count { it.isNotEmpty() }

    /**
     * The one time signature a line names among other words, set apart from them (`Polka, 2/4`) or behind a word for it
     * (`Timing 6/8`, `Waltz in 3/4`): behind any other word it may be a page's number or a date. Null for none or several.
     */
    fun saidTime(text: String): String? {
        val line = folded(text)
        return saidMeter.findAllInOnePass(line).map { it.value }.distinct().singleOrNull()?.takeIf { meterApart.containsMatchIn(line) }
    }

    /** The first tempo a line names among other words, by its unit or the word before it (`Style: 4/4 Tempo 102`). */
    fun saidTempo(text: String): String? = saidTempo.find(folded(text))?.let { it.groupValues[1] + it.groupValues[2] }?.let { tempo(it) }

    /**
     * Whether [text], a header line read for its capo, says it behind other words. A book prints the capo so behind a title
     * (`The Mill capo 2`), and a page a remark on it (`Standard tuning, capo 2`), so only the line's type tells which it is.
     */
    fun saysCapoBehindWords(text: String) = capoWord.find(folded(text))?.let { word -> text.substring(0, word.range.first).any(Char::isLetter) } == true

    /** Whether [text] names a capo at all, in any words. */
    fun namesCapo(text: String) = capoWord.containsMatchIn(folded(text))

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
    private const val CAPO_DISTANCE = 3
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
    private val noteLetter = Regex("^[A-H][#b]?$")
    private val minorModes = setOf("dorian", "phrygian", "aeolian", "locrian")
    private val majorModes = setOf("ionian", "lydian", "mixolydian")
    private val modalKey = Regex("^([A-H][#b]?) (${(minorModes + majorModes).joinToString("|")})$", RegexOption.IGNORE_CASE)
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
    private val fretAfterCapo = Regex("^((?:[^0-9#♯♭]*(?!\\p{L})[^0-9#♯♭])?)([0-9]{1,2})(?![0-9])")
    private val otherFret = Regex("^\\p{L}{0,3}[^\\p{Nd}\\p{L}]*(?:\\p{L}{1,4}[^\\p{Nd}\\p{L}]+)?[0-9]")
    private val fretWord = Regex("(?<!\\p{L})${ChordSheetSiteDetails.CAPO_UNIT}", RegexOption.IGNORE_CASE)
    private val saidMeter = Regex("(?<![0-9/.,])(?:[2-9]|1[0-9])/(?:16|2|4|8)(?![0-9/])")
    private val meterApart = Regex("(?:^|[,;:·|(]|(?<!\\p{L})(?:timing|meter|rhythm|in))\\s*${saidMeter.pattern}", RegexOption.IGNORE_CASE)
    private val saidTempo = Regex("(?<![0-9])([0-9]{2,3})\\s*bpm|(?<!\\p{L})tempo[^\\p{Nd}\\p{L}]{1,4}([0-9]{2,3})(?![0-9])", RegexOption.IGNORE_CASE)

    /** A capo's name inside a line, its ending a case's or a compound's (`capóval`, `kapodastr`). */
    private val capoWord = Regex(
        "(?:^|[^\\p{L}])(?:${ChordSheetMetadata.anyOf(ChordSheetMetadata.capoLabels)}|capó|kápo|cejillo|capodastro)\\p{L}{0,3}(?!\\p{L})",
        RegexOption.IGNORE_CASE,
    )
    private val negation = Regex("(?:^|[^\\p{L}])(?:no|without|da|sin|senza|nincs|sem|ohne|kein|sans|fără|bez|zonder|geen|без|χωρίς|ללא)[^\\p{L}]", RegexOption.IGNORE_CASE)
    private val rowGap = Regex("\\s[·•|/]\\s|•")
}
