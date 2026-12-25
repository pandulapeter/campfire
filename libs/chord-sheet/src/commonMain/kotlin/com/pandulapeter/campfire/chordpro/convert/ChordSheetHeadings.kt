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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetHeadingWords.types
import com.pandulapeter.campfire.chordpro.convert.ChordSheetPersianText.folded

/**
 * The section headings chord and lyrics sites write, in the languages the app's users paste from
 * ([ChordSheetHeadingWords]). A heading is a whole line, whatever a sheet draws around it (`[Chorus]`, `**Chorus**`), and is
 * made of heading words, numbers, repeat counts, and words saying which part of a kind it is, and of nothing else
 * (`2nd Verse x2`, `Final chorus`, `Verse riff`), but for a remark after them: in brackets (`Verse 2 (soft)`), or after a
 * colon or a dash where the line is wrapped, numbered, or ends in a colon (`[Verse 1: Some Artist]`), since without
 * any of these "Chorus of angels sing" would be one. Chords after the words are no remark but the section's row
 * ([ChordSheetConverter] cuts them off).
 */
internal object ChordSheetHeadings {
    /**
     * A recognized heading. [label] is the line without its wrapping and trailing colon, [type] the ChordPro section it
     * opens (`verse`, `chorus` or `bridge`), null for one written as a comment. [isAmbiguous] is a line of words that are as
     * likely sung, which only the lines around it can decide, and [isRepeat] one asking for a part again (`Repeat chorus`), and
     * [trailsOff] one whose dots (`Chorus...`) may stand for the words sung again.
     */
    data class Heading(val label: String, val type: String?, val isAmbiguous: Boolean, val isRepeat: Boolean = false, val trailsOff: Boolean = false)

    fun parse(line: String): Heading? {
        // Dots before a word carry on the line before it.
        if (line.trimStart().let { it.startsWith("..") || it.startsWith('\u2026') }) return null
        val edges = trimmed(folded(line), 0 until line.length) ?: return null
        if (edges.range.last - edges.range.first >= MAX_LENGTH) return null
        // Read folded, and cut from the line itself, so that a label keeps its own digits.
        val text = folded(line).replace('\u00a0', ' ')
        val wrapping = wrapping(text, edges) ?: return null
        val inner = trimmed(text, wrapping.inner) ?: return null
        val isWrapped = wrapping.isWrapped
        val hasColon = edges.hasColon || inner.hasColon || wrapping.remark.startsWith(':')
        val isMarked = isWrapped || hasColon
        val words = Reader(text, inner.range, isMarked).read() ?: return null
        if (wrapping.remark.isNotEmpty() && !isRemark(wrapping.remark.trimStart(':', ' '))) return null
        val rest = text.substring(minOf(words.end, inner.range.last + 1), inner.range.last + 1).trimStart { it.isWhitespace() || it in SEPARATORS }
        val remark = if (rest.isEmpty()) Remark.NONE else remark(rest, words, isWrapped, hasColon) ?: return null
        return Heading(
            label = listOf(line.substring(inner.range.first, withStop(text, inner.range.last) + 1).trim(), line.substring(wrapping.after).trim().trimStart(':').trim()).filter { it.isNotEmpty() }.joinToString(" "),
            // A passage played like a part that is only played is played too.
            type = words.type.takeUnless { remark != Remark.NONE && isPassage(line) && isLikening(rest) && likened(rest).any { it in ChordSheetHeadingWords.playedKinds } },
            isAmbiguous = !isMarked && !words.isNumbered && (words.isSung || remark == Remark.UNMARKED),
            isRepeat = words.isRepeat,
            trailsOff = text.substring(edges.range.last + 1).count { it == '.' } > 1 || text.trimEnd().endsWith('\u2026'),
        )
    }

    /** Whether [text] is a repeat count and nothing else (`x4`, `(2x)`, `3 times`). */
    fun isCount(text: String) = count.matches(text)

    /** Whether [text] opens with a repeat count, no word going on from it (`2 malinky`). */
    fun opensWithCount(text: String) = count.matchAt(text, 0)?.let { text.getOrNull(it.range.last + 1)?.isLetter() != true } == true

