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
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isChordOrLatinName
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.parentheses
import com.pandulapeter.campfire.chordpro.convert.ChordSheetPersianText.folded
import com.pandulapeter.campfire.chordpro.convert.ChordSheetPersianText.isSpaceOrMark
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass

/** The labelled values a sheet names its key, capo, tempo, time, and credits with, read from a line of it. */
internal object ChordSheetMetadata {
    /**
     * A label with a colon (or the semicolon some sites print instead) is metadata whatever follows it, except a label of
     * another language that is an ordinary word too ("Tom", "Metro", "Mesure"), which takes a value of its field's shape
     * only. Without a colon only a value of the field's own shape is
     * (`Capo 2`, `Key G`, `Time 4/4`), since a lyric may well start with one of these words: "By the rivers of
     * Babylon" and "Time after time" are sung, not credited. A value that cannot be read comes back blank, and its line
     * then stays a line of text rather than vanishing ([LineKinds]). A line holding several details one after another
     * with no gap between them (`Tuning: E A D G B EKey: G`) is a row ([labelledRow]), not one value, and a capo of none
     * (`Capo: No capo`, `Capo: 0`) is [NO_CAPO], while one switched off (`Capo OFF`) is a capo of 0, which the file says. The details a site prints besides these are [ChordSheetSiteDetails]'.
     * The line is matched as [folded]; numbers are read from that, and every other value is cut from the line as written.
     */
    internal fun metadata(text: String): Pair<String, String>? {
        if (credits(text) != null) return null
        val trimmed = text.trim(::isSpaceOrMark)
        val folded = folded(trimmed)
        if (noCapo.matches(folded)) return NO_CAPO to NO_CAPO
        if (capoOff.matches(folded)) return "capo" to "0"
        if (!labelGap.containsMatchIn(trimmed) && ChordSheetSiteDetails.parts(text).size > 1) return null
        ChordSheetSiteDetails.detail(text)?.takeIf { it.first == ChordSheetSiteDetails.DETAIL }?.let { return it }
        val match = metadata.matchEntire(folded) ?: unlabelledMetadata.matchEntire(folded)?.takeIf {
            val value = it.groupValues[2].trim()
            when (it.groupValues[1].lowercase()) {
                // A number with a colon after it, `Tempo 4: Batida normal` (Cifra Club's strumming patterns), names a beat of the bar, and `Tempo 4/4` a time signature.
                "tempo" -> unlabelledTempo.matches(value)
                "time" -> timeSignature.matches(value)
                in keyLabels -> isChordOrLatinName(ascii(value))
                in capoLabels -> value.replace(capoPreposition, "").let { it.firstOrNull()?.isDigit() == true || romanCapo.matches(it.uppercase()) || romanInSentence.containsMatchIn(it) }
                else -> true
            }
        }
        if (match != null) {
            val label = match.groupValues[1].lowercase().replace(" & ", " and ")
            val name = when (label) {
                in keyLabels -> "key"
                in capoLabels -> "capo"
                "temp\u00f3", "bpm", "\u05d8\u05de\u05e4\u05d5", "\u062a\u0645\u067e\u0648", "andamento", "\u0442\u0435\u043c\u043f", "\u03c4\u03ad\u03bc\u03c0\u03bf" -> "tempo"
                "\u00fctemmutat\u00f3", in foreignTimeLabels -> "time"
                "band", in artistLabels -> "artist"
                "by" -> CREDIT
                "words and music by", "words and music", in writerLabels -> WRITERS
                in composerLabels -> "composer"
                in lyricistLabels -> "lyricist"
                "time signature" -> "time"
                "song" -> "title"
                else -> label
            }
            val value = match.groupValues[2].trim(::isSpaceOrMark)
            // The value is the line's end in both regexes, and folding moves no character, so it is as long as written.
            val written = trimmed.takeLast(match.groupValues[2].length).trim(::isSpaceOrMark).removePrefix("- ").trimStart()
            // A tempo is a number of beats, which Campfire's PDF prints with its unit: "96 BPM".
            // A capo marked with its shapes' key is read so only where its fret reads too: `Capo: II (G shapes)` stays
            // the line of text an unreadable capo is.
            val capoValue = value.replace(capoPreposition, "")
            if (name == "capo" && (noCapoValue.matches(value) || capo(capoValue) == "0")) return NO_CAPO to NO_CAPO
            if (name == "capo" && shapesKeyOf(capoValue) != null && capo(capoValue).isNotBlank()) return CAPO_SHAPES to capoValue
            return (if (name == "capo" && isSoundingCapo(value)) CAPO_SOUNDING else name) to when (name) {
                "capo" -> capo(capoValue)
                "tempo" -> ChordSheetDetailValues.tempo(value)
                    ?: value.takeIf { label in setOf("tempo", "temp\u00f3", "bpm") && value.firstOrNull()?.isDigit() == false }.orEmpty()
                // A time signature label of another language is as ordinary a word ("Metro", "Mesure"), so it is read
                // with a value of a time signature only, as the foreign key labels are.
                "time" -> ChordSheetDetailValues.time(value) ?: value.takeIf { label !in foreignTimeLabels || timeSignature.matches(value) }.orEmpty()
                // The labels the sites outside the English-speaking world write are read with a value of a key only,
                // since a line such as "Tom: here we go" is as likely a cue in the lyrics.
                "key" -> written.takeIf { isChordOrLatinName(ascii(it)) } ?: ChordSheetDetailValues.key(written) ?: written.takeIf { label in setOf("key", "hangnem") }.orEmpty()
                // What a lyrics service says of itself behind the names is none, nor is a paragraph on the song run onto them.
                WRITERS -> written.replace(lyricsService, "").takeIf(::isNames).orEmpty()
                "album" -> written.takeUnless(noAlbum::matches).orEmpty()
                "composer", "lyricist" -> (if (written.length <= MAX_CREDIT) written.replace(sentenceAfterName, "$1") else written).trimEnd(' ', '·', '•', '(')
                else -> written
            }
        }
        ChordSheetSiteDetails.detail(text)?.let { return it }
        if (trimmed.startsWith('\u00a9')) return "copyright" to trimmed.removePrefix("\u00a9").trim()
        return ChordSheetDetailValues.unlabelled(folded)
    }

