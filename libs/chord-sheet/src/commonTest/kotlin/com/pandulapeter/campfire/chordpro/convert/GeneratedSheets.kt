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

import com.pandulapeter.campfire.chordpro.text.Graphemes
import kotlin.random.Random

/** A chord sung on the word at [word], [offset] characters in, or past the line's last word where [word] is their number. */
internal data class SungChord(val word: Int, val offset: Int, val name: String)

/** A line of a [GeneratedSheet]: its [words] with the [chords] over them, a row of chords alone where it has no words. */
internal data class SungLine(val words: List<String>, val chords: List<SungChord>)

/** A part of a [GeneratedSheet], [type] being the section its [label] opens, null where it is one that is only played or has none. */
internal data class SungPart(val label: String?, val type: String?, val lines: List<SungLine>)

/** The details over a song. [under] is a line right under the title that is not the artist, who then has a label of its own: a detail or a performer
 * with a label no reader knows, another name, a guest, a tuning, or a note on the song. */
internal data class SheetHeader(val title: String, val artist: String?, val key: String?, val capo: Int?, val tempo: Int?, val under: String? = null)

/** A song as a user means it, which [asRows], [asBehind], and [asBrackets] write the ways people paste one. */
internal data class GeneratedSheet(val header: SheetHeader, val parts: List<SungPart>) {

    /** How a sheet is laid out, whatever it says. */
    internal data class Layout(val spacing: Spacing, val hasTabs: Boolean, val indent: Int, val labelStyle: LabelStyle)

    /** The blank lines of a sheet: none, one between its parts, or one after every line and more between the parts. */
    internal enum class Spacing(val betweenParts: Int) { NONE(0), ONE(1), DOUBLE(3) }

    internal enum class LabelStyle(val write: (String) -> String) {
        PLAIN({ it }),
        COLON({ "$it:" }),
        BRACKETS({ "[$it]" }),
        CAPITALS({ it.uppercase() }),
    }

    /** The sheet with each row of chords over its syllables. */
    fun asRows(layout: Layout): String = written(layout) { line ->
        val indent = " ".repeat(layout.indent)
        val (row, lyric) = rowsOf(line)
        listOfNotNull(
            (indent + row).takeIf { line.chords.isNotEmpty() }?.let { if (layout.hasTabs) tabbed(it) else it },
            (indent + lyric).takeIf { line.words.isNotEmpty() },
        )
    }

    /**
     * The sheet with the chords of each line, all of them after its last word, in one column behind the words. A part of chords
     * alone stands there too or, where not [areRowsBehind], at the margin; a line of them among sung ones always does.
     */
    fun asBehind(layout: Layout, areRowsBehind: Boolean): String {
        val column = parts.maxOf { part -> part.lines.maxOf { columnsOf(it.words.joinToString(" ")) } } + BEHIND_GAP
        val rows = if (areRowsBehind) emptySet() else parts.filter { part -> part.lines.all { it.words.isEmpty() } }.flatMap { it.lines }.toSet()
        return written(layout) { line ->
            val chords = line.chords.joinToString("  ") { it.name }
            listOf(" ".repeat(layout.indent) + if (line in rows || line.chords.isEmpty()) line.words.joinToString(" ") + chords else line.words.joinToString(" ").let { it + " ".repeat(column - columnsOf(it)) } + chords)
        }
    }

    /** The sheet with its chords in brackets among the words. */
    fun asBrackets(layout: Layout): String = written(layout) { line -> listOf(" ".repeat(layout.indent) + bracketed(line)) }

    /** Whether the song starts within five lines of its title, which one with no type to tell it by is read from no further than. */
    fun isTitleClose(layout: Layout) = headerLines().size + maxOf(layout.spacing.betweenParts, 1) <= 5

    private fun headerLines() = listOfNotNull(
        header.title.ifEmpty { null },
        header.under,
        header.artist?.let { if (header.under == null && header.title.isNotEmpty()) it else "Artist: $it" },
        header.key?.let { "Key: $it" },
        header.capo?.let { "Capo: $it" },
        header.tempo?.let { "Tempo: $it" },
    )