    /** The [last] character of a label, or the stop that ends an abbreviation (`Ref.`) after it. */
    private fun withStop(text: String, last: Int) = if (text.getOrNull(last + 1) == '.' && text.getOrNull(last + 2) != '.' && text[last].isLetter()) last + 1 else last

    /** What [Reader] reads of a line: its words up to [end], and the section they open. */
    private class Words(
        val end: Int,
        val type: String?,
        val isNumbered: Boolean,
        val isSung: Boolean,
        val isRepeat: Boolean,
        val hasColon: Boolean,
        val isSeparated: Boolean,
    )

    private enum class Part { WORD, NUMBER, COUNT, QUALIFIER, JOINING, REPEAT, SLASH }

    /** Reads heading words from the start of [range], each looked up by its first letter and none read twice. */
    private class Reader(private val text: String, private val range: IntRange, private val isMarked: Boolean) {
        private val parts = mutableListOf<Pair<Part, String>>()
        private var at = range.first
        private var hasColon = false
        private var isSeparated = false

        fun read(): Words? {
            var end = at
            while (true) {
                skipSeparators()
                if (at > range.last || !readPart()) break
                end = at
            }
            // A joining word belongs to the two parts it stands between, so one left at the end is where other text begins.
            if (parts.lastOrNull()?.first == Part.JOINING) return null
            val named = parts.filter { it.first == Part.WORD }.map { it.second }
            if (named.isEmpty() || named.size != named.distinct().size) return null
            return Words(
                end = end,
                type = type(),
                isNumbered = parts.any { it.first == Part.NUMBER || it.first == Part.COUNT },
                isSung = named.all { it in ChordSheetHeadingWords.sung } || parts.any { it.first == Part.QUALIFIER },
                isRepeat = parts.any { it.first == Part.REPEAT },
                hasColon = hasColon,
                isSeparated = isSeparated,
            )
        }

        /** Passes the marks between two parts, noting a colon or a dash set apart by spaces, after which a remark may stand. */
        private fun skipSeparators() {
            val from = at
            hasColon = false
            while (at <= range.last && (text[at].isWhitespace() || text[at] in SEPARATORS)) {
                if (text[at] == ':') hasColon = true
                if (text[at] == '/' && parts.isNotEmpty()) parts += Part.SLASH to "/"
                at++
            }
            isSeparated = hasColon || at - from >= 2 && (from until at).any { text[it] in DASHES } && text[from].isWhitespace()
        }

        private fun readPart(): Boolean {
            val previous = parts.lastOrNull { it.first != Part.SLASH }?.first
            count.matchAt(text, at)?.takeIf { endsWord(it.range.last + 1) }?.let { return add(Part.COUNT, it.value) }
            word()?.let { return add(Part.WORD, it) }
            (if (isMarked && previous != null) numeral else number).matchAt(text, at)?.takeIf { it.value.endsWith('.') || endsWord(it.range.last + 1) }?.let { return add(Part.NUMBER, it.value) }
            if (previous == Part.NUMBER) numbered.matchAt(text, at)?.takeIf { endsWord(it.range.last + 1) }?.let { return add(Part.NUMBER, it.value) }
            if (previous == Part.WORD) {
                letter.matchAt(text, at)?.takeIf { isLast(it.range.last) && (isMarked || it.value.length > 1 || it.value in ROMAN_DIGITS) }?.let { return add(Part.NUMBER, it.value) }
            }
            val end = (at..range.last).firstOrNull { !text[it].isLetter() } ?: (range.last + 1)
            val value = text.substring(at, end).lowercase()
            val part = when {
                value.isEmpty() -> return false
                value in ChordSheetHeadingWords.repeating -> Part.REPEAT
                value in ChordSheetHeadingWords.qualifiers || value in ChordSheetHeadingWords.ordinals -> Part.QUALIFIER
                previous != null && previous != Part.JOINING && value in ChordSheetHeadingWords.joining && isPartAhead(end) -> Part.JOINING
                value in ChordSheetHeadingWords.abbreviations && (isMarked || isNumberAhead(end)) -> Part.WORD
                else -> return false
            }
            return add(part, value)
        }

        private fun add(part: Part, value: String): Boolean {
            parts += part to value.lowercase()
            at += value.length
            return true
        }