    /**
     * The values a line names, where it names nothing else, each set apart from the next by a gap: the row
     * `Key: A   Transposition: +2   Capo: 2   Tempo: 96 BPM   Time: 3/4` Campfire's PDF heads a song with ([isHeader]),
     * or `Tempo: 90   Time: 3/4`, which anywhere in a song is the change the PDF prints one as. Labelled with a colon
     * and with a value of the field's shape, since anywhere in a song a line starting with "Time" is far more likely sung
     * than credited. A transposition is among them for the caller to leave out rather than write: the chords it is
     * printed over are already in the key it took them to. A chord site's details block, read with its elements'
     * boundaries lost, is such a row with its labels glued onto the values before them ([ChordSheetSiteDetails.parts]);
     * its tuning, the capo it says there is none of, and the values that are the site's (an author's credit beside them
     * among them, [ChordSheetSiteDetails.transcriber]) are read in the song's header.
     */
    internal fun labelledRow(text: String, isHeader: Boolean): List<Pair<String, String>>? {
        credits(text)?.let { return it }
        val parts = rowParts(text)
        val hasSiteValue = parts.any { ChordSheetSiteDetails.detail(it)?.first == ChordSheetSiteDetails.DETAIL }
        return parts.mapNotNull { part ->
            val folded = folded(part.trim(::isSpaceOrMark))
            transposition.matchEntire(folded)?.let { TRANSPOSITION to it.groupValues[2] }
                ?: ChordSheetSiteDetails.transcriber(part)?.takeIf { hasSiteValue }
                ?: metadata(part)?.takeIf { metadata.matchEntire(folded) != null || it.first in siteNames }
        }.takeIf { entries ->
            entries.size == parts.size && entries.all { (name, value) ->
                when (name) {
                    "tempo" -> value.firstOrNull()?.isDigit() == true
                    "time" -> timeSignature.matches(value)
                    "key" -> isHeader && isChordOrLatinName(ascii(value))
                    "capo", CAPO_SOUNDING, CAPO_SHAPES -> isHeader && value.isNotEmpty()
                    TRANSPOSITION, NO_CAPO, ChordSheetSiteDetails.DETAIL -> isHeader
                    ChordSheetSiteDetails.TUNING -> isHeader && value.isNotEmpty()
                    else -> false
                }
            }
        } ?: if (isHeader) ChordSheetDetailValues.summary(text, isDetail = false) else null
    }