    private fun written(layout: Layout, write: (SungLine) -> List<String>) = buildList {
        addAll(headerLines())
        repeat(maxOf(layout.spacing.betweenParts, 1)) { add("") }
        parts.forEachIndexed { index, part ->
            if (index > 0) repeat(layout.spacing.betweenParts) { add("") }
            val lines = listOfNotNull(part.label?.let(layout.labelStyle.write)) + part.lines.flatMap(write)
            lines.forEachIndexed { at, line ->
                if (at > 0 && layout.spacing == Spacing.DOUBLE) add("")
                add(line)
            }
        }
    }.joinToString("\n")

    companion object {
        /** The chord row and the lyric of [line], a word moved right where the chords before it need the room. */
        private fun rowsOf(line: SungLine): Pair<String, String> {
            val row = StringBuilder()
            val lyric = StringBuilder()
            fun offsetOf(chord: SungChord) = columnsOf(line.words.getOrElse(chord.word) { "" }.take(chord.offset))
            for (word in 0..line.words.size) {
                val chords = line.chords.filter { it.word == word }
                if (word > 0) lyric.append(' ')
                if (chords.isNotEmpty() && row.isNotEmpty()) while (columnsOf(lyric) + offsetOf(chords.first()) < row.length + CHORD_GAP) lyric.append(' ')
                val start = columnsOf(lyric)
                chords.forEach { chord ->
                    // A row of chords alone, and chords after the last word, stand apart from each other as typed.
                    val column = if (word == line.words.size) maxOf(start, if (row.isEmpty()) 0 else row.length + TRAILING_GAP) else start + offsetOf(chord)
                    while (row.length < column) row.append(' ')
                    row.append(chord.name)
                }
                line.words.getOrNull(word)?.let(lyric::append)
            }
            return row.toString() to lyric.toString().trimEnd()
        }

        /** [row] with each gap that reaches a tab stop typed as tabs. */
        private fun tabbed(row: String) = buildString {
            var column = 0
            for (chord in Regex("\\S+").findAll(row)) {
                var stop = (column / TAB_WIDTH + 1) * TAB_WIDTH
                while (stop <= chord.range.first) {
                    append('\t')
                    column = stop
                    stop += TAB_WIDTH
                }
                repeat(chord.range.first - column) { append(' ') }
                append(chord.value)
                column = chord.range.last + 1
            }
        }

        private fun bracketed(line: SungLine) = (0..line.words.size).joinToString(" ") { word ->
            val text = line.words.getOrElse(word) { "" }
            val chords = line.chords.filter { it.word == word }
            if (text.isEmpty()) chords.joinToString(" ") { "[${it.name}]" } else buildString {
                var from = 0
                chords.forEach { chord ->
                    append(text, from, chord.offset).append("[${chord.name}]")
                    from = chord.offset
                }
                append(text, from, text.length)
            }
        }.trimEnd()

        private const val TAB_WIDTH = 8
        private const val CHORD_GAP = 2
        private const val TRAILING_GAP = 3
        private const val BEHIND_GAP = 6
    }
}

/** How many columns [text] takes where every letter is as wide, as whoever sets chords over it sees it: a mark none, and a wide letter two. */
private fun columnsOf(text: CharSequence): Int {
    val line = text.toString()
    var columns = 0
    var index = 0
    while (index < line.length) {
        val end = Graphemes.clusterEnd(line, index)
        columns += Graphemes.clusterWidth(line, index, end)
        index = end
    }
    return columns
}

/** What the songs of a language are written with: words, among them ones that are chord names too, and labels as its sheets print them. */
private class SheetLanguage(words: String, chordLike: String, val verse: String, val chorus: String, val bridge: String, val intro: String, val outro: String) {
    val words = words.split(' ')
    val chordLike = chordLike.split(' ')

