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

import com.pandulapeter.campfire.chordpro.chords.ChordProChordNames
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isChordOrLatinName
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isPositioned
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChordName

/** A song's own way of writing chord names. */
internal fun interface ChordSheetSpelling {

    /** [word] written the usual way, or null where it is no name of this spelling, or is one already written so. */
    fun nameOf(word: String): String?

    /** Whether a song or its book is known to write its names so, rather than being asked whether it does: only then are names run together read. */
    val isShown: Boolean get() = false
}

/** A spelling its song or book shows, which gives a word its name by [name]. */
private class ShownSpelling(private val name: (String) -> String?) : ChordSheetSpelling {
    override val isShown = true

    override fun nameOf(word: String) = name(word)
}

/**
 * Which way a song writes its chord names where it is one the rest of the converter does not read: accidentals spelled
 * out (`cis`, `Fis7`, `As`, `Esz`), or Latin names in small letters (`lam`, `fa#m`, `mi`). Both are also words, so a song
 * is one of them only by its whole rows, and only then is a name of it read anywhere.
 */
internal object ChordSheetSpellings {
    /**
     * The spelling of the song of [lines]. [isBareMinor] is whether its book writes a minor chord as a bare Latin name in
     * small letters, for a song whose few names do not say so themselves.
     */
    fun of(lines: List<Rendered>, isBareMinor: Boolean = false): ChordSheetSpelling? {
        val texts = lines.filter(ChordSheetLooseRows::isReadable)
        return germanOf(texts) ?: latinOf(texts, isBareMinor)
    }

    /** Reads what [of] asks each of [lines] first, which the line keeps, so that a whole book can be asked at once. */
    fun prepare(lines: List<Rendered>) = lines.filter(ChordSheetLooseRows::isReadable).forEach { it.spelledRow }

    /**
     * Accidentals spelled out, one row proving it by a name that is no word (`cis`), two where every one may be (`As`,
     * `Es`), beside a chord written with its letter alone. A name in small letters is a minor chord. Such a song's `B` is
     * the German one, a B flat, where it spells flats only and writes neither the `H` that would say so nor a `Bb`.
     */
    private fun germanOf(lines: List<Rendered>): ChordSheetSpelling? {
        val names = lines.mapNotNull { it.spelledRow }
        val spelled = names.filter { row -> row.any { it.first != null } }
        val isProven = spelled.any { row -> row.any { (written, _) -> written != null && spelledRoot(written) !in wordLike } } ||
            spelled.size > 1 && spelled.any { row -> row.any { (written, name) -> written == null && name.first().isUpperCase() } }
        if (!isProven) return null
        val roots = names.flatten()
        val isFlatB = roots.none { (written, name) -> written != null && name.getOrNull(1) == '#' || name.first() in "Hh" || name.startsWith("Bb") }
        return ShownSpelling { word ->
            val name = spelledOut(word) ?: majorSeventh(word) ?: word
            (if (isFlatB && rowChord(name)) withFlatB(name) else name).takeIf { it != word }
        }
    }

    /** [name] with the `B` it is built on a B flat, and so its bass ([ChordSheetFlatB.isFlatBass]); a small one is a minor chord. */
    private fun withFlatB(name: String): String {
        val flat = if (ChordSheetFlatB.isFlatBass(name)) name + "b" else name
        return when {
            flat.startsWith("Bb") || flat.first() !in "Bb" -> flat
            flat.first() == 'B' -> "Bb" + flat.drop(1)
            else -> minor("Bb", flat.drop(1))
        }
    }

    /** [word] with the accidentals its root and its bass spell out written as signs, or null where neither does. */
    private fun spelledOut(word: String): String? {
        val slash = word.lastIndexOf('/')
        val bass = if (slash > 0) noteOf(word.substring(slash + 1))?.takeIf { it.second.isEmpty() }?.first else null
        val name = if (bass == null) word else word.substring(0, slash)
        val root = noteOf(name)
        if (root == null && bass == null) return null
        val chord = when {
            root == null && name.first() in 'a'..'h' -> (if (name.getOrNull(1)?.let { it in "#b" } == true) 2 else 1).let { note -> minor(name.take(note).replaceFirstChar(Char::uppercaseChar), name.drop(note)) }
            root == null -> name
            word.first().isUpperCase() -> root.first + root.second
            else -> minor(root.first, root.second)
        }
        return (chord + if (bass == null) "" else "/$bass").let { majorSeventh(it) ?: it }.takeIf(::isChordOrLatinName)
    }

    /** The note [name] opens with, its accidental a sign, and what is left of it; null where it spells none out. */
    private fun noteOf(name: String): Pair<String, String>? {
        if (name.length < 2 || name[1] !in "eis") return null
        val match = spelledNote.find(name) ?: return null
        val (letter, ending) = match.destructured
        val note = letter.uppercase()
        // `Es` and `As` drop the vowel the others keep, and `bis` and `his` are words a sheet prints and no chord.
        val isSpelling = when (ending) {
            "is", "isz" -> note !in "BH"
            "s", "sz" -> note in "AE"
            else -> note !in "AE"
        }
        return if (isSpelling) note.replace('H', 'B') + (if (ending.startsWith("is")) "#" else "b") to name.substring(match.value.length) else null
    }

