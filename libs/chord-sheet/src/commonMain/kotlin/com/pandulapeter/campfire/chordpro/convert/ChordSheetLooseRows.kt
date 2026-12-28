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
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.furniture
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isBareLatinNote
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isCharacterColumns
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isLatinChordBeyondNote
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isPositioned
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isSign
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChord
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowChordName
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.rowTokens
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.tokens
import com.pandulapeter.campfire.chordpro.model.Chord
import com.pandulapeter.campfire.chordpro.syntax.ChordProRowMarks
import com.pandulapeter.campfire.chordpro.text.findAllInOnePass

/**
 * Rows of chords typed with more than chords on them: signs round or between the names (`(Dm F C)`, `Am · G`, `C=F`,
 * `G. D`, `Am > C`), a count stuck to a brace (`}x2`), a remark stuck to a chord (`G(strum)`), names run together
 * (`AmAmG`, or `sim7LA` in a song spelled so), another chord in brackets behind one (`C(G)`), or the song's number in
 * front. Each is rewritten as the plain row it stands for before anything else reads the song, so that no later rule meets
 * the signs; the names a song spells its own way ([ChordSheetSpellings]) are written the usual one in the same pass.
 *
 * Two of the row's words have to be chords. Where every other one is accounted for, the sheet's rows need only show a fuller
 * name than a letter or a note somewhere; a word nothing accounts for (`Am7   G   riff`) is a doubt, which the row has to
 * outweigh ([outweighsDoubts]) and which stays at its place as a remark. Names run together are not counted, being as likely
 * a word (`DMCA`, `Da Capo`), but for Latin ones typed as no word is (`sim7LA`) in a song spelled so.
 */
internal object ChordSheetLooseRows {

    /**
     * A row as it is to be written, each word where the one it was read from stands, with how many [chords] it surely holds.
     * Of [others], each a chord and the one in brackets behind it, the second is written so too, in the pair of its own.
     * The [doubts] are the ones of its words nothing accounts for, as they were typed.
     */
    internal class Row(val words: List<Token>, val chords: Int, val others: List<Pair<Token, Token>>, val doubts: List<Token>, val isChanged: Boolean)

    /** How a song of [lines] spells its names, by itself or, where it does not show it, by what its book ([writing]) or its page ([isPageOfH]) says; null for the usual way. */
    fun spellingOf(lines: List<Rendered>, writing: ChordSheetWriting? = null, isPageOfH: Boolean = false): ChordSheetSpelling? {
        val shown = if (writing == null) ChordSheetSpellings.of(lines) else writing.spellingOf(lines)
        return if (ChordSheetFlatB.isFlatIn(lines, isBookOfH = writing?.isOfH == true, isPageOfH = isPageOfH)) ChordSheetSpellings.withFlatB(shown) else shown
    }