    /** The [words] no reader could take for a chord. */
    val plain = this.words.filter { word -> this.chordLike.none { it.equals(word, ignoreCase = true) } }
}

private val languages = listOf(
    SheetLanguage("the river runs over my heart tonight and we were walking home through falling snow with nothing left to say morning light", "A Am a Add I Me So Do", "Verse", "Chorus", "Bridge", "Intro", "Outro"),
    SheetLanguage("und wir gehen durch die Nacht nach Hause wenn der Regen leise auf das alte Dach und keiner mehr singt", "Es Am As Da Du", "Strophe", "Refrain", "Bridge", "Intro", "Outro"),
    SheetLanguage("la nuit tombe encore sur nos maisons quand le vent chante doucement dans les arbres je pense toujours", "La Do Si A Mi Ce", "Couplet", "Refrain", "Pont", "Intro", "Outro"),
    SheetLanguage("la noche cae sobre el camino cuando vuelvo cantando contigo hasta que salga otra vez aquella luna", "La Si Mi A Sol E", "Verso", "Coro", "Puente", "Intro", "Final"),
    SheetLanguage("messze hol a folyó mellett szelek járnak minden este hazafelé indulok veled együtt énekelve", "A Ha De Add E Be", "Versszak", "Refrén", "Átkötés", "Előjáték", "Utójáték"),
    SheetLanguage("quando la notte scende piano sopra le case del paese torno sempre cantando questa vecchia canzone", "La Si Mi A E Do", "Strofa", "Ritornello", "Ponte", "Intro", "Finale"),
    SheetLanguage("quando a noite chega devagar sobre as ruas da cidade volto sempre cantando aquela velha saudade", "A E Mi As Do", "Verso", "Refrão", "Ponte", "Intro", "Final"),
    SheetLanguage("kiedy noc zapada cicho nad starym miastem wracamy razem do domu przez pola i las śpiewając", "A Do Ale Go", "Zwrotka", "Refren", "Bridge", "Intro", "Koniec"),
    SheetLanguage("když noc padá tiše nad starým městem jdeme spolu domů přes pole zpívám dál tuhle píseň", "A Do Ale Ach", "Sloka", "Refrén", "Bridge", "Předehra", "Dohra"),
    SheetLanguage("коли ніч лягає тихо над старим містом ми йдемо разом додому через поле співаючи", "А Ми До Де", "Куплет", "Приспів", "Бридж", "Вступ", "Кода"),
    SheetLanguage("όταν νύχτα πέφτει σιγά πάνω στην παλιά πόλη γυρίζουμε μαζί σπίτι τραγουδώντας ξανά", "Α Με Να Θα", "Κουπλέ", "Ρεφρέν", "Γέφυρα", "Εισαγωγή", "Φινάλε"),
    // Songs of scripts the app has no language of, whose sheets are headed in English; their words are of marks and wide letters.
    // Those of marks sing none that is a chord: the space before one would be measured as the gap [sheetBehind] speaks of.
    SheetLanguage("밤하늘의 별들이 조용히 내려와 우리의 노래를 들으며 천천히 춤추네 그대와 함께 걸어가는 바닷가", "A So Do Oh", "Verse", "Chorus", "Bridge", "Intro", "Outro"),
    SheetLanguage("よぞらの ほしたちが しずかに おりてきて ぼくらの うたを きいている あなたと 海辺を 歩いてゆく", "A Do So Oh", "Verse", "Chorus", "Bridge", "Intro", "Outro"),
    SheetLanguage("कहानी तुम्हारी रातों में गूंजती रहती मेरे साथ चलो नदिया किनारे प्यार की धीमी धुन", "हो आ ओ रे", "Verse", "Chorus", "Bridge", "Intro", "Outro"),
    SheetLanguage("คืนนี้ ดวงดาว ส่องแสง ลงมา ฟังเพลง ของเรา เดินไป ด้วยกัน ริมทะเล ที่รัก", "โอ้ นะ ลา เอ", "Verse", "Chorus", "Bridge", "Intro", "Outro"),
)

