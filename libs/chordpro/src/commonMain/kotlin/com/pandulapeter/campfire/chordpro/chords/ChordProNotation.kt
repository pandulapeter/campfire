/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.chords

import com.pandulapeter.campfire.chordpro.voicings.ChordProDefinitions
import com.pandulapeter.campfire.chordpro.tabs.ChordProStaffNames
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabTransposer
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.syntax.ChordProChordRewriter
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProKeyNames
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProMetaItems
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * Converts chords between [ChordNotation.STANDARD], which every file is stored in and the model works in, and the
 * notation a reader prefers. It runs at the two boundaries between the two and nowhere else: on the way to the screen
 * ([toNotation] for a parsed song), and in and out of the editor's field ([convertText]), whose text is shown in the
 * reader's notation and written back in the standard one.
 *
 * German notation writes the note the standard notation calls `B` as `H`, and the note it calls `Bb` as `B`, while the
 * other six letters, the `#` and `b` signs, the quality and the extensions stay as they are, the bass note after `/`
 * rewritten by the same rule as the root. The classical German names spell every accidental out (`Cis`, `Es`, `Ais`),
 * but chord charts in those countries stop at the two letters, and so does this. Latin notation names the seven notes
 * `Do Re Mi Fa Sol La Si` and keeps everything else, and since no Latin name is a standard one, a Latin chord is read
 * as the chord it names wherever it stands, whatever notation the text is said to be in ([read]).
 *
 * The numberings ([ChordNotation.isNumbering]) count the chords from the song's key, or from the key its chords suggest
 * where it names none, which only a parsed song has: a song is shown in them by [toNotation], and a text is never
 * converted into them, nor read as written in them.
 *
 * The lowercase minors of Central European charts (`a` for `Am`, `h` for `Hm`) are a spelling of their own rather than
 * a notation: they are read as the minor chord they stand for in every one, and a conversion keeps them lowercase where
 * the notation has a lowercase spelling, which the Latin one does not.
 */
public object ChordProNotation {

    /**
     * Rewrites every chord of a parsed song, which is in [ChordNotation.STANDARD], in [notation]: its key, the chords
     * over its lyrics, the chords of its grids and the rows of chord names above its tabs. Run it last, after any
     * transposition, which works in the standard notation.
     *
     * In a numbering the key, and the key a `{transpose}` names, stay in letters, since a number means nothing without
     * them, and so do the song's definitions, which no page names; a modulation renumbers the stretch it starts from the
     * key it moved to, so that a chorus reads `1 4 5` before it and after it.
     *
     * A song whose file names no key is counted from [fallbackKey], the key its chords suggest, which the caller worked
     * out from the whole song as the key it names it by, in the standard notation and in the frame of [song]'s chords
     * before any modulation: it stands where a written `{key}` would, and is never added to the song, which names no key
     * still. A song with neither, or whose key is not a note, is left in letters, since its first chord is too weak a
     * guess to give every number on the page its meaning.
     */
    public fun toNotation(song: ChordProSong, notation: ChordNotation, fallbackKey: String? = null): ChordProSong =
        rewriteAt(song, notation, fallbackKey)?.let { ChordProChordRewriter.rewriteChords(song, it) } ?: song

    /**
     * Every name [ChordProChords.namesIn] lists for [song], which is in [ChordNotation.STANDARD], mapped to the name
     * [toNotation] shows it under in [notation] where it is first played: in a numbering, a chord played on both sides of
     * a modulation is named by the step it is first played on. [fallbackKey] is [toNotation]'s, so that the two agree.
     */
    public fun shownNames(song: ChordProSong, notation: ChordNotation, fallbackKey: String? = null): Map<String, String> {
        val rewriteAt = rewriteAt(song, notation, fallbackKey)
        val names = LinkedHashMap<String, String>()
        ChordProChords.forEachName(song) { name, offset ->
            if (name !in names) names[name] = rewriteAt?.invoke(offset)?.rename?.invoke(name) ?: name
        }
        return names
    }