    /** Whether [text] is a label alone, a detail's name with no value behind it. */
    fun isLabel(text: String) = metadata.matches(folded("$text: 1")) || ChordSheetSiteDetails.detail("$text: 1") != null

    /** The credits of a line naming who wrote the words and who the music after one another (`Lyrics by: Dana Levi Music by: Sam Ray`); null for any other line. */
    private fun credits(text: String): List<Pair<String, String>>? {
        if (text.count { it == ':' } < 2) return null
        val starts = creditLabel.findAllInOnePass(text).take(MAX_CREDITS + 1).map { it.range.first }.toList()
        if (starts.size !in 2..MAX_CREDITS || text.substring(0, starts[0]).any { !isSpaceOrMark(it) }) return null
        val credits = starts.zip(starts.drop(1) + text.length) { from, until -> metadata(text.substring(from, until).trim { isSpaceOrMark(it) || it in ",;|" }) }
        return credits.filterNotNull().takeIf { read -> read.size == starts.size && read.all { it.second.isNotBlank() } }
    }

    /** The labelled values of a row, as [labelledRow] cuts it. */
    private fun rowParts(text: String) = text.trim().split(labelGap).flatMap(ChordSheetSiteDetails::parts)

    /**
     * Whether the header made of a line of metadata ([metadata], [labelledRow]) says all that the line does: not where a value
     * goes on after its number (`2 (or 4 with D shapes)`), nor where the line names a value no header is written for (a
     * transposition, a difficulty). A capo of none and the standard tuning go without saying, so they lose nothing.
     */
    internal fun isReadWhole(text: String): Boolean = valueParts(text).all { part ->
        val value = valueOf(part)
        when (metadata(part)?.first) {
            null, ChordSheetSiteDetails.DETAIL -> false
            in capoNames -> noCapo.matches(folded(part.trim(::isSpaceOrMark))) || isCapoReadWhole(value)
            "tempo" -> value.firstOrNull()?.isDigit() != true || wholeTempo.matches(value)
            else -> true
        }
    }

    /**
     * Whether the value read from each capo and tempo of a line of metadata is plainly the one it names, whatever else it
     * says: the line names no other number outside parentheses but a tempo's time signature, and none before it (`5th fret,
     * standard tuning` and `120 BPM, 4/4`, but not `2 or 4`, `96-104`, or `guitar 1 on 2`).
     */
    internal fun isReadClearly(text: String): Boolean = valueParts(text).all { part ->
        val value = valueOf(part)
        when (metadata(part)?.first) {
            in capoNames -> noCapo.matches(folded(part.trim(::isSpaceOrMark))) || isCapoReadWhole(value) ||
                withoutAsides(value).replace(capoPreposition, "").let { openingFret.containsMatchIn(it) && hasOneNumber(it) }
            "tempo" -> value.firstOrNull()?.isDigit() != true || hasOneNumber(withoutAsides(value).replace(meterAfterTempo, ""))
            else -> true
        }
    }

    private fun valueParts(text: String) = if (labelledRow(text, isHeader = true) != null) rowParts(text) else listOf(text)

    /** What stands after the label of [part], folded, empty where it has none. */
    private fun valueOf(part: String) = folded(part.trim(::isSpaceOrMark)).let { metadata.matchEntire(it) ?: unlabelledMetadata.matchEntire(it) }?.groupValues?.get(2).orEmpty()

    private fun withoutAsides(value: String) = value.replace(parentheses, "").trim()

    private fun hasOneNumber(value: String) = number.find(value)?.let { number.find(value, it.range.last + 1) == null } == true

    private fun isCapoReadWhole(value: String): Boolean {
        val isMarked = isSoundingCapo(value) || shapesKeyOf(value) != null
        val fret = (if (isMarked) value.replaceFirst(parentheses, "") else value).trim().replace(capoPreposition, "")
        // Asked of the value as it stands, since the "No" of "No capo" is a preposition of Portuguese too.
        return noCapoValue.matches(value.trim()) || value.trim().equals(OFF, ignoreCase = true) || romanCapo.matches(fret.uppercase()) || wholeCapo.matches(fret)
    }