    /** [lines], a song's in its [spelling], with its rows written plainly; [writing] is what its book says of them where the song does not. */
    fun tidied(lines: List<Rendered>, writing: ChordSheetWriting? = null, spelling: ChordSheetSpelling? = spellingOf(lines, writing)): List<Rendered> {
        val texts = lines.map { line -> line.text.takeIf { isReadable(line) } }
        val spellings = lines.map { spelling ?: if (it.isBehindWords) ChordSheetSpellings.any else null }
        val firstRead = texts.mapIndexed { index, text -> text?.let { read(it, spelling = spellings[index]) } }
        val isMinusMinor = isMinusMinor(firstRead, writing)
        val rows = if (isMinusMinor) texts.mapIndexed { index, text -> text?.let { read(it, isMinusMinor = true, spelling = spellings[index]) } } else firstRead
        val names = rows.flatMap { it?.words.orEmpty() }.map { it.text }.filter { rowChord(it) }
        val isLatin = names.any(::isLatinChordBeyondNote) || writing?.isLatin == true
        val hasFullerNames = names.any { !isBare(it) }
        val isSecondKey = isSecondKey(rows.flatMap { it?.others.orEmpty() })
        // Chords printed among or behind the words of their line (`Am down the C road`) leave no row of doubts to read.
        val hasRowsOverWords = rows.indices.any { index ->
            (rows[index]?.chords ?: 0) > 1 && !lines[index].isBehindWords && rows.getOrNull(index + 1) == null && lines.getOrNull(index + 1)?.let { LineFeatures.isSung(it.text) } == true
        }
        fun holdsChords(line: Rendered) = tokens(line.text).any { it.text.first() in OPENING && rowChord(it.text.trim('(', ')', '[', ']')) }
        fun doubted(index: Int) = lines[index].takeIf { hasRowsOverWords && it.row == null && texts[index] != null && !it.hasInlineChords && lines.getOrNull(index + 1)?.let(::holdsChords) != true }?.let { line ->
            val isUnderRow = rows.getOrNull(index - 1) != null && lines.getOrNull(index + 1)?.let { rows[index + 1] == null && LineFeatures.isSung(it.text) } != true
            read(line.text, isMinusMinor, keepsDoubts = true, spellings[index])?.takeIf { outweighsDoubts(it, line, times = if (isUnderRow) 4 else 2) && !isDetail(line) }
        }
        return lines.mapIndexed { index, line ->
            val row = (rows[index] ?: doubted(index))?.takeIf { it.isChanged } ?: return@mapIndexed line
            val isPlainRow = line.row != null
            if (isPlainRow && spellings[index] == null && !isMinusMinor) return@mapIndexed line
            val chords = row.words.filter { rowChord(it.text) }
            // A name that is a word as well is asked after as it is written, before its spelling is changed.
            val written = chords.map { line.text.substring(it.index, it.end) }
            val areNotes = written.all { isBareLatinNote(it.trim { sign -> !sign.isLetter() && sign != '#' }.replaceFirstChar(Char::uppercaseChar)) }
            val areSyllables = areNotes && written.all { it.first().isLowerCase() }
            // Where the book names its chords so, a syllable alone on its line is one too, but never one sung over and over.
            val isNamed = spelling != null && writing?.isLatin == true
            if (areSyllables && !line.isBehindWords && !(if (chords.size > 1) (isNamed || isPositioned(chords)) && written.distinct().size > 1 else isNamed || line.text.startsWith(' '))) return@mapIndexed line
            val isLone = row.chords == 1 && row.words.size == 1 && spelling != null && if (rows.getOrNull(index + 1) == null) {
                lines.getOrNull(index + 1)?.text?.isNotBlank() == true
            } else {
                // Between rows a name that is no word is one too, where it would be taken for the lyric of the row above it.
                !isBareLatinNote(chords.single().text) && !ChordSheetSpellings.isWordLike(written.single())
            }
            val isShown = when {
                isPlainRow || line.isBehindWords || row.words.any { it.text in joiningSevenths } -> true
                // Names joined in pairs and nothing else are a legend (`H = B`).
                '=' in line.text && chords.size == line.text.count { it == '=' } * 2 -> false
                // One syllable written two ways is sung twice, but a figure makes it another chord (`re  RE7`).
                areNotes -> isLatin && (row.doubts.isEmpty() || isPositioned(row.words)) && written.distinctBy { name -> name.lowercase().filter(Char::isLetterOrDigit) }.size > 1
                else -> hasFullerNames || chords.any { !isBare(it.text) }
            }
            // One chord with a mark behind it (`B  (2x)`) is written as its song's others are, and one line of a lone `Lá...` kept.
            val isRespelled = isPlainRow && written != chords.map { it.text }
            val isValue = index > 0 && isLabelled(lines[index - 1], lines.getOrNull(index + 1)?.takeIf { rows[index + 1] == null })
            if (!isLone && !line.isBehindWords && (row.chords < 2 && !isRespelled || !isShown || isValue)) return@mapIndexed line
            val words = if (isSecondKey) row.words - row.others.map { it.second }.toSet() else row.words
            line.rewritten(words).copy(remarks = row.doubts.map { line.positions[it.index]..line.positions[it.end - 1] }).takeIf { it.row != null } ?: line
        }
    }