    /**
     * One chord name in the standard notation as [notation] writes it where it is no step of a key: in a numbering the
     * letters it is written in, which is what a note on its own, or a chord with no song around it, is named by.
     */
    public fun shownName(name: String, notation: ChordNotation): String = when (notation) {
        ChordNotation.STANDARD, ChordNotation.NASHVILLE, ChordNotation.ROMAN, ChordNotation.SARGAM -> name
        ChordNotation.GERMAN -> toGerman(name)
        ChordNotation.LATIN -> toLatin(name)
    }

    /**
     * [name], a chord in the standard notation, as the step of [key] it stands on, written as [ChordNotation.ROMAN]
     * writes it on a page in that key (`V7`, `ii`, `bVII`, `V/7`), with the file's `#` and `b` until
     * [withAccidentalSigns] signs it: what a chord is labelled with beside its own letters, counted from the key's note
     * whether the key is major or minor, as a numbering counts. Null where [name] is no chord or [key] starts with no note.
     */
    public fun romanNumeral(name: String, key: String): String? {
        if (!ChordProChordNames.isChordName(name)) return null
        return ChordProNashville.tonicOf(key)?.let { ChordProNashville.number(name, it, isRoman = true) }
    }

    /**
     * The chord the Roman numeral [numeral] names in [key], in the standard notation and spelled as the key spells its
     * chords (`VI` in `Dm` is `Bb`): the inverse of [romanNumeral], which is how an import reads a sheet written in
     * numerals into a file, which holds letters. Every way a sheet writes a numeral is read, as
     * [ChordProNashville.chordOfNumeral] lists them; [isCaseQuality] is whether a small numeral is minor, which only the
     * whole sheet can say (one written all in small letters or all in capitals says its qualities in words). A step is
     * counted on the major scale from the key's note, as [romanNumeral] counts it, except where [isOnKeyScale] and the
     * key is minor: then `III`, `VI` and `VII` are the minor scale's, as classical analysis writes them. A bare `I` is
     * read as one. Null where [numeral] is no numeral naming a chord, or [key] starts with no note.
     */
    public fun romanNumeralChord(numeral: String, key: String, isOnKeyScale: Boolean, isCaseQuality: Boolean): String? {
        val tonic = ChordProNashville.tonicOf(key) ?: return null
        val isOnMinorScale = isOnKeyScale && ChordProTransposer.isMinorKey(key) == true
        val chord = ChordProNashville.chordOfNumeral(numeral, tonic, isOnMinorScale, isCaseQuality) ?: return null
        return ChordProTransposer.transposeChord(chord, semitones = 0, preferFlats = ChordProTransposer.prefersFlats(key) ?: false, isBassSpelledByChord = true)
    }

    /**
     * One chord name as a screen or a page shows it, in whatever notation it is already written in: every sharp and
     * flat as the musical sign `♯` or `♭` rather than the `#` and `b` a file holds, so that `Bbm7` reads `B♭m7` and a
     * step `b7` reads `♭7`. Only for showing: a field, a file, the clipboard and an export keep the ASCII signs, which
     * is what every other program reads, and everything here reads both. A `b` that is a note (the lowercase bass of
     * `D/b`) stays, and a word that is no chord (`N.C.`, `[Chorus 2x]`) is returned as it is.
     */
    public fun withAccidentalSigns(name: String): String {
        if (ChordProNashville.isDegree(name)) return name.replace('#', SHARP_SIGN).replace('b', FLAT_SIGN)
        if (!ChordProChordNames.isChordName(name) && ChordProChordNames.latinExpanded(name, isLowercaseRead = true) == null && !ChordProSargam.isDegree(name)) return name
        // A root is a capital (`H` included), a Latin name, or a swara, so a lowercase `b` is a note only where a bass is
        // written.
        return name.mapIndexed { index, char ->
            when {
                char == '#' -> SHARP_SIGN
                char == 'b' && index > 0 && name[index - 1] != '/' -> FLAT_SIGN
                else -> char
            }
        }.joinToString("")
    }

    /** A song's key as [withAccidentalSigns] draws a chord, its note signed where it is spelled out in words (`B♭ major`). */
    public fun keyWithAccidentalSigns(key: String): String = ChordProKeyNames.renameKey(key, rename = ::withAccidentalSigns)