    private fun spelledRoot(name: String) = spelledNote.find(name)?.value?.lowercase()

    private fun minor(note: String, rest: String) =
        if (rest.startsWith('m') && !rest.startsWith("ma") || rest.startsWith("dim") || rest.startsWith("sus")) note + rest else note + "m" + rest

    /**
     * Latin names in small letters, shown by two rows of two different names or more, holding more than bare notes or set
     * apart the way chords are, in a song with no row of chords named by letters: beside one, a line of note names is the
     * melody. A bare name in small letters is a minor chord where the song writes its major ones in capitals and never
     * marks a minor any other way on those, else a major one. A flat in a name in capitals may be one too (`SIB`).
     */
    private fun latinOf(lines: List<Rendered>, isBareMinorInBook: Boolean): ChordSheetSpelling? {
        if (hasLetterRows(lines)) return null
        val rows = lines.mapNotNull { it.smallLatinRow }
        val names = rows.flatten().map { it.text }
        val isSmall = rows.count { row ->
            // One syllable sung over and over (`La la la`) is no row, whatever chords stand among it.
            row.any { smallLatin(it.text, isBareMinor = false) != null } &&
                row.map { capitalized(it.text) }.filter { ChordProChordNames.latinNoteLength(it) != null }.distinct().size > 1 &&
                (isPositioned(row) || row.any { ChordProChordNames.latinNoteLength(capitalized(it.text)) != it.text.length })
        } > 1
        val capitals = names.filter { it.first().isUpperCase() }
        // A row's first name may owe its capital to the keyboard, one in capitals throughout does not; beside a few of
        // those a song that marks its small minors (`lam`) means the others for major.
        val areCapitalsMeant = capitals.size * 3 >= names.size && rows.any { row -> row.drop(1).any { it.text.first().isUpperCase() } } ||
            names.none { it.first().isLowerCase() && markedMinor.containsMatchIn(capitalized(it)) } && capitals.filter { it.getOrNull(1)?.isUpperCase() == true }.distinct().size > 1
        val hasMeantCapital = capitals.any { it.getOrNull(1)?.isUpperCase() == true } || rows.any { row -> row.drop(1).any { it.text.first().isUpperCase() } }
        val isBareMinor = areCapitalsMeant && capitals.none { markedMinor.containsMatchIn(it) } ||
            isBareMinorInBook && names.none { markedMinor.containsMatchIn(capitalized(it)) } && (hasMeantCapital || names.none(rarelyMinor::matches))
        // Beside a name nothing is odd about, since a line of `LAB` alone is a word.
        val hasFlatInCapitals = rows.any { row -> row.any { flatInCapitals(it.text) != null } && row.any { ChordProChordNames.latinExpanded(it.text) != null } }
        if (!isSmall && !hasFlatInCapitals && names.none { majorSeventh(it) != null && ChordProChordNames.latinExpanded(it) != null }) return null
        return latin(isSmall, isBareMinor)
    }

    /** The names of [text] with the accidentals they spell out as signs, each with the word that spells one, where it is a row of two or more. */
    fun spelledRow(text: String) = ChordSheetLooseRows.read(text, spelling = ::spelledOut)?.takeIf { it.chords > 1 }
        ?.let { row -> row.words.filter { rowChord(it.text) }.map { word -> text.substring(word.index, word.end).takeIf { spelledOut(it) != null } to word.text } }

    /** The words of [text] that are Latin names once their small letters or a flat in capitals are read, as written, where it is a row of two or more. */
    fun smallLatinRow(text: String) = ChordSheetLooseRows.read(text) { word -> smallLatin(word, isBareMinor = false) ?: flatInCapitals(word) }?.takeIf { it.chords > 1 }
        ?.let { row -> row.words.filter { rowChord(it.text) }.map { it.copy(text = text.substring(it.index, it.end)) } }

    private fun latin(isSmall: Boolean, isBareMinor: Boolean): ChordSheetSpelling = ShownSpelling { word ->
        val signed = withSignMoved(word)
        val name = if (isSmall) smallLatin(signed, isBareMinor) else null
        majorSeventh(name ?: signed)?.takeIf { ChordProChordNames.latinExpanded(it) != null } ?: name ?: flatInCapitals(signed) ?: signed.takeIf { it != word }
    }

    /** Latin names in small letters as a book whose songs show them writes them, a bare one a minor chord where [isBareMinor]. */
    fun smallLatin(isBareMinor: Boolean): ChordSheetSpelling = latin(isSmall = true, isBareMinor)

    /** Whether [spelling] reads Latin names in small letters. */
    fun isSmallLatin(spelling: ChordSheetSpelling?) = spelling?.nameOf("lam") != null