    /**
     * Whether the [row] read from [line] is one of chords for all its doubts. Short figures alone (`Do  /4  Sol`) are no lyric.
     * Beside a word, so many [times] as many of its words are chords typed with a capital (more right under a row and over no
     * words, where a lyric stands, and between single spaces), two different ones at least, and it looks as rows do: a name
     * of more than a letter or a note is among them, or two words stand columns apart, a letter being a word too (`E A te`).
     * Two words before its first chord are a lyric with its chords behind it, and two chords may stand in a title (`A mill Hm`).
     */
    private fun outweighsDoubts(row: Row, line: Rendered, times: Int): Boolean {
        val doubts = row.doubts.filter { it.text.length > 3 || it.text.any(Char::isLetter) }
        val chords = row.words.filter { rowChord(it.text) && line.text.substring(it.index, it.end).first(Char::isLetter).isUpperCase() }
        val isSpaced = isPositioned(tokens(line.text))
        val isFuller = chords.any { !isBare(it.text) }
        if (doubts.isEmpty()) return isSpaced || isFuller
        return chords.size >= doubts.size * (if (isSpaced) times else 4) && chords.distinctBy { it.text }.size > 1 && row.words.takeWhile { !rowChord(it.text) }.count { it in doubts } < 2 &&
            (isFuller && (isSpaced || chords.size > 2) || isSpaced && isCharacterColumns(line))
    }

    private fun isDetail(line: Rendered) = line.isDetail || line.metadata != null || ChordSheetMetadata.labelledRow(line.text, isHeader = true) != null

    /**
     * Whether a row between the line [above] it and the one [below] it, null for another row or none, is the value of a
     * label (`Keys to try:`) rather than played: one over sung words is played, whatever the line above it leads to
     * (`Then he said:`), but for a list of the chords the song uses.
     */
    private fun isLabelled(above: Rendered, below: Rendered?): Boolean {
        if (!above.text.trimEnd().endsWith(':') || above.heading != null) return false
        val isSungOver = below != null && LineFeatures.isSung(below.text) && below.heading == null && below.metadata == null
        return !isSungOver || ChordSheetChordList.isLabel(above.text)
    }

    /** Whether [rows] mark their minor chords with a minus, or where they mark none at all, whether their book does ([writing]). */
    internal fun isMinusMinor(rows: List<Row?>, writing: ChordSheetWriting? = null): Boolean {
        val names = rows.flatMap { it?.words.orEmpty() }.map { it.text }.filter { rowChord(it) }
        // In a song that marks its minors with an `m` or a small letter, a minus is a dash.
        val minors = names.count(minorName::containsMatchIn)
        if (minors == 0 && writing?.isMinusMinor == true) return true
        val attached = names.count { it.endsWith('-') }
        return attached + (if (minors == 0) detachedMinuses(rows.mapNotNull { it?.words }, areLettersMarked = attached > 0) else 0) > maxOf(1, minors)
    }

    /**
     * How many of [rows] names have a minus one space after them and the next name further off (`FA# -    SI`), or none where
     * the song's rows set a dash between two names (`G - C`) or after a fuller one (`D7 -`), which marks no minor. After a
     * letter it is as likely a chord held (`C    G -`), and counts only where the song's [areLettersMarked] with one stuck to them too.
     */
    private fun detachedMinuses(rows: List<List<Token>>, areLettersMarked: Boolean): Int {
        var minuses = 0
        rows.forEach { words ->
            for (index in 1..words.lastIndex) {
                val (name, dash) = words[index - 1] to words[index]
                if (dash.text != "-" || !rowChord(name.text) || name.text.endsWith('-')) continue
                if (!isBare(name.text)) return 0
                val next = words.getOrNull(index + 1)
                val isDetached = dash.index == name.end + 1 && (next == null || next.index - dash.end > 1)
                if (!isDetached && next != null) return 0
                if (isDetached && (areLettersMarked || isBareLatinNote(name.text))) minuses++
            }
        }
        return minuses
    }