    /**
     * [song], already in the notation it is shown in, with [withAccidentalSigns] applied to every chord it shows: its
     * key, the chords over its lyrics and in its comments, its grids, its tabs' chord rows and string names, and its
     * definitions, which a chord is matched to by the name it is shown under. The step after [toNotation].
     */
    public fun withAccidentalSigns(song: ChordProSong): ChordProSong = ChordProChordRewriter.rewriteChords(
        song = song,
        rewriteTabLines = { lines -> ChordProStaffNames.withAccidentalSigns(ChordProTabTransposer.rewriteChordNames(lines, ::withAccidentalSigns)) },
        rename = ::withAccidentalSigns,
    )

    /**
     * The chord [name] stands for, typed in [notation], named the way the app names it in [notation]: its root and its
     * bass in capitals in the standard and the German notations and in title case in the Latin one, a lowercase minor
     * spelled out (`c7` is `Cm7`), the parentheses and the `♯` and `♭` signs dropped, and the rest as it was typed, since
     * the case of a quality is part of what it says (`CM7` is not `Cm7`). In a numbering it is read and named in letters,
     * as [ChordProChords.parse] reads it. Null where [name] is no chord.
     */
    public fun canonicalName(name: String, notation: ChordNotation): String? = standardName(name, notation)?.let { shownName(it, notation) }

    /**
     * The chord [name] stands for, typed in [notation], named as [canonicalName] names it but in the standard notation,
     * which is what a file stores and what the chord's notes are spelled from. Null where [name] is no chord.
     */
    public fun standardName(name: String, notation: ChordNotation): String? {
        val standard = read(name.trim(), isGerman = notation == ChordNotation.GERMAN)
        if (!ChordProChordNames.isChordName(standard)) return null
        val notes = ChordProChordNames.notes(standard)
        val bass = notes.getOrNull(1)?.let { it.first().uppercaseChar() + it.substring(1) }
        return listOfNotNull(notes.first(), bass).joinToString("/")
    }

    /**
     * Rewrites the chords of a raw document written in [from] in [to], leaving every other character where it was, but
     * the spaces of a row of bracketed chords placed over a lyric (indented, or two of them two spaces apart), which move
     * so that each bracket keeps its column.
     * A text read from a file is converted from [ChordNotation.STANDARD], a text somebody typed in their own notation
     * from that one, which is what makes it unambiguous (see [ChordNotation]). Whatever it is converted to, the chords
     * come out with ASCII accidentals, which is how the standard notation is written: so converting a text from the
     * standard notation to itself is what brings a file written before there was one notation, in Latin, or with `♯` and
     * `♭`, into it, and returns any other text unchanged. A numbering is never written into a text: [to] being one is
     * the standard notation, and [from] being one is too.
     *
     * Converting a text out of a notation and back into it returns it, apart from that folding of the accidentals, a
     * German `Bb`, which is read as the B flat its writer meant rather than as a double flat, and a lowercase minor
     * taken through the Latin notation, which has no lowercase spelling to keep it in (`a` comes back as `Am`), a
     * placed row a longer name does not fit in, which comes back with its later chords moved, still placed, and a tab's
     * row of only B flat and B chords, which German writes as a row of bends and hammer-ons, kept as written from then on
     * ([ChordProTabTransposer.rewriteChordNames]).
     */
    public fun convertText(text: String, from: ChordNotation, to: ChordNotation): String {
        val written = if (from == ChordNotation.GERMAN) null else ChordProParser.parseAsWritten(text)
        val isGerman = written == null || isGermanNotated(written)
        val isWrittenInStandard = to == ChordNotation.STANDARD || to.isNumbering
        // A text typed in the Latin notation is in it throughout, comments and definitions included, so only a text read
        // from a file may be returned as it is: there a Latin word in a comment does not make the file Latin.
        if (from != ChordNotation.LATIN && !isGerman && isWrittenInStandard && text.none { it == SHARP_SIGN || it == FLAT_SIGN } && !written.let(::hasLatinName)) return text
        val fromWritten = { name: String -> withAsciiAccidentals(if (isGerman) fromGerman(name) else name) }
        val renameWritten = if (to == ChordNotation.LATIN) {
            { name: String -> toLatin(fromWritten(ChordProChordNames.lowercaseMinorExpanded(name) ?: name)) }
        } else {
            ChordProChordRewriter.keepingLowercaseMinors { name -> shownName(fromWritten(name), to) }
        }
        val rename = { name: String -> ChordProChordNames.latinExpanded(name, isLowercaseRead = true)?.let { shownName(withAsciiAccidentals(it), to) } ?: renameWritten(name) }
        // The names of a staff's strings are read in the notation the text is declared in, never guessed from its
        // chords: a German chart's `B|` is the B flat only where it was typed in German.
        val namesFrom = if (from.isNumbering) ChordNotation.STANDARD else from
        val namesTo = if (to.isNumbering) ChordNotation.STANDARD else to
        return ChordProChordRewriter.rewriteChordNamesInText(
            text = text,
            rewriteTab = { lines -> ChordProStaffNames.respelledStaffNames(ChordProTabTransposer.rewriteChordNames(lines, rename), namesFrom, namesTo) },
            rename = rename,
            rewriteDefinition = { rawLine, selector -> ChordProDefinitions.rewrittenLine(rawLine, selector, rename) },
        )
    }