    /** Whether a capo [value] is Campfire's PDF saying the chords under it are named as they sound (`2 (chords as they sound)`). */
    private fun isSoundingCapo(value: String) = parentheses.find(value)?.groupValues?.get(1)?.trim()?.lowercase() in soundingCapoMarkers

    /**
     * The key a capo [value] names as its shapes' in Campfire's PDF (`2 (Em shapes)`, `2 (Em-Griffe)`), cut from the
     * original text so its case survives (`em` is no chord); null where the parentheses hold no such marker.
     */
    internal fun shapesKeyOf(value: String): String? {
        val marked = parentheses.find(value)?.groupValues?.get(1)?.trim() ?: return null
        val lowercase = marked.lowercase()
        return shapesCapoMarkers.firstNotNullOfOrNull { (prefix, suffix) ->
            if (lowercase.length > prefix.length + suffix.length && lowercase.startsWith(prefix) && lowercase.endsWith(suffix)) {
                marked.substring(prefix.length, marked.length - suffix.length).trim().takeIf { isChordOrLatinName(ascii(it)) }
            } else {
                null
            }
        }
    }

    /** The fret a capo value names, in digits or in the Roman numerals many sites write it in; blank where it names none. */
    internal fun capo(value: String): String = Regex("[0-9]+").find(value)?.value
        ?: (romanCapo.matchEntire(value.uppercase()) ?: romanInSentence.find(value))?.groupValues?.get(1)?.let { roman -> (romanNumerals.indexOf(roman) + 1).toString() }
        ?: ""

    private val keyLabels = setOf(
        "key", "key of", "hangnem", "t\u00f3nina", "tom", "tono", "tonalidad", "tonart", "tonalit\u00e9", "tonalit\u00e0", "tonacja", "toonsoort",
        "original key", "کلید اصلی", "song key", "key signature", "scale", "tonalit\u00e0 della canzone", "tonalitate", "\u05e1\u05d5\u05dc\u05dd", "\u06af\u0627\u0645 \u0627\u0635\u0644\u06cc", "\u06af\u0627\u0645 \u062a\u0631\u0627\u0646\u0647", "\u06af\u0627\u0645 \u0627\u0635\u0644\u06cc \u062a\u0631\u0627\u0646\u0647", "\u05d8\u05d5\u05e0\u05dc\u05d9\u05d5\u05ea", "\u06af\u0627\u0645", "\u0442\u043e\u043d\u0430\u043b\u044c\u043d\u0456\u0441\u0442\u044c", "\u03c4\u03cc\u03bd\u03bf\u03c2",
    )
    internal val capoLabels = setOf(
        "capo", "capotraste", "cejilla", "kapodaster", "kapodastr", "capodastre", "kapo", "capodastru", "capotasto", "\u05e7\u05d0\u05e4\u05d5", "\u06a9\u0627\u067e\u0648",
        "\u043a\u0430\u043f\u043e\u0434\u0430\u0441\u0442\u0440", "\u03ba\u03b1\u03c0\u03cc",
    )

    /**
     * The words Campfire's PDF puts in parentheses after a capo whose chords are named as they sound, in every language
     * the app prints them in (`print_capo_sounding`), lowercase.
     */
    private val soundingCapoMarkers = setOf(
        "chords as they sound",
        "hangz\u00f3 akkordok",
        "acorduri cum sun\u0103",
        "klingende akkorde",
        "acordes como suenan",
        "accords en son r\u00e9el",
        "accordi come suonano",
        "\u05d0\u05e7\u05d5\u05e8\u05d3\u05d9\u05dd \u05e9\u05e0\u05e9\u05de\u05e2\u05d9\u05dd",
        "acordes como soam",
        "akordy tak, jak brzmi\u0105",
        "akordy tak, jak zn\u011bj\u00ed",
        "akordy tak, ako znej\u00fa",
        "\u0430\u043a\u043e\u0440\u0434\u0438, \u044f\u043a \u0432\u043e\u043d\u0438 \u0437\u0432\u0443\u0447\u0430\u0442\u044c",
        "akkoorden zoals ze klinken",
        "\u03c3\u03c5\u03b3\u03c7\u03bf\u03c1\u03b4\u03af\u03b5\u03c2 \u03cc\u03c0\u03c9\u03c2 \u03b1\u03ba\u03bf\u03cd\u03b3\u03bf\u03bd\u03c4\u03b1\u03b9",
        "\u0622\u06a9\u0648\u0631\u062f\u0647\u0627 \u0628\u0647 \u0646\u0627\u0645 \u0635\u062f\u0627\u06cc\u0634\u0627\u0646",
    )