    /**
     * Whether the second chord of each of a song's [pairs] is the first one in another key, one distance away throughout
     * and between two different chords at least, which the app's own transposing gives back. Otherwise the second is an
     * alternative or an optional chord the sheet alone knows of.
     */
    private fun isSecondKey(pairs: List<Pair<Token, Token>>): Boolean {
        val chords = pairs.map { (first, second) -> (chordOf(first) ?: return false) to (chordOf(second) ?: return false) }
        if (chords.distinct().size < 2) return false
        val distance = chords.first().let { (first, second) -> (second.root - first.root).mod(SEMITONES) }
        return distance != 0 && chords.all { (first, second) -> first.moved(distance) == second }
    }

    private fun chordOf(word: Token): Chord? = rowChordName(word.text).removeSurrounding("(", ")").let { ChordProChords.parse(ChordProChordNames.latinExpanded(it) ?: it) }

    private fun Chord.moved(distance: Int) = copy(root = (root + distance) % SEMITONES, bass = bass?.let { (it + distance) % SEMITONES })

    internal fun isReadable(line: Rendered) = line.bidi == null && !line.isMarginLabel && line.text.isNotBlank() && line.heading == null

    /**
     * [text] as a row of chords, with the names [spelling] knows written the usual way, or null where a word of it is none,
     * unless it [keepsDoubts]: then only a label's colon, a tab's dashes, or a bracket never closed says it is no row.
     * [isMinusMinor] is a song that writes its minor chords with a minus.
     */
    internal fun read(text: String, isMinusMinor: Boolean = false, keepsDoubts: Boolean = false, spelling: ChordSheetSpelling?): Row? {
        val source = text.replace('\u00a6', '|')
        // Chords joined by arrows pointing left are played from the right, which their order alone would no longer say.
        if (source.any { it in LEFT_ARROWS } && leftArrow.findAllInOnePass(source).any { chordsIn(Token(it.groupValues[1], 0), spelling) != null }) return null
        val typed = tokens(source)
        val words = joined(if (isMinusMinor && spelling != null) typed.flatMap { minusParted(it, spelling) } else typed, spelling, isMinusMinor, keepsDoubts).toMutableList()
        val isBarred = words.any { it.text.startsWith('|') || it.text.endsWith('|') }
        val row = mutableListOf<Token>()
        val others = mutableListOf<Pair<Token, Token>>()
        val doubts = mutableListOf<Token>()
        var chords = 0
        var isAfterPlainChord = false
        var index = 0
        while (index < words.size) {
            val word = words[index]
            // A string of a tab (`D-----`) is no chord held.
            if (word.text.length > LONGEST_WORD || word.text.first().isLetter() && word.text.startsWith("---", startIndex = 1)) return null
            val wasAfterPlainChord = isAfterPlainChord
            isAfterPlainChord = false
            val bare = bare(word)
            when {
                furniture(word.text) -> row += word
                word.text.none(Char::isLetterOrDigit) -> if (':' in word.text || isBarred && "---" in word.text) return null
                // A seventh joining the chord before it (`DO -7   FA`) is said as the sheet says it, and proves the row as a chord does.
                "(${word.text})" in joiningSevenths && row.lastOrNull()?.let { rowChord(it.text) } == true -> {
                    row += word.copy(text = "(${word.text})")
                    chords++
                }
                word.text.first() == '/' && figure.matches(word.text) && row.lastOrNull()?.let { rowChord(it.text) } == true -> row += word.copy(text = "(${word.text})")
                index == 0 && words.size > 2 && word.text.first().isDigit() && songNumber.matches(word.text) -> row += word.copy(text = "(${word.text})")
                bare != null && ChordProRowMarks.isRepeatCount(bare.text) -> row += if (word.text == bare.text || word.text == "(${bare.text})") word else bare.copy(text = "(${bare.text})")
                word.text.uppercase().filter(Char::isLetterOrDigit) == "NC" -> row += word.copy(text = "N.C.")
                wasAfterPlainChord && isInSquareBrackets(word.text) && bare != null && nameOf(bare.text, spelling) != null -> {
                    val other = word.copy(text = "((${nameOf(bare.text, spelling)}))")
                    others += row.last() to other
                    row += other
                }
                else -> {
                    val read = chordsIn(word, spelling)
                    if (read != null && (read.counted > 0 || !keepsDoubts)) {
                        row += read.names
                        chords += read.counted
                        isAfterPlainChord = word.text.none { it in "([{" }
                    } else if ('(' !in word.text) {
                        // Written apart, the chord a name's part belongs to would be another one than is played (`Do   #m`, `Sol/  Fa#`).
                        val isPart = index > 0 && isPartOf(words[index - 1], word, spelling) || word.text.endsWith('/')
                        if (!keepsDoubts || isPart || ':' in word.text || ChordSheetInlineBrackets.holdsChord(word.text) || "--" in word.text || doubts.size > words.size / 2) return null
                        row += word
                        doubts += word
                    } else {
                        val opening = word.text.indexOf('(')
                        val end = (index until minOf(words.size, index + ChordSheetChordWords.LONGEST_REMARK)).firstOrNull { words[it].text.indexOf(')', startIndex = if (it == index) opening else 0) >= 0 } ?: return null
                        if (opening > 0) {
                            val head = chordsIn(Token(word.text.substring(0, opening), word.index), spelling) ?: return null
                            row += head.names
                            chords += head.counted
                        }
                        val start = word.index + opening
                        // A chord stuck behind the bracket (`Dm(V)Em`) is a word of its own.
                        val closing = words[end].text.lastIndexOf(')').let { last -> if (end > index) last else word.text.indexOf(')', opening) }
                        if (closing < words[end].text.lastIndex) {
                            val whole = words[end]
                            words[end] = Token(whole.text.substring(0, closing + 1), whole.index)
                            words.add(end + 1, Token(whole.text.substring(closing + 1), whole.index + closing + 1))
                        }
                        val remark = source.substring(start, words[end].end)
                        val names = tokens(remark).map { inner -> if (furniture(inner.text)) emptyList() else chordsIn(inner, spelling)?.names }
                        if (names.any { it == null } || names.all { it.isNullOrEmpty() }) {
                            row += Token(remark, start)
                        } else {
                            if (opening == 0) return null
                            val chord = row.last()
                            for (name in names.flatMap { it.orEmpty() }) {
                                val other = Token("((${name.text.removeSurrounding("(", ")")}))", start + name.index, start + name.end)
                                others += chord to other
                                row += other
                                chords++
                            }
                        }
                        index = end
                    }
                }
            }
            index++
        }
        if (row.none { rowChord(it.text) && it.text.first { letter -> letter.isLetter() }.isUpperCase() }) return null
        return Row(row, chords, others, doubts, isChanged = doubts.isNotEmpty() || row.map { it.text to it.index } != typed.map { it.text to it.index })
    }