        /** The longest heading word that starts here and ends where the text's word does. */
        private fun word() = wordAt(at)

        private fun wordAt(index: Int) = ChordSheetHeadingWords.byFirstLetter[text[index].lowercaseChar()]
            ?.firstOrNull { text.regionMatches(index, it, 0, it.length, ignoreCase = true) && endsWord(index + it.length) }

        private fun endsWord(index: Int) = index > range.last || !text[index].isLetter() && !isMark(text[index])

        private fun isLast(index: Int) = index >= range.last || (index + 1..range.last).all { !text[it].isLetterOrDigit() }

        private fun nextWord(from: Int) = (from..range.last).firstOrNull { text[it].isLetterOrDigit() }

        private fun isPartAhead(from: Int) = nextWord(from)?.let { wordAt(it) != null || text[it].isDigit() } == true

        /** A higher number after a `V` is as likely a fifth's (`V7`). */
        private fun isNumberAhead(from: Int) = nextWord(from)?.let { text[it] in '1'..'4' } == true

        /**
         * The section of the first alternative naming one (`Verse/Outro`). A word for what is played on its own takes the
         * type from the others beside it (`Verse riff`), and an ordinal makes a part a verse (`Primeira Parte`).
         */
        private fun type(): String? {
            var from = 0
            while (from < parts.size) {
                val alternative = parts.drop(from).takeWhile { it.first != Part.SLASH }
                val words = alternative.filter { it.first == Part.WORD }.map { it.second }
                if (words.none { it in ChordSheetHeadingWords.instrumental }) {
                    words.firstNotNullOfOrNull { types[it] ?: ChordSheetHeadingWords.abbreviations[it] }?.let { return it }
                    if (words.any { it in ChordSheetHeadingWords.parts } && alternative.any { it.second in ChordSheetHeadingWords.ordinals }) return "verse"
                }
                from += alternative.size + 1
            }
            return null
        }
    }

    private class Edges(val range: IntRange, val hasColon: Boolean)

    /** [range] of [text] without what a sheet decorates a heading with at both ends, or null where nothing else is in it. */
    private fun trimmed(text: String, range: IntRange): Edges? {
        val start = range.firstOrNull { !isDecoration(text[it]) } ?: return null
        val end = range.last { !isDecoration(text[it]) }
        return Edges(start..end, (range.first until start).any { text[it] == ':' } || (end + 1..range.last).any { text[it] == ':' })
    }

    private fun isDecoration(c: Char) = !c.isLetterOrDigit() && !isMark(c) && c !in TEXT_MARKS

    private fun isMark(c: Char) = c != EMOJI_STYLE && c.category == CharCategory.NON_SPACING_MARK || c.category == CharCategory.COMBINING_SPACING_MARK

    private class Wrapping(val inner: IntRange, val isWrapped: Boolean, val after: IntRange, val remark: String)

    /**
     * The brackets a heading stands in, of any kind, a wrong or missing one included (`{Solo]`, `Verse 1]`), or the bars
     * (`|Verse|`), and what follows them. A parenthesis left open is a lyric's.
     */
    private fun wrapping(text: String, edges: Edges): Wrapping? {
        val range = edges.range
        fun until(close: Int, from: Int) = Wrapping(from until close, isWrapped = true, after = close + 1..range.last, remark = text.substring(close + 1, range.last + 1).trim())
        val plain = Wrapping(range, isWrapped = false, after = range.last + 1..range.last, remark = "")
        val opening = text[range.first]
        if (opening in OPENING) {
            val own = text.indexOf(CLOSING[OPENING.indexOf(opening)], range.first).takeIf { it in range }
            val close = own ?: range.firstOrNull { text[it] in CLOSING }
            return if (close != null) until(close, range.first + 1) else plain.takeIf { opening != '(' }?.let { Wrapping(range.first + 1..range.last, true, it.after, "") }
        }
        val isAfterBar = (0 until range.first).any { text[it] == '|' }
        val close = range.firstOrNull { text[it] in CLOSING || text[it] in OPENING || isAfterBar && text[it] == '|' }
        return when {
            close != null && text[close] !in OPENING && text[close] != ')' -> until(close, range.first)
            isAfterBar && (range.last + 1..text.lastIndex).any { text[it] == '|' } -> Wrapping(range, true, plain.after, "")
            else -> plain
        }
    }