    /**
     * Whether [convertText] from the standard notation to itself returns [text], whose lines [scanned] are, as it is,
     * told from the lines alone where [convertText] parses the whole text: never true where it would not, but false for
     * some texts it would return (a `[Chorus]` bracket, a tab's hammer-on `h`), which a caller converts to find out.
     * Every name the parse lets decide the notation is read from a bracket of a line, a tab or grid line, a key, or a
     * definition, and is German only with an `H` or an `h` in it and Latin only with [ChordProChordNames.mayHoldLatinName]'s
     * letters, so a text whose brackets and tab and grid lines hold neither, whose keys and definitions name no such
     * chord, and that holds no `♯` or `♭` anywhere, is one the parse finds written in the standard notation.
     */
    internal fun isWrittenInStandard(text: String, scanned: List<ChordProLineScanner.ScannedLine>): Boolean {
        if (text.any { it == SHARP_SIGN || it == FLAT_SIGN }) return false
        return scanned.none { line ->
            val directive = line.directive
            when {
                line.isSourceComment -> false
                directive != null -> namesNonStandardChord(directive)
                line.environment == ChordProVocabulary.TAB || line.environment == ChordProVocabulary.GRID -> line.raw.mayNameNonStandardChord()
                else -> ChordProDirectives.hasBrackets(line.raw) && ChordProDirectives.brackets(line.raw).any { it.content.mayNameNonStandardChord() }
            }
        }
    }

    /** Whether [directive] is a key or a definition naming a chord in the German or the Latin notation, as [convertText] reads them. */
    private fun namesNonStandardChord(directive: ChordProDirectives.Directive): Boolean {
        ChordProDefinitions.selectorOf(directive.name)?.let { selector ->
            val name = directive.value?.let { ChordProDefinitions.definitionOf(it, selector) }?.name ?: return false
            return ChordProChordNames.latinExpanded(name, isLowercaseRead = true) != null
        }
        if (ChordProHeaderLayout.metadataKind(directive) != ChordProVocabulary.KEY) return false
        val key = (ChordProMetaItems.standardMeta(directive) ?: directive).value?.trim() ?: return false
        return GERMAN_B_NATURAL in key.uppercase() ||
            ChordProKeyNames.renameKey(key) { ChordProChordNames.latinExpanded(it, isLowercaseRead = true) ?: it } != key
    }

    private fun String.mayNameNonStandardChord() = GERMAN_B_NATURAL in uppercase() || ChordProChordNames.mayHoldLatinName(this)

    /**
     * The standard chord [name] stands for as a file or a field writes it: a Latin name as the chord it names, a
     * lowercase minor spelled out, a German one read as German where [isGerman], and the accidentals in ASCII. The
     * expansion comes before the German reading, so that a German `b` (B flat minor) becomes `Bm` and then `Bbm`; a
     * Latin name is never German or a lowercase minor. Anything that is no chord is returned with its accidentals
     * folded and nothing else changed.
     */
    internal fun read(name: String, isGerman: Boolean): String {
        ChordProChordNames.latinExpanded(name, isLowercaseRead = true)?.let { return withAsciiAccidentals(it) }
        val expanded = ChordProChordNames.lowercaseMinorExpanded(name) ?: name
        return withAsciiAccidentals(if (isGerman) fromGerman(expanded) else expanded)
    }