    /**
     * [words] with a name's parts set apart by one space put together: its sign (`F #`), its seventh (`MI 7`), its bass
     * (`A /F#`, or `la / do#` in a spelling of the song's own where the row's next word stands further off), and its minus
     * where [isMinusMinor] says that is a minor (`LA -    MI`, `MI -7`), and with [takesQualities] any other part (`Eb dim`).
     */
    private fun joined(words: List<Token>, spelling: ChordSheetSpelling?, isMinusMinor: Boolean, takesQualities: Boolean): List<Token> {
        if (!takesQualities && words.none { it.text in apart || it.text.startsWith('/') }) return words
        val joined = mutableListOf<Token>()
        for ((index, word) in words.withIndex()) {
            val name = joined.lastOrNull()
            val isApart = index == words.lastIndex || words[index + 1].index - word.end > 1
            val isPart = name != null && word.index == name.end + 1 && (takesQualities && isPartOf(name, word, spelling) || when {
                word.text in signs -> true
                word.text == "-" || word.text == "-7" -> isMinusMinor && isApart && !name.text.endsWith('-')
                word.text == "7" -> isApart && isPositioned(words) && name.text.none(Char::isDigit)
                word.text.length > 1 && word.text.startsWith('/') -> isBass(word.text.drop(1), spelling) && words.getOrNull(index + 1)?.text?.startsWith('/') != true
                else -> false
            })
            val slash = joined.getOrNull(joined.lastIndex - 1)?.let { chord ->
                val isSlash = name?.text == "/" && name.index == chord.end + 1 && word.index == name.end + 1 && isApart
                val isFirst = joined.size < 3 || chord.index - joined[joined.lastIndex - 2].end > 1
                if (spelling != null && spelling !== ChordSheetSpellings.any && isSlash && isFirst && isBass(word.text, spelling)) Token("${chord.text}/${word.text}", chord.index, word.end) else null
            }
            val whole = if (isPart) Token(name.text + word.text, name.index, word.end) else slash
            val isNamed = whole != null && (nameOf(whole.text, spelling) != null || spelling != null && '-' in whole.text && pairedNames(whole, spelling) != null)
            if (whole == null || '/' in whole.text.substringBeforeLast('/', "") || !isNamed) {
                joined += word
            } else {
                repeat(if (isPart) 1 else 2) { joined.removeAt(joined.lastIndex) }
                joined += whole
            }
        }
        return joined
    }