/** Words that are chord names too, in small letters. */
private val namesSung = languages.flatMap { it.chordLike }.map(String::lowercase).toSet() + setOf("re", "em")

/** Sung lines that open as a detail, a heading, or a site's own words do. */
private val misleading = listOf(
    "Key of my heart", "Time after time", "Capo di tutti", "By the rivers of Babylon", "Chorus of angels singing", "Bridge over troubled water",
    "Intro to loving you", "Words by the window", "Title of the story", "Artist of my own life", "Verse by verse we go", "End of the road", "Play it again", "Repeat after me now",
    "Written by the sea", "Copyright of my soul", "Tempo of the city", "Do Re Mi we sing", "A Am I home", "Em and Bea went away", "Add a little love", "Solo in the dark", "Final call for love",
).map { it.split(' ') }

/** The chords of a key, some of them written with what sheets write behind and under a name. */
private val keys = listOf(
    "G Am7 Bm C D7 Em D/F# Cadd9 Gmaj7 Dsus4", "C Dm Em F G Am G/B Fmaj7 G7 Asus2", "D Em7 F#m G A7 Bm A/C# Gadd9 Asus4 Dmaj7",
    "A Bm7 C#m D E F#m E/G# Dmaj7 E7 Aadd9", "Em D C Bm Am7 G B7 Cmaj7 F#m7b5 Em/D", "F Gm Am Bb C7 Dm C/E Bbmaj7 Fsus4 F6",
    "Bb Cm7 Dm Eb F Gm F/A Ebmaj7 F7 Bbadd9", "Cm Ab Eb Bb Fm G7 Bb/D Abmaj7 Cm7 Gsus4", "E F#m7 G#m A B C#m B/D# Amaj7 B7 Esus4",
).map { it.split(' ') }

/** The same for [sheetBehind], a minor being its small letter. */
private val behindKeys = listOf("a e C G F d", "e a G D C E", "d g F C A a", "G D e C a E").map { it.split(' ') }

internal fun Random.sheet(isLabelled: Boolean = nextInt(3) != 0): GeneratedSheet {
    val language = languages.random(this)
    val key = keys.random(this).shuffled(this).take(nextInt(4, 9))
    val labels = if (isLabelled) nextInt(1, 3) else 0
    val hasNumbers = nextBoolean()
    fun label(name: String, type: String?, isOften: Boolean = true) = (if (labels == 0 || labels == 1 && !isOften) null else name) to type
    fun sung(lines: Int) = List(lines) { sungLine(language, key) }.let { sung ->
        // The first line carries its chords, as a sheet's do, since a part with none is prose to any reader.
        listOf(sung.first().let { if (it.chords.isEmpty()) it.copy(chords = chordsOver(it.words, key).ifEmpty { listOf(SungChord(0, 0, key.first())) }) else it }) + sung.drop(1)
    }
    val chorus = sung(nextInt(2, 5)).let { if (nextInt(3) == 0) it + it.last() else it }
    val parts = buildList {
        fun part(label: Pair<String?, String?>, lines: List<SungLine>) = add(SungPart(label.first, label.second.takeIf { label.first != null }, lines))
        if (nextInt(3) == 0) part(label(language.intro, null), List(nextInt(1, 3)) { chordRow(key) })
        repeat(nextInt(2, 4)) { verse ->
            part(label(if (hasNumbers) "${language.verse} ${verse + 1}" else language.verse, "verse", isOften = false), sung(nextInt(3, 6)))
            if (verse == 0 || nextInt(4) != 0) part(label(language.chorus, "chorus"), chorus)
        }
        if (nextInt(3) == 0) part(label(language.bridge, "bridge"), sung(nextInt(2, 4)))
        // A sheet with no row of several chords is as likely a poem with a letter over some of its lines.
        if (nextInt(3) == 0 || none { part -> part.lines.any { it.chords.size > 1 } }) part(label(language.outro, null), listOf(chordRow(key)))
    }
    val title = List(nextInt(1, 4)) { language.words.filter { it.length > 3 }.random(this) }.joinToString(" ") { word -> word.replaceFirstChar(Char::uppercaseChar) }
    val header = SheetHeader(title, "John Smith".takeIf { nextBoolean() }, key.first { '/' !in it }.takeWhile { it in "ABCDEFGb#m" }.takeIf { nextInt(3) == 0 }, nextInt(1, 6).takeIf { nextInt(3) == 0 }, nextInt(60, 180).takeIf { nextInt(4) == 0 })
    val under = listOf("Genre: Folk", "Recorded: 1972", "Anno d'uscita: 1972", "The Invented Band", "feat. Sam Ray", "Tuning: DADGAD", "(Live Version)", "Künstler: Sam Ray", "Sänger: Sam Ray", "Vocals: Sam Ray", "Cantante: Sam Ray", "Grupo: Sam Ray", "Zenekar: Sam Ray", "Zpěvák: Sam Ray", "Гурт: Sam Ray").random(this).takeIf { header.artist != null && nextInt(3) == 0 }
    return GeneratedSheet(header.copy(under = under), parts)
}