    /**
     * The words around the key Campfire's PDF puts in parentheses after a capo whose chords are its shapes, in every
     * language the app prints them in (`song_details_capo_shapes`), as prefix and suffix pairs, lowercase.
     */
    private val shapesCapoMarkers = listOf(
        "" to " shapes",
        "" to " fog\u00e1sok",
        "pozi\u021bii de " to "",
        "" to "-griffe",
        "formas de " to "",
        "doigt\u00e9s de " to "",
        "diteggiature di " to "",
        "\u05e6\u05d5\u05e8\u05d5\u05ea " to "",
        "formatos de " to "",
        "chwyty " to "",
        "hmaty " to "",
        "\u0430\u043f\u043b\u0456\u043a\u0430\u0442\u0443\u0440\u0438 " to "",
        "" to "-grepen",
        "\u03c3\u03c7\u03ae\u03bc\u03b1\u03c4\u03b1 " to "",
        "\u0634\u06a9\u0644\u200c\u0647\u0627\u06cc " to "",
    )

    /** The labels of a song's performer in the app's languages; Czech and Slovak pages credit one who wrote it too in one label. */
    private val artistLabels = setOf(
        "el\u0151ad\u00f3", "artists", "artist(s)", "singers", "singer(s)", "performer", "performed by", "recorded by", "sung by", "singer", "artista", "artiste", "artiest", "interpret", "interpr\u00e8te", "int\u00e9rprete",
        "interprete", "wykonawca", "wykonanie", "zesp\u00f3\u0142", "\u0432\u0438\u043a\u043e\u043d\u0430\u0432\u0435\u0446\u044c", "\u03ba\u03b1\u03bb\u03bb\u03b9\u03c4\u03ad\u03c7\u03bd\u03b7\u03c2", "\u062e\u0648\u0627\u0646\u0646\u062f\u0647", "\u05de\u05d1\u05e6\u05e2", "\u05d6\u05de\u05e8",
        "interpret a autor hudby i textu", "interpret a autor hudby a textu", "interpret a autor hudby",
    )

    /** `Words and music` in the app's languages, a credit naming who wrote the song. */
    private val writerLabels = setOf(
        "written by", "writer", "writers", "writer(s)", "songwriter", "songwriters", "songwriter(s)", "music and lyrics", "lyrics and music", "autor hudby a textu",
        "autor textu a hudby", "hudba a text", "muzyka i s\u0142owa", "muzic\u0103 \u0219i versuri", "\u05de\u05d7\u05d1\u05e8 \u05d5\u05de\u05dc\u05d7\u05d9\u05df", "autor", "autores", "autore", "autori", "auto\u0159i", "compositores", "compositeurs",
        "tekst en melodie", "text und melodie", "words / music", "words/music", "paroles & musique", "paroles and musique",
        "letra e m\u00fasica", "letra y m\u00fasica", "text und musik", "paroles et musique", "testo e musica", "sz\u00f6veg \u00e9s zene",
        "versuri \u0219i muzic\u0103", "s\u0142owa i muzyka", "text a hudba", "\u05de\u05d9\u05dc\u05d9\u05dd \u05d5\u05dc\u05d7\u05df",
    )