    /** Whether [spelling] reads accidentals spelled out. */
    fun isGerman(spelling: ChordSheetSpelling?) = spelling?.nameOf("cis") != null

    /** Whether any of [lines] is a row of chords named by letters. */
    fun hasLetterRows(lines: List<Rendered>) = lines.any { line ->
        line.row?.tokens.orEmpty().count { rowChord(it.text) && ChordProChordNames.latinExpanded(rowChordName(it.text)) == null } > 1
    }

    /** [word] with the sharp or flat some type at a Latin name's end (`fam#`, `SOL7#`) put behind its root, where it belongs. */
    private fun withSignMoved(word: String) = word.takeIf { it.any { character -> character in "#bB" } }?.let(trailingSign::matchEntire)?.destructured?.let { (root, quality, sign, bass) -> root + sign + quality + bass } ?: word

    private fun smallLatin(word: String, isBareMinor: Boolean): String? {
        if (word.firstOrNull()?.isLowerCase() != true || ChordProChordNames.latinExpanded(word, isLowercaseRead = true) == null) return null
        val name = capitalized(word)
        val length = (ChordProChordNames.latinNoteLength(name) ?: return null).let { if (name.getOrNull(it)?.let { sign -> sign in "#b" } == true) it + 1 else it }
        return if (isBareMinor && name.getOrNull(length)?.let { it.isDigit() || it == '/' } != false) name.substring(0, length) + "m" + name.substring(length) else name
    }

    /** [word] with the flat of its Latin root in the capital the rest of it is typed in (`SIB`, `MIB7`) written as a sign, or null where it has none. */
    private fun flatInCapitals(word: String): String? =
        word.takeIf { it.indexOf('B', startIndex = 2) >= 0 }?.let(capitalFlat::matchEntire)?.destructured?.let { (root, rest) -> root + "b" + rest }?.takeIf { ChordProChordNames.latinExpanded(it) != null }

    private fun capitalized(word: String) = word.replaceFirstChar { it.uppercaseChar() }

    /** [name] with the `7+` its songbooks write for a major seventh (`DO7+`, `A7+/E`) spelled as one, or null where it has none. */
    private fun majorSeventh(name: String): String? = name.takeIf { "7+" in it }?.replace(raisedSeventh, "maj7")?.takeIf { it != name && isChordOrLatinName(it) }

    /** What an accidental is spelled out as behind its note, in German and in Hungarian, the longer of two first. */
    const val SPELLED_SIGNS = "isz|is|esz|es|sz|s"
    private val spelledNote = Regex("^([A-Ha-h])($SPELLED_SIGNS)")
    private val raisedSeventh = Regex("7\\+(?=/|$)")
    private val capitalFlat = Regex("(SOL|DO|RE|MI|FA|LA|SI)B(.*)")
    private val trailingSign = Regex("(sol|do|re|mi|fa|la|si)(m7?|7)([#b])(/.*)?", RegexOption.IGNORE_CASE)
    private val markedMinor = Regex("^(?:SOL|DO|RE|MI|FA|LA|SI|[SDRMFL][oeiaóéá]l?)[#b]?(?:-|m(?!a))")

    /** The notes few songs have a minor chord on: small ones in a song without any capitals are its major chords. */
    private val rarelyMinor = Regex("(?:do|fa|sol)\\d*")

    /** Every way a song may write its names at once, for a row that something other than its names shows to be one. */
    val any = ChordSheetSpelling { word -> spelledOut(word) ?: majorSeventh(word) ?: smallLatin(word, isBareMinor = false) ?: flatInCapitals(word) }

    /** Whether [text] is a row of chords in any spelling. */
    fun isRow(text: String) = ChordSheetConverter.isChordRow(text) || ChordSheetLooseRows.read(text, spelling = any)?.let { it.chords > 0 } == true

    /** Whether [text] is a row of two different chords or more in any spelling. */
    fun isRowOfSeveral(text: String) = ChordSheetLooseRows.read(text, spelling = any)?.words?.filter { rowChord(it.text) }?.distinctBy { it.text }.orEmpty().size > 1

    /**
     * [spelling] with every `B` a B flat, as a song writes it whose B natural is an `H` ([ChordSheetFlatB]). A bass stays as
     * written but under a chord holding the flat note: a song leading down to one (`C  C/B  Am`) means the natural one.
     */
    fun withFlatB(spelling: ChordSheetSpelling?): ChordSheetSpelling {
        val nameOf = { word: String ->
            val name = spelling?.nameOf(word) ?: word
            (if (rowChord(name)) withFlatB(name) else name).takeIf { it != word }
        }
        return if (spelling?.isShown == true) ShownSpelling(nameOf) else ChordSheetSpelling(nameOf)
    }

    fun isWordLike(name: String) = name.lowercase() in wordLike

    /** The spelled notes that are words too, so that a lone row of them proves nothing. */
    private val wordLike = setOf("as", "es", "des", "ces", "ges", "bes", "hes", "fes", "eis")
}