/**
 * A song whose chords stand behind its words, the minors in small letters as Polish and Czech books write them, and an
 * interlude before some of its parts. Where a sheet sets no blank line between its parts ([spacing]), a row right over a verse
 * of one line is as likely that line's own chords, so there every verse is longer, and no line without chords is among its first two.
 * One with a blank line after every line has longer verses too, and no lines of chords alone inside them, or too few of its
 * blank lines show that they only space it.
 */
internal fun Random.sheetBehind(spacing: GeneratedSheet.Spacing): GeneratedSheet {
    // Of letters that carry no marks: the width of a gap is told by the letters of its line, and a mark is counted as one.
    val sheet = generateSequence { sheet() }.first { sheet -> sheet.parts.none { part -> part.lines.any { line -> line.words.any(::hasMarks) } } }
    val key = behindKeys.random(this)
    fun chords(count: Int, at: Int) = key.shuffled(this).take(count).map { SungChord(at, 0, it) }
    val interlude = SungPart(label = null, type = null, lines = listOf(SungLine(emptyList(), chords(4, 0))))
    val hasInterludes = nextBoolean()
    val isShort = hasInterludes && spacing == GeneratedSheet.Spacing.ONE && nextInt(3) == 0
    val canWrap = spacing == GeneratedSheet.Spacing.ONE || spacing == GeneratedSheet.Spacing.NONE && !hasInterludes
    return sheet.copy(
        parts = sheet.parts.flatMapIndexed { index, part ->
            if (part.lines.any { it.words.isEmpty() }) return@flatMapIndexed listOf(part.copy(lines = interlude.lines))
            val lines = part.lines.mapIndexed { at, line ->
                val count = nextInt(1, 4)
                // Small letters alone (`a e`) are as likely words, so a part opens with a major among its chords.
                val opening = key.first { it.first().isUpperCase() }
                line.copy(
                    chords = when {
                        at == 0 -> (chords(count, line.words.size).filter { it.name != opening } + SungChord(line.words.size, 0, opening)).let { if (it.size > 1) it else chords(key.size, line.words.size) }
                        at > 1 && nextInt(6) == 0 -> emptyList()
                        else -> chords(count, line.words.size)
                    },
                )
            }
            // More chords than a line has room for, under one that is not the first, and maybe the stanza's last. Over a line
            // with no chords of its own they are as likely that line's, and rows right over half the lines are as likely theirs.
            val wrappedAt = (1..lines.lastIndex).filter { lines.getOrNull(it + 1)?.chords?.isEmpty() != true }.randomOrNull(this)
                ?.takeIf { lines.size > 2 && canWrap && nextInt(3) == 0 }
            val wrapped = lines.flatMapIndexed { at, line -> listOfNotNull(line, SungLine(emptyList(), chords(nextInt(2, 4), 0)).takeIf { at == wrappedAt }) }
            listOfNotNull(interlude.takeIf { hasInterludes && index > 0 && nextInt(3) != 0 }, part.copy(lines = if (isShort && part.type != "chorus") lines.take(1) else wrapped))
        },
    )
}