    /** Whether [word], which names nothing itself, makes another chord of the [name] before it (`Eb dim`, `B m7`). */
    private fun isPartOf(name: Token, word: Token, spelling: ChordSheetSpelling?) =
        word.text.any { it.isLetter() || it == '#' } && nameOf(word.text, spelling) == null && nameOf(name.text, spelling) != null && nameOf(name.text + word.text, spelling) != null

    private fun isBass(word: String, spelling: ChordSheetSpelling?) =
        nameOf(word, spelling)?.let { isBare(it.replaceFirstChar(Char::uppercaseChar).removeSuffix("m")) } == true

    /** The chords a word holds, and how many of them count as proof that its row is one of chords. */
    private class Names(val names: List<Token>, val counted: Int = names.size)

    private fun chordsIn(word: Token, spelling: ChordSheetSpelling?): Names? {
        if (spelling != null && '-' in word.text) pairedNames(word, spelling)?.let { return Names(it) }
        // A small `mi` after a name in capitals is the next name (`DOmi la`), no song marking its minor chords so.
        if (spelling?.isShown == true && nameAndMi.containsMatchIn(word.text) && ChordSheetSpellings.isSmallLatin(spelling)) bare(word)?.let { spelledRun(it, spelling) }?.let { return Names(it) }
        nameOf(word.text, spelling)?.let { return Names(listOf(word.copy(text = it))) }
        val bare = bare(word) ?: return null
        capitalNameOf(bare.text, spelling)?.let { return Names(listOf(bare.copy(text = it))) }
        // A bass set off by a backslash (`Cm\G`), which no word has.
        if ('\\' in bare.text) capitalNameOf(bare.text.replace('\\', '/'), spelling)?.let { return Names(listOf(bare.copy(text = it)), counted = 2) }
        parted(bare, spelling)?.let { return Names(it) }
        val steps = bare.text.split('/')
        if (steps.size > 2 && steps.all { capitalNameOf(it, spelling) != null }) {
            var start = bare.index
            return Names(steps.map { step -> Token(capitalNameOf(step, spelling)!!, start, start + step.length).also { start += step.length + 1 } })
        }
        // The song's own names come first, since a letter's may start one of them too (`DO7FA`).
        val run = spelling?.takeIf { it.isShown }?.let { spelledRun(bare, it) } ?: return glued(bare)?.let { Names(it, counted = 0) }
        val isNoWord = bare.text.any { it.isDigit() || it == '#' } || bare.text.any(Char::isLowerCase) && bare.text.drop(1).any(Char::isUpperCase)
        return Names(run, counted = if (isNoWord && ChordSheetSpellings.isSmallLatin(spelling)) run.size else 0)
    }