    /** The composer and lyricist labels of the app's languages besides English, which `{composer}` and `{lyricist}` hold. */
    private val composerLabels = setOf(
        "music by", "composed by", "\u05de\u05dc\u05d7\u05d9\u05df", "\u0430\u0432\u0442\u043e\u0440 \u043c\u0443\u0437\u0438\u043a\u0438", "autor muzica", "autor muzic\u0103", "muzica", "composition", "hudba", "autor hudby", "muzyka", "muzic\u0103", "\u043c\u0443\u0437\u0438\u043a\u0430", "\u03bc\u03bf\u03c5\u03c3\u03b9\u03ba\u03ae", "composi\u00e7\u00e3o", "composici\u00f3n", "compositor", "komponist", "compositeur", "compositore", "zeneszerz\u0151", "compozitor", "kompozytor",
        "skladatel", "\u05dc\u05d7\u05df", "\u0622\u0647\u0646\u06af\u0633\u0627\u0632", "\u0622\u0647\u0646\u06af\u200c\u0633\u0627\u0632", "\u0622\u0647\u0646\u06af \u0633\u0627\u0632",
    )
    private val lyricistLabels = setOf(
        "lyrics by", "words by", "\u05de\u05d7\u05d1\u05e8", "\u0430\u0432\u0442\u043e\u0440 \u0441\u043b\u0456\u0432", "\u0441\u043b\u043e\u0432\u0430 \u043f\u0456\u0441\u043d\u0456", "autor versuri", "auteur", "autor textu", "s\u0142owa", "versuri", "\u0441\u043b\u043e\u0432\u0430", "\u03c3\u03c4\u03af\u03c7\u03bf\u03b9", "letrista", "textdichter", "parolier", "paroliere", "sz\u00f6veg\u00edr\u00f3", "textier", "autor tekstu", "texta\u0159",
        "\u05de\u05d9\u05dc\u05d9\u05dd", "\u062a\u0631\u0627\u0646\u0647\u200c\u0633\u0631\u0627", "\u062a\u0631\u0627\u0646\u0647 \u0633\u0631\u0627",
    )

    /** The time signature labels of the app's languages besides English and Hungarian, all words a lyric may open with too. */
    private val foreignTimeLabels = setOf(
        "time sig", "timing", "meter", "rhythm", "ritmo", "ritm", "\u0631\u06cc\u062a\u0645 \u0627\u0633\u062a\u0627\u0646\u062f\u0627\u0631\u062f", "\u0631\u06cc\u062a\u0645 \u067e\u06cc\u0634\u0646\u0647\u0627\u062f\u06cc", "m\u0103sur\u0103", "taktart", "comp\u00e1s", "mesure", "metro", "\u05de\u05e9\u05e7\u05dc", "\u0631\u06cc\u062a\u0645", "\u0645\u06cc\u0632\u0627\u0646", "compasso", "metrum", "takt",
        "\u0440\u043e\u0437\u043c\u0456\u0440", "maatsoort", "\u03bc\u03ad\u03c4\u03c1\u03bf", "\u0645\u06cc\u0632\u0627\u0646\u200c\u0646\u0645\u0627",
    )

    /** The space around a label's colon, with the direction marks a right-to-left editor may put on either side of it. */
    private const val SPACES = "[\\s\\u200E\\u200F\\u061C]*"
    private val metadata = Regex(
        "^(Capo|Capotraste|Cejilla|Kapodaster|Kapodastr|Capodastre|Kapo|Capodastru|Capotasto|\u05e7\u05d0\u05e4\u05d5|\u06a9\u0627\u067e\u0648|\u041a\u0430\u043f\u043e\u0434\u0430\u0441\u0442\u0440|\u039a\u03b1\u03c0\u03cc|" +
            "Key|Hangnem|T\u00f3nina|Tom|Tono|Tonalidad|Tonart|Tonalit\u00e9|Tonalit\u00e0|Tonacja|Toonsoort|Tonalitate|\u05d8\u05d5\u05e0\u05dc\u05d9\u05d5\u05ea|\u06af\u0627\u0645|\u0422\u043e\u043d\u0430\u043b\u044c\u043d\u0456\u0441\u0442\u044c|\u03a4\u03cc\u03bd\u03bf\u03c2|" +
            "Tempo|Temp\u00f3|BPM|\u05d8\u05de\u05e4\u05d5|\u062a\u0645\u067e\u0648|Andamento|\u0422\u0435\u043c\u043f|\u03a4\u03ad\u03bc\u03c0\u03bf|Time signature|Time|\u00dctemmutat\u00f3|" +
            "Artist|Band|Song|Title|Album|Year|Composer|Lyricist|words (?:and|&) music by|words (?:and|&) music|by|" +
            (foreignTimeLabels + keyLabels + artistLabels + writerLabels + composerLabels + lyricistLabels).sortedByDescending { it.length }
                .joinToString("|") { it.replace("(", "\\(").replace(")", "\\)") } + ")" +
            "$SPACES[:;]$SPACES(.+)$",
        RegexOption.IGNORE_CASE,
    )
    /** Whether [value] is names: a short one, or a list of short ones however long. */
    private fun isNames(value: String) = value.length <= MAX_NAMES || value.split(',', '/', '&').all { name -> name.trim().split(' ').size <= NAME_WORDS }