    /** What stands after a heading's words: nothing, a remark its form allows, or one an unmarked line may as well sing. */
    private enum class Remark { NONE, ALLOWED, UNMARKED }

    private fun remark(rest: String, words: Words, isWrapped: Boolean, hasColon: Boolean): Remark? = when {
        isChords(rest) -> null
        rest.first() in OPENING -> if (isGroup(rest)) Remark.ALLOWED.takeIf { isWrapped || hasColon || words.hasColon || words.isNumbered || isLikening(rest) } ?: Remark.UNMARKED else null
        words.isSeparated && (isWrapped || hasColon || words.isNumbered && !words.hasColon) -> Remark.ALLOWED
        isLikening(rest) -> if (isWrapped || hasColon || words.isNumbered) Remark.ALLOWED else Remark.UNMARKED
        isWrapped && words.isNumbered -> Remark.ALLOWED
        else -> null
    }

    /** Whether [rest], right after a wrapped heading, belongs to it: a count, a number, a group, or text set off by a dash. */
    private fun isRemark(rest: String) = rest.isEmpty() || !isChords(rest) &&
        (count.matches(rest) || rest.all { it.isDigit() } || rest.first() in OPENING && isGroup(rest) || rest.first() in DASHES && rest.length > 1 && !rest[1].isLetterOrDigit())

    /** A single group in brackets, the last one left open included; several are the order a song is played in. */
    private fun isGroup(rest: String) = rest.count { it in OPENING } == 1 && rest.indexOfFirst { it in CLOSING }.let { it < 0 || rest.substring(it + 1).none(Char::isLetter) }

    private fun isLikening(rest: String): Boolean {
        val words = words(rest)
        return words.size in 2..MAX_LIKENING_WORDS && words.first() in ChordSheetHeadingWords.likening && likened(rest).any { it in types }
    }

    /** The words of [rest] after the one likening it, a Hebrew one without its article too. */
    private fun likened(rest: String) = words(rest).drop(1).flatMap { listOf(it, it.removePrefix(HEBREW_THE)) }

    private fun words(text: String) = text.lowercase().split(' ').map { word -> word.trim { !it.isLetter() } }.filter { it.isNotEmpty() }

    private fun isChords(text: String) = '&' !in text && text.split(' ', '(', ')', '[', ']', '{', '}', ',', '|', ':', '-').filter { it.isNotEmpty() }
        .let { words -> words.any(ChordSheetChordWords::chord) && words.all { ChordSheetChordWords.chord(it) || count.matches(it) || it.none(Char::isLetterOrDigit) } }

    /**
     * The type of a [label] known to be one, as Campfire's export prints its sections' labels, by the heading word it opens
     * with whatever follows it (`Chorus (twice)`, `Bridge \u2014 build`): `pre-chorus` for the editor's own kind, which
     * a site's heading is read as a bridge for, the [Heading.type] otherwise, and null for a label opening with none.
     */
    fun labelType(label: String): String? {
        val text = folded(label.trim())
        fun opensWith(word: String) = text.startsWith(word, ignoreCase = true) && text.getOrNull(word.length)?.isLetter() != true
        if (ChordSheetHeadingWords.preChorus.any(::opensWith)) return PRE_CHORUS
        return text.firstOrNull()?.let { ChordSheetHeadingWords.byFirstLetter[it.lowercaseChar()] }?.firstOrNull(::opensWith)?.let { types[it] }
    }

    /**
     * The section a [label] known to be one opens: a verse, chorus, bridge, or pre-chorus by the heading word it opens
     * with ([labelType]) or by its abbreviation ([abbreviatedType], `Ch1`), any other kind by what it says is played
     * ([playedType]), and a verse under its own name where it names no kind (`A1`).
     */
    fun sectionType(label: String): String = labelType(label) ?: abbreviatedType(label) ?: playedType(label) ?: "verse"