    /**
     * Rewrites one chord name, its bass note included, in German notation. A word that is not a chord — `N.C.`, or a
     * `[Bridge]` somebody wrote without the `*` that makes it an annotation — is returned as it was, which is what keeps
     * this from turning prose starting with a `B` into prose starting with an `H`.
     */
    internal fun toGerman(name: String): String {
        if (!ChordProChordNames.isChordName(name)) return name
        return ChordProChordNames.rewriteNotes(name, ::noteToGerman)
    }

    /** The same in Latin notation: `Am` is `Lam`, `Bb7` is `Sib7`, `D/f#` is `Re/fa#`. */
    internal fun toLatin(name: String): String {
        if (!ChordProChordNames.isChordName(name)) return name
        return ChordProChordNames.rewriteNotes(name) { note -> latinNames[note.firstOrNull()]?.let { it + note.substring(1) } ?: note }
    }

    /** Whether [name] is a real chord that uses German notation's `H`, at its root or bass, a lowercase `h` minor or bass note included. */
    internal fun isGermanName(name: String) = (ChordProChordNames.lowercaseMinorExpanded(name) ?: name).let { chord ->
        ChordProChordNames.isChordName(chord) && ChordProChordNames.notes(chord).any { it.uppercase().startsWith(GERMAN_B_NATURAL) }
    }

    /**
     * Whether a file's song was written in German notation, which it says by using an `H` chord anywhere but in a tab's
     * row of bare `H`s and `B`s, which is how a standard chart marks its hammer-ons and bends over a staff.
     */
    internal fun isGermanNotated(song: ChordProSong) = ChordProChordRewriter.anyNotationVote(song, predicate = ::isGermanName)

    /** Reads a German-notated chord into the notation the rest of the app works in. */
    internal fun fromGerman(name: String): String {
        if (!ChordProChordNames.isChordName(name)) return name
        return ChordProChordNames.rewriteNotes(name, ::noteFromGerman)
    }

    /** The same for a whole song as its file spells it. */
    internal fun fromGerman(song: ChordProSong) = ChordProChordRewriter.rewriteChords(
        song = song,
        rewriteTabLines = { lines -> ChordProTabTransposer.rewriteChordNames(lines, ::fromGerman) },
        rename = ::fromGerman,
    )

    /** [song] with its lowercase minor chords spelled out, and nothing else changed. */
    internal fun withLowercaseMinorsExpanded(song: ChordProSong) = ChordProChordRewriter.rewriteChords(
        song = song,
        rewriteTabLines = { lines -> lines },
        rename = { name -> ChordProChordNames.lowercaseMinorExpanded(name) ?: name },
    )

    /** A chord name with musical accidental signs folded to the ASCII spelling the app writes. */
    internal fun withAsciiAccidentals(name: String) = name.replace(SHARP_SIGN, '#').replace(FLAT_SIGN, 'b')

    /** [song], its file written in [notation], in the app's own: English note names and ASCII accidentals. */
    internal fun normalized(song: ChordProSong, notation: ChordNotation): ChordProSong {
        val names = ChordProChordRewriter.writtenChordNames(song)
        val german = notation == ChordNotation.GERMAN || isGermanNotated(song)
        val hasLowercaseMinors = names.any { ChordProChordNames.lowercaseMinorExpanded(it) != null }
        val rename = { name: String -> read(name, german) }
        val isKeyRenamed = song.metadata.key?.let { ChordProKeyNames.renameKey(it, rename = rename) != it } == true
        if (!german && !hasLowercaseMinors && !isKeyRenamed && !hasLatinName(song) && names.none { SHARP_SIGN in it || FLAT_SIGN in it }) return song
        val namesFrom = if (notation.isNumbering) ChordNotation.STANDARD else notation
        return ChordProChordRewriter.rewriteChords(song) {
            ChordProChordRewriter.ChordRewrite(
                rewriteTabLines = { lines ->
                    ChordProStaffNames.respelledStaffNames(ChordProTabTransposer.rewriteChordNames(lines, rename), namesFrom, ChordNotation.STANDARD)
                },
                rename = rename,
                rewriteDefinition = { ChordProDefinitions.renamedFromNotation(it, rename) },
            )
        }
    }