    private const val MAX_CREDITS = 4
    private val creditLabel = Regex(
        "(?:^|[\\s,;|])(?:composer|lyricist|" +
            (composerLabels + lyricistLabels).sortedByDescending { it.length }.joinToString("|") + ")$SPACES:",
        RegexOption.IGNORE_CASE,
    )

    /** What a site says behind the names it credits, a sentence of its own (`Dana Levi. Something wrong? Tell us.`); an initial ends in a full stop too. */
    private val sentenceAfterName = Regex("^(.*?\\p{L}{3})\\. (?:[^?!]*[?!].*|(?:[^ ]+ ){5,}[^ ]+)$")
    private const val MAX_NAMES = 80

    /** The longest value [sentenceAfterName] is looked for in, since it scans the rest of the line from every full stop. */
    private const val MAX_CREDIT = 300
    private const val NAME_WORDS = 4
    private val noAlbum = Regex("(?:no|f\u0103r\u0103|fara|sin|sem|sans|senza|ohne|bez|zonder|nincs) album", RegexOption.IGNORE_CASE)
    private val lyricsService = Regex(" Lyrics (?:powered|provided|licensed)(?: |$).*$", RegexOption.IGNORE_CASE)
    private val transposition = Regex(
        "^(Transposition|Transzpon\u00e1l\u00e1s|Transpunere|Transposici\u00f3n|Trasposizione|Transposi\u00e7\u00e3o|" +
            "Transpozycja|Transpozice|Transpoz\u00edcia|\u0422\u0440\u0430\u043d\u0441\u043f\u043e\u043d\u0443\u0432\u0430\u043d\u043d\u044f|Transpositie|\u0391\u03bb\u03bb\u03b1\u03b3\u03ae \u03c4\u03cc\u03bd\u03bf\u03c5|\u062a\u063a\u06cc\u06cc\u0631 \u06af\u0627\u0645|" +
            "\u05d8\u05e8\u05e0\u05e1\u05e4\u05d5\u05d6\u05d9\u05e6\u05d9\u05d4)$SPACES:$SPACES([+-]?[0-9]+)$",
        RegexOption.IGNORE_CASE,
    )
    private val unlabelledMetadata = Regex(
        "^(Capo|Capotraste|Cejilla|Kapodaster|Kapodastr|Capodastre|Kapo|Capodastru|Capotasto|\u05e7\u05d0\u05e4\u05d5|" +
            "Key of|Key|Hangnem|T\u00f3nina|Tonalidad|Tonart|Tonalit\u00e9|Tonalit\u00e0|Tonacja|Toonsoort|Tonalitate|\u05d8\u05d5\u05e0\u05dc\u05d9\u05d5\u05ea|" +
            "Tempo|Time|words (?:and|&) music by)\\s+(.+)$",
        RegexOption.IGNORE_CASE,
    )
    private val capoPreposition = Regex("^(?:on|at|na|no|en|in|im|am|auf|au|sur|al|pe|\u00e0|\u05e2\u05dc(?:\\s+\u05e9\u05e8\u05d9\u05d2)?|\u05d1\u05e9\u05e8\u05d9\u05d2)\\s+", RegexOption.IGNORE_CASE)
    private val romanNumerals = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI", "XII")
    private val romanCapo = Regex("^(XII|XI|X|IX|IV|V?I{1,3}|V)(?:\\s+(?:FRET|TRASTE|TASTO|BUND|BUNDSTAB))?$")
    /** A numeral of several letters is one before other words too (`II progu`), where a single one may be a word. */
    private val romanInSentence = Regex("^(XII|XI|IX|IV|VIII|VII|VI|III|II)\\s+\\p{L}")
    /** A fret with nothing after it but its ordinal's ending and the word for a fret, in the app's languages (`2nd fret`, `3. Bund`). */
    private val wholeCapo = Regex(
        "^(?:${ChordSheetSiteDetails.CAPO_UNIT}\\s+)?[0-9]+(?:[.\u00aa\u00ba\u00b0]|-?\\p{L}{1,3})?(?:\\s+${ChordSheetSiteDetails.CAPO_UNIT})?\\.?$",
        RegexOption.IGNORE_CASE,
    )
    private val openingFret = Regex("^(?:${ChordSheetSiteDetails.CAPO_UNIT}\\s+)?[0-9]", RegexOption.IGNORE_CASE)
    private val wholeTempo = Regex("^[0-9]+\\s*(?:BPM|b\\.\\s?p\\.\\s?m\\.?|/\\s?min\\.?|beats (?:per|a) minute)?$", RegexOption.IGNORE_CASE)
    private val meterAfterTempo = Regex("\\s[0-9]{1,2}/(?:2|4|8|16)(?![0-9])")
    private val number = Regex("[0-9]+")
    private val noCapo = Regex(
        "^(?:no|sin|senza|nincs|sem|ohne|kein|sans|f\u0103r\u0103|bez)\\s+(?:capo|capotraste|cejilla|capotasto|kapodaster|kapodastr|kapodastru|" +
            "capodastre|capodastru|kapo)$",
        RegexOption.IGNORE_CASE,
    )