    /** The two names of [word] in a song whose minus marks a minor chord (`Si-Sol`, a B minor and a G), or [word] alone: between more (`do-fa-sol`) it is a dash. */
    private fun minusParted(word: Token, spelling: ChordSheetSpelling): List<Token> {
        val parts = minusPart.findAllInOnePass(word.text).map { Token(it.value, word.index + it.range.first) }.toList()
        return parts.takeIf { it.size == 2 && it.all { part -> nameOf(part.text, spelling) != null } } ?: listOf(word)
    }

    /** The names [word] joins with dashes (`la-mi`), which a small one's own reading would take for one chord, or null where a part is none. */
    private fun pairedNames(word: Token, spelling: ChordSheetSpelling): List<Token>? {
        var start = word.index
        val parts = word.text.split('-').map { part -> Token(part, start).also { start += part.length + 1 } }
        return parts.map { part -> part.copy(text = nameOf(part.text, spelling) ?: return null) }
    }

    private fun nameOf(word: String, spelling: ChordSheetSpelling?) = spelling?.nameOf(word) ?: word.takeIf(::rowChord)

    /** Among signs only a name in capitals is a chord: letters sung apart (`hm, hm`, `e, e`) stand among the same ones. */
    private fun capitalNameOf(word: String, spelling: ChordSheetSpelling?) = spelling?.nameOf(word) ?: word.takeIf { rowChord(it) && it.first().isUpperCase() }

    /** The chords the signs in [word] part (`C=F`, `Am,F,C`, `G#m____F#`), or null where a part of it is none. */
    private fun parted(word: Token, spelling: ChordSheetSpelling?): List<Token>? {
        val parts = part.findAllInOnePass(word.text).map { Token(it.value, word.index + it.range.first) }.toList()
        return parts.flatMap { piece ->
            val bare = bare(piece) ?: return@flatMap emptyList()
            capitalNameOf(bare.text, spelling)?.let { return@flatMap listOf(bare.copy(text = it)) }
            rowTokens(bare.text).map { inner ->
                Token(capitalNameOf(inner.text, spelling) ?: return null, bare.index + inner.index, bare.index + inner.end)
            }
        }.takeIf { it.isNotEmpty() }
    }

    /** The chords run together in [word] (`AmAmG`, `G/DB7`), one of them naming more than a note, or null where it is no such run. */
    private fun glued(word: Token): List<Token>? {
        val text = word.text
        val names = mutableListOf<Token>()
        var start = 0
        while (start < text.length) {
            if (text[start] !in 'A'..'H') return null
            var end = nextCapital(text, start + 1)
            var next = end
            if (text[end - 1] == '/' && end < text.length) {
                val bassEnd = end + if (text.getOrNull(end + 1)?.let { it in "#b" } == true) 2 else 1
                if (bassEnd == text.length || text[bassEnd] in 'A'..'H') {
                    end = bassEnd
                    next = end
                } else {
                    end--
                }
            }
            val name = text.substring(start, end)
            // `Cadd` and `DM` leave open what follows them, which the next name's letter would be taken from.
            if (!ChordSheetChordWords.chord(name) || name.endsWith("add") || name.endsWith('M')) return null
            names += Token(name, word.index + start)
            start = next
        }
        return names.takeIf { it.size > 1 && it.any { name -> !isBare(name.text) } }
    }

    /**
     * The chords run together in [word] in the names the song or its book is known to write (`sim7LA`, `DAfis`), each other
     * than the one before it, or null where it is no such run. One all in small letters is as likely a word (`fare`).
     */
    private fun spelledRun(word: Token, spelling: ChordSheetSpelling): List<Token>? {
        val text = word.text
        if (text.length > LONGEST_RUN || text.all(Char::isLowerCase)) return null
        val forms = listOfNotNull(latinName.takeIf { ChordSheetSpellings.isSmallLatin(spelling) }, letterName.takeIf { ChordSheetSpellings.isGerman(spelling) })
        return forms.firstNotNullOfOrNull { form ->
            val names = mutableListOf<Token>()
            var start = 0
            while (start < text.length) {
                val piece = form.matchAt(text, start)?.value ?: return@firstNotNullOfOrNull null
                val name = nameOf(piece, spelling)?.takeIf { it != names.lastOrNull()?.text } ?: return@firstNotNullOfOrNull null
                names += Token(name, word.index + start, word.index + start + piece.length)
                start += piece.length
            }
            names.takeIf { it.size > 1 }
        }
    }