    /**
     * The kind of section a [label] says is played (`Intro`, `Organ solo`, `Riff 2`), by the whole label where its language
     * writes one as two words, else by the last of its words that says one; null for one that names none.
     */
    fun playedType(label: String): String? {
        val text = folded(label.trim().lowercase()).substringBefore('(')
        val words = text.split(' ', '-', '/', ':').map { word -> word.trim { !it.isLetter() } }
        return ChordSheetHeadingWords.playedKinds[text.trimEnd { !it.isLetter() }] ?: words.asReversed().firstNotNullOfOrNull { ChordSheetHeadingWords.playedKinds[it] }
    }

    /** Whether a [label] known to be one is a section's name and nothing more (`Chorus`, `Ref.`, `Ch`): no number, count, or note. */
    fun isBareName(label: String): Boolean = folded(label.trim()).lowercase().trimEnd('.').let { it in types || it in abbreviations }

    /** Whether [line] opens with a chorus's label and a stop or a colon and goes on with its words (`R. Sing it out`). */
    fun isLabelledChorusLine(line: String): Boolean {
        val text = folded(line.trim())
        val end = text.indexOfFirst { it == '.' || it == ':' }
        return end in 1..MAX_CHORUS_LABEL && text.drop(end + 1).any(Char::isLetter) && text.substring(0, end).trimEnd { it.isDigit() }.lowercase().let { types[it] ?: abbreviations[it] } == "chorus"
    }

    /** Whether a [label] names a passage, which is sung or only played ([ChordSheetHeadingWords.passages]). */
    fun isPassage(label: String): Boolean = words(label).any { it in ChordSheetHeadingWords.passages }

    /**
     * The type a [label] known to be one names by an abbreviation (`Ch1`, `Br`), numbered or not, which no heading in
     * running text would be; null for any other label.
     */
    fun abbreviatedType(label: String): String? = abbreviations[folded(label).trim().trimEnd { it.isDigit() || it.isWhitespace() || it == '.' }.lowercase()]

    private const val PRE_CHORUS = "pre-chorus"

    /** The abbreviations labels printed apart from the lyrics name their sections with, a single letter among them. */
    private val abbreviations = ChordSheetHeadingWords.abbreviations + mapOf(
        "c" to "chorus", "ref" to "chorus", "refr" to "chorus", "b" to "bridge", "pc" to PRE_CHORUS, "pre" to PRE_CHORUS,
    )

    /** The longest line read for a heading; a longer one is text, whatever word it opens with. */
    private const val MAX_LENGTH = 100
    private const val MAX_CHORUS_LABEL = 12
    private const val MAX_LIKENING_WORDS = 6
    private const val HEBREW_THE = "\u05d4"
    private const val EMOJI_STYLE = '\ufe0f'
    private const val OPENING = "[({"
    private const val CLOSING = "])}"
    private const val DASHES = "-\u2013\u2014"
    private const val SEPARATORS = "/&+.:_$DASHES"

    /** What stands at a line's edge as part of its text rather than around it. */
    private const val TEXT_MARKS = "[](){}'\"!?,;%&\\@$\u2019\u201c\u201d\u201e\u00d7"
    private val ROMAN_DIGITS = setOf("I", "V")

    /** A repeat, with the words languages count one by. */
    private val count = Regex("\\(? *(?:[0-9]{1,2} *[x\u00d7\u0445]|[x\u00d7\u0445] *[0-9]{1,2})(?: *\\))?|[0-9]{1,2} *(?:veces|vezes|fois|times|raz|volte|mal)", RegexOption.IGNORE_CASE)
    private const val DIGITS = "#? *[0-9]{1,2}(?:[-.]?(?:st|nd|rd|th|er|\u00e8re|\u00e8me|eme|e|\u00aa|\u00ba|\u03b7|\u03bf)(?!\\p{L}))?\\.?"
    private const val ROMAN = "(?:X?(?:IX|IV|V?I{1,3}|V)|X)\\.?"
    private val number = Regex("$DIGITS|(?:IV|V?I{1,3}|V|IX|X)\\.", RegexOption.IGNORE_CASE)
    private val numeral = Regex("$DIGITS|$ROMAN")

    /** How many parts a numbered one is of (`Part 1 of 2`). */
    private val numbered = Regex("(?:de|of|z|von|di|din|od) +[0-9]{1,2}", RegexOption.IGNORE_CASE)

    /** A letter or a numeral numbering the word before it, which a chord's name is as well. */
    private val letter = Regex("(?:$ROMAN|[A-H])")
}