private fun hasMarks(word: String) = word.any { it.category == CharCategory.NON_SPACING_MARK }

/** Verses of one line each, with a chorus of one among them. */
internal fun Random.hymn(): GeneratedSheet {
    val language = languages.random(this)
    val key = keys.random(this)
    fun line() = sungWords(language).let { SungLine(it, chordsOver(it, key).ifEmpty { listOf(SungChord(0, 0, key.first())) }) }
    val verses = List(nextInt(4, 9)) { SungPart(label = null, type = null, lines = listOf(line())) }
    val at = nextInt(1, verses.size)
    return GeneratedSheet(SheetHeader("Riverlight", null, null, null, null), verses.take(at) + SungPart(language.chorus, "chorus", listOf(line())) + verses.drop(at))
}

internal fun Random.layout() = GeneratedSheet.Layout(
    spacing = GeneratedSheet.Spacing.entries.random(this),
    hasTabs = nextInt(4) == 0,
    indent = if (nextInt(6) == 0) nextInt(1, 5) else 0,
    labelStyle = GeneratedSheet.LabelStyle.entries.random(this),
)

private fun Random.sungLine(language: SheetLanguage, key: List<String>): SungLine {
    val words = if (nextInt(12) == 0) misleading.random(this) else sungWords(language).mapIndexed { index, word -> if (index == 0) word.replaceFirstChar(Char::uppercaseChar) else word }
    return SungLine(words, if (nextInt(6) == 0) emptyList() else chordsOver(words, key))
}

/**
 * Words of a line, those that are chord names too written small past its start but for one in four, and fewer than the others:
 * a line of nothing but names (`A Do E`) is as likely a row of chords to any reader.
 */
private fun Random.sungWords(language: SheetLanguage): List<String> {
    val count = if (nextInt(8) == 0) nextInt(1, 3) else nextInt(3, 9)
    val chordLike = List(nextInt(count) / 2) { language.chordLike.random(this).let { if (nextInt(4) == 0) it else it.lowercase() } }
    return (chordLike + language.plain.filter { it.length > 2 }.random(this) + List(count - chordLike.size - 1) { language.plain.random(this) }).shuffled(this)
}

/**
 * Chords over [words]: on a word's first letter or two and more into it, since one column in is read as the word's start
 * (a row typed by hand is often one off), and now and then one after the last word.
 */
private fun Random.chordsOver(words: List<String>, key: List<String>) = buildList {
    var start = 0
    var end = 0
    words.forEachIndexed { index, word ->
        // A name behind the room the chords before it need (`Chante encore    la`) is as likely a chord behind the words.
        if (nextInt(3) == 0 && (start >= end || word.lowercase() !in namesSung)) {
            // Never inside a letter and its marks, where no chord can be sung.
            val syllables = (2 until word.length).filter { Graphemes.clusterStart(word, it) == it && columnsOf(word.take(it)) >= 2 }
            val chord = SungChord(index, if (word.length > 4 && syllables.isNotEmpty() && nextInt(3) == 0) syllables.random(this@chordsOver) else 0, key.random(this@chordsOver))
            val offset = columnsOf(word.take(chord.offset))
            start = maxOf(start, end - offset)
            end = start + offset + chord.name.length + 2
            add(chord)
        }
        start += columnsOf(word) + 1
    }
    if (nextInt(8) == 0) add(SungChord(words.size, 0, key.random(this@chordsOver)))
}

private fun Random.chordRow(key: List<String>) = SungLine(emptyList(), List(nextInt(2, 6)) { SungChord(0, 0, key.random(this)) })