    private fun nextCapital(text: String, from: Int): Int {
        var index = from
        while (index < text.length && text[index] !in 'A'..'H') index++
        return index
    }

    /** [word] without the signs round it and the brackets it does not both open and close, or null where nothing is left. */
    private fun bare(word: Token): Token? {
        val text = word.text
        var start = 0
        var end = if (text.endsWith("//")) text.trimEnd('/').length else text.length
        var opened = text.count { it in OPENING }
        var closed = text.count { it in CLOSING }
        while (start < end) {
            val first = text[start]
            val last = text[end - 1]
            if (isSign(first) || first in "-/") {
                start++
            } else if (first in CLOSING) {
                start++
                closed--
            } else if (last in OPENING) {
                end--
                opened--
            } else if (isSign(last)) {
                end--
            } else if (first in OPENING && (opened > closed || last in CLOSING)) {
                start++
                opened--
            } else if (last in CLOSING && closed > opened) {
                end--
                closed--
            } else {
                break
            }
        }
        return if (start < end) Token(text.substring(start, end), word.index + start) else null
    }

    private fun isInSquareBrackets(word: String) = word.startsWith('[') && word.endsWith(']')

    /** Whether [name] says no more than a note, which a letter in a list or a sung syllable may be. */
    private fun isBare(name: String) = isBareLatinNote(name) || bareName.matches(rowChordName(name))

    private const val SEMITONES = 12

    /** The parts of a name but its bass that may stand a space behind it. */
    private val signs = setOf("#", "\u266f", "\u266d")
    private val apart = signs + setOf("-", "7", "-7")
    private val joiningSevenths = setOf("(-7)", "(+7)")

    /** What joins the chord before it, set apart from it behind the slash some songbooks write (`Re   /7+`). */
    private val figure = Regex("/[0-9]{1,2}[+-]?")

    /** No chords stuck together are longer; a tab string is, and parting it bracket by bracket would copy it each time. */
    private const val LONGEST_WORD = 200

    /** No few chords run together are longer, in names a song spells its own way. */
    private const val LONGEST_RUN = 24
    private const val OPENING = "([{"
    private const val CLOSING = ")]}"
    private val latinName = Regex("(?:sol|do|re|mi|fa|la|si)[#b]?(?:m(?!i)|dim|sus|aug|add)?(?:aj)?[0-9+]*(?:/(?:sol|do|re|mi|fa|la|si)[#b]?)?", RegexOption.IGNORE_CASE)

    /** A small `b` is no name here: after a letter it is that one's flat. */
    private val letterName = Regex("[A-Hac-h](?:(?!sus)(?:${ChordSheetSpellings.SPELLED_SIGNS}))?[#b]?(?:maj|m|dim|sus|add|aug)?[0-9+]*(?:/[A-Ha-h](?:${ChordSheetSpellings.SPELLED_SIGNS})?[#b]?)?")
    private val nameAndMi = Regex("(?:SOL|DO|RE|MI|FA|LA|SI)[#b]?mi(?!n)")
    private val minusPart = Regex("[^-]*-|[^-]+")
    private val part = Regex("[^=~<>,;\u2026\u2013\u2014\u00b7_\\\\]+")
    private const val LEFT_ARROWS = "<\u2190\u21d0\u27f5"
    private val leftArrow = Regex("(?:<[-=]+|[\u2190\u21d0\u27f5])\\s*(\\S+)")
    private val songNumber = Regex("[0-9]{1,3}[.)]?")
    private val minorName = Regex("^(?:(?:[A-H]|[SDRMFL][oeiaOEIA][lL]?)[#b]?m(?!a)|[a-h][#b]?(?![a-z#-]))")
    private val bareName = Regex("[A-H][#b]?(?:/[A-Ha-h][#b]?)?")
}