    /**
     * Whether [song], as its file spells it, names a chord in Latin, its key and its definitions included. Like the German
     * `H`, a Latin name in a comment or a label only counts where another one does: they do not vote, see
     * [ChordProChordRewriter.rewriteChords]. A definition's name is no prose, so it counts on its own.
     */
    private fun hasLatinName(song: ChordProSong) = ChordProChordRewriter.anyWrittenChordName(song) { ChordProChordNames.latinExpanded(it, isLowercaseRead = true) != null } ||
        song.metadata.definitions.any { ChordProChordNames.latinExpanded(it.name, isLowercaseRead = true) != null } ||
        song.metadata.key?.let { key -> ChordProKeyNames.renameKey(key) { ChordProChordNames.latinExpanded(it, isLowercaseRead = true) ?: it } != key } == true

    /**
     * The rewrite of each stretch of [song] in [notation], by the offset a `{transpose}` moved it by, or null where the
     * song stays as it is: in the standard notation, and in a numbering for a song whose key, the [fallbackKey] where its
     * file names none, is not a note.
     */
    private fun rewriteAt(song: ChordProSong, notation: ChordNotation, fallbackKey: String?): ((Int) -> ChordProChordRewriter.ChordRewrite)? {
        if (notation.isNumbering) {
            val key = song.metadata.key?.takeIf { it.isNotBlank() } ?: fallbackKey
            val tonic = key?.let(ChordProNashville::tonicOf) ?: return null
            val rewrites = mutableMapOf<Int, ChordProChordRewriter.ChordRewrite>()
            return { offset -> rewrites.getOrPut(offset) { numbering(tonic + offset, notation) } }
        }
        if (notation == ChordNotation.STANDARD) return null
        val rename = { name: String -> shownName(name, notation) }
        val rewrite = ChordProChordRewriter.ChordRewrite(rewriteTabLines = { lines -> ChordProTabTransposer.rewriteChordNames(lines, rename) }, rename = rename)
        return { rewrite }
    }

    private fun numbering(tonic: Int, notation: ChordNotation): ChordProChordRewriter.ChordRewrite {
        val rename = if (notation == ChordNotation.SARGAM) {
            { name: String -> ChordProSargam.name(name, tonic) }
        } else {
            { name: String -> ChordProNashville.number(name, tonic, isRoman = notation == ChordNotation.ROMAN) }
        }
        return ChordProChordRewriter.ChordRewrite(
            rewriteTabLines = { lines -> ChordProTabTransposer.rewriteChordNames(lines, rename) },
            rename = rename,
            renameInKey = { it },
            rewriteDefinition = { it },
        )
    }

    private fun noteToGerman(note: String): String {
        // `H` is already the German name of the note, and `Hb` an unusual but unambiguous way of writing the flat one.
        val letter = note.firstOrNull()
        if (letter != 'B' && letter != 'H') return note
        val accidental = note.getOrNull(1)
        return if (accidental == 'b' || accidental == '♭') {
            "B" + note.substring(2) // Bb -> B: the flat is in the letter now, so its sign goes away with it.
        } else {
            "H" + note.substring(1) // B -> H, and B# -> H#, which the classical German names would spell His.
        }
    }

    private fun noteFromGerman(note: String) = when (note.firstOrNull()) {
        'H' -> "B" + note.substring(1)
        'B' -> if (note.getOrNull(1) in accidentalSigns) note else "Bb" + note.substring(1)
        else -> note
    }

    private const val GERMAN_B_NATURAL = "H"
    private const val SHARP_SIGN = '♯'
    private const val FLAT_SIGN = '♭'
    private val accidentalSigns = setOf('#', 'b', '♯', '♭')
    private val latinNames = mapOf('C' to "Do", 'D' to "Re", 'E' to "Mi", 'F' to "Fa", 'G' to "Sol", 'A' to "La", 'B' to "Si")
}