    private const val OFF = "off"
    private val capoOff = Regex("^(?:${capoLabels.joinToString("|")})$SPACES:?$SPACES$OFF$", RegexOption.IGNORE_CASE)

    /**
     * A capo's value saying there is none, in the app's languages: a word of none, alone or before the capo's own name
     * (`No capo`, `Sem capotraste`, `Kein Kapodaster`), never any other words, which an unreadable value keeps as text.
     */
    internal val noCapoValue = Regex(
        "^(?:no|none|nincs|sin|senza|nessuno|ninguna|ninguno|sem|nenhum|nenhuma|ohne|kein|keiner|aucun|aucune|sans|\u017e\u00e1dn\u00fd|\u017caden|f\u0103r\u0103|fara|brak|bez|\u05dc\u05dc\u05d0|\u05d0\u05d9\u05df|-|\u2013|\u2014)" +
            "(?:\\s+(?:capo|capotraste|cejilla|capotasto|kapodaster|kapodastr|kapodastru|capodastre|capodastru|kapo|\u05e7\u05d0\u05e4\u05d5))?$",
        RegexOption.IGNORE_CASE,
    )

    /** The fields [ChordSheetSiteDetails] reads that a row of labelled values may hold besides the converter's own. */
    private val siteNames = setOf(ChordSheetSiteDetails.TUNING, ChordSheetSiteDetails.DETAIL)
    private val timeSignature = Regex("[0-9]+/[0-9]+")
    internal val timingNames = setOf("tempo", "time")
    private val labelGap = Regex("\\s{2,}")
    private val unlabelledTempo = Regex("^[0-9]+(?:\\s*BPM)?(?!\\s*[:/])\\b.*$", RegexOption.IGNORE_CASE)

    /** What [labelledRow] names a transposition, which no directive is written for. */
    internal const val TRANSPOSITION = "transposition"

    /** What [metadata] names a line saying the song is played without a capo, which is the default and is written as nothing. */
    internal const val NO_CAPO = "no capo"

    /** What [metadata] names a capo marked as one the chords are named as they sound over, `2 (chords as they sound)`. */
    internal const val CAPO_SOUNDING = "capo sounding"

    /** What [metadata] names a capo marked with the key of the shapes the chords under it are, `2 (Em shapes)`. */
    internal const val CAPO_SHAPES = "capo shapes"

    /** Every name [metadata] gives a capo. */
    private val capoNames = setOf("capo", CAPO_SOUNDING, CAPO_SHAPES, NO_CAPO)

    /** What [metadata] names a credit (`By:`), whose value may end in the year of the song. */
    internal const val CREDIT = "credit"

    /** What [metadata] names a credit of who wrote both words and music, read as [CREDIT] is; see [SongHeader.entries]. */
    internal const val WRITERS = "writers"
}
