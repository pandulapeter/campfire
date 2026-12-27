/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.abc

import com.pandulapeter.campfire.chordpro.chords.ChordProChordNames

/**
 * The bar lines, voltas, and chord symbols of a tune body, line by line. It reads only what a chord grid needs; every
 * other character is music it skips, and it stays that small: notation is a renderer's job, never a reason to grow it.
 */
internal object AbcBars {

    sealed interface Token {

        /** A bar line as ABC spells it (`|`, `|]`, `[|`, `::`, …). */
        data class Bar(val text: String) : Token

        /** The first ending a volta (`[1`, `|2`, `:|1,3`) starts, its number only. */
        data class Volta(val number: String) : Token

        data class Chord(val name: String) : Token

        /** Where a part of the song starts (a `P:` field, or an annotation naming one, `"^Chorus"`), and its [label]. */
        data class Part(val label: String) : Token

        /** A note, rest, or chord of notes: the bar it is in has music, chord symbol or not. */
        data object Note : Token
    }

    /** A [token], and where in the text it was read from its first character stands. */
    class Placed(val token: Token, val at: Int)

    private const val BAR_CHARACTERS = "|:"
    private const val ANNOTATION_MARKS = "^_<>@"
    private const val ABOVE_MARK = '^'
    private const val NOTE_LETTERS = "ABCDEFGabcdefgzZx"
    private const val REST_LETTERS = "zZx"

    /**
     * The tokens of each line of music in [body] (the lines after the tune header): field lines (but for a `P:`, which
     * starts a part), comments, and `%%begin…`/`%%end…` blocks are left out, and a line ending in a `\` is joined to the next line of music. Only the
     * first voice is read (`V:`, `[V:…]`): the others are accompaniment written under the same bars, which would
     * otherwise read as rows of bars of their own. Where the first voice has no chord symbol, the first voice that has
     * one is read instead, since the chords are then written over it.
     */
    fun lines(body: List<String>): List<List<Token>> = placedLines(body).map { line -> line.map { it.token } }

    /** [lines] with the place of each token in the text, whose line breaks are one character and whose [body] starts at [start]. */
    fun placedLines(body: List<String>, start: Int = 0): List<List<Placed>> {
        val voices = Voices(read = null)
        val lines = placedLines(body, start, voices)
        val chordVoice = voices.chordVoice
        return if (chordVoice == null || lines.any { line -> line.any { it.token is Token.Chord } }) lines else placedLines(body, start, Voices(read = chordVoice))
    }

    private fun placedLines(body: List<String>, start: Int, voices: Voices): List<List<Placed>> {
        val lines = mutableListOf<List<Placed>>()
        var pending = mutableListOf<Placed>()
        var block: String? = null
        var nextStart = start
        for (line in body) {
            val lineStart = nextStart
            nextStart += line.length + 1
            val openBlock = block
            if (openBlock != null) {
                if (AbcLines.closesBlock(line, openBlock)) block = null
                continue
            }
            block = AbcLines.blockOpenedBy(line)
            val field = AbcLines.field(line)
            if (field?.letter == 'V') voices.switchTo(field.value)
            if (field?.letter == 'P' && field.value.isNotBlank() && voices.isRead) pending += Placed(Token.Part(field.value.trim()), lineStart)
            if (block != null || line.isBlank() || AbcLines.isComment(line) || field != null) continue
            val music = AbcLines.withoutComment(line).trimEnd()
            val isContinued = music.endsWith('\\')
            tokenize(if (isContinued) music.dropLast(1) else music, lineStart, pending, voices)
            if (!isContinued) {
                lines += pending
                pending = mutableListOf()
            }
        }
        if (pending.isNotEmpty()) lines += pending
        return lines
    }

    private fun tokenize(line: String, lineStart: Int, lineTokens: MutableList<Placed>, voices: Voices) {
        val tokens = mutableListOf<Token>()
        var index = 0
        while (index < line.length) {
            val isRead = voices.isRead
            val at = lineStart + index
            tokens.clear()
            index = next(line, index, tokens, voices)
            if (isRead) tokens.mapTo(lineTokens) { Placed(it, at) } else if (tokens.any { it is Token.Chord }) voices.skippedChord()
        }
    }

    /**
     * Where the chord symbols of one line of a tune are, their quotes included, found by the walk that reads them into
     * the grid so that the editor colours exactly the symbols the grid would take, of every voice. A field line, a
     * comment, and what follows a `%` are not music; an unclosed symbol runs to the end of the line, as it is read.
     */
    fun chordSymbols(line: String): List<IntRange> = buildList {
        forEachToken(line) { range, token -> if (token is Token.Chord) add(range) }
    }

    /**
     * Where each note of the tune [text] is written, of every voice, notes sounded together (`[CEG]`) being one; a rest is
     * none. An accidental stands before the place of its note.
     */
    fun noteStarts(text: String): List<Int> = buildList {
        var block: String? = null
        var lineStart = 0
        text.split('\n').forEach { line ->
            val openBlock = block
            if (openBlock != null) {
                if (AbcLines.closesBlock(line, openBlock)) block = null
            } else {
                block = AbcLines.blockOpenedBy(line)
                forEachToken(line) { range, token -> if (token is Token.Note && line[range.first] !in REST_LETTERS) add(lineStart + range.first) }
            }
            lineStart += line.length + 1
        }
    }

    /** Calls [action] with every token of [line] and what of it says it; none for a line that is no music. */
    private inline fun forEachToken(line: String, action: (IntRange, Token) -> Unit) {
        if (line.isBlank() || AbcLines.isComment(line) || AbcLines.field(line) != null) return
        val music = AbcLines.withoutComment(line)
        val tokens = mutableListOf<Token>()
        val voices = Voices(read = null)
        var index = 0
        while (index < music.length) {
            val start = index
            tokens.clear()
            index = next(music, index, tokens, voices)
            tokens.lastOrNull()?.let { action(start until minOf(index, music.length), it) }
        }
    }

    /** Reads the token at [index] of [line] into [tokens], answering where the next one starts. */
    private fun next(line: String, index: Int, tokens: MutableList<Token>, voices: Voices): Int {
        val character = line[index]
        return when {
            character == '"' -> quoted(line, index, tokens)
            character == '!' || character == '+' || character == '{' -> decorationEnd(line, index)
            character == '[' -> bracketed(line, index, tokens, voices)
            character in BAR_CHARACTERS -> barLine(line, index, tokens)
            character in NOTE_LETTERS -> (index + 1).also { tokens += Token.Note }
            else -> index + 1
        }
    }

    /**
     * A chord symbol, an annotation above the staff naming a part of the song (`"^verse"`, as notation programs export
     * their rehearsal marks), or another annotation, an alternative chord (`"(Em)"`), or any other text, which add
     * nothing.
     */
    private fun quoted(line: String, start: Int, tokens: MutableList<Token>): Int {
        val end = line.indexOf('"', start + 1).takeIf { it >= 0 } ?: line.length
        val symbol = line.substring(start + 1, end).trim()
        val isChord = symbol.isNotEmpty() && symbol[0] !in ANNOTATION_MARKS && symbol[0] != '(' && ChordProChordNames.isChordName(symbol)
        val part = if (symbol.startsWith(ABOVE_MARK)) AbcPartNames.label(symbol.drop(1)) else null
        if (isChord) tokens += Token.Chord(symbol) else if (part != null) tokens += Token.Part(part)
        return end + 1
    }

    /**
     * Past a decoration (`!trill!`, `+fermata+`) or a group of grace notes (`{g}`). One that reaches across a space or
     * a bar line is no such thing: older tunes mark line breaks with a lone `!`, and skipping to the next one would
     * swallow the bars between them. The walk stops at the first such character, or at a second `{` (grace notes do not
     * nest), rather than at the closing mark, so a line of unclosed `{` stays linear.
     */
    private fun decorationEnd(line: String, start: Int): Int {
        val opening = line[start]
        val closing = if (opening == '{') '}' else opening
        var index = start + 1
        while (index < line.length) {
            val character = line[index]
            if (character == closing) return index + 1
            if (character.isWhitespace() || character == '|' || character == '"' || (opening == '{' && character == '{')) break
            index++
        }
        return start + 1
    }

    /** An inline field (`[K:D]`), a volta (`[1`), a `[|` bar line, or a chord of notes (`[CEG]`). */
    private fun bracketed(line: String, start: Int, tokens: MutableList<Token>, voices: Voices): Int {
        val next = line.getOrNull(start + 1)
        return when {
            next == null -> start + 1
            next == '|' -> barLine(line, start, tokens)
            next.isDigit() -> volta(line, start + 1, tokens)
            next.isLetter() && line.getOrNull(start + 2) == ':' -> line.indexOf(']', start).let { end ->
                val fieldEnd = if (end < 0) line.length else end
                if (next == 'V') voices.switchTo(line.substring(start + 3, fieldEnd))
                if (next == 'P') line.substring(start + 3, fieldEnd).trim().takeIf { it.isNotEmpty() }?.let { tokens += Token.Part(it) }
                if (end < 0) line.length else end + 1
            }
            else -> line.indexOf(']', start).let { end ->
                tokens += Token.Note
                if (end < 0) line.length else end + 1
            }
        }
    }

    private fun barLine(line: String, start: Int, tokens: MutableList<Token>): Int {
        var index = if (line[start] == '[') start + 1 else start
        while (index < line.length && line[index] in BAR_CHARACTERS) index++
        if (line.getOrNull(index) == ']' && line[index - 1] == '|') index++
        val text = line.substring(start, index)
        if ('|' !in text && text.length < 2) return index
        tokens += Token.Bar(text)
        return if (line.getOrNull(index)?.isDigit() == true) volta(line, index, tokens) else index
    }

    /** A volta's numbers (`1`, `1,3`, `1-2`), of which the grid keeps the first, its syntax having no list. */
    private fun volta(line: String, start: Int, tokens: MutableList<Token>): Int {
        var index = start
        while (index < line.length && (line[index].isDigit() || line[index] == ',' || line[index] == '-')) index++
        tokens += Token.Volta(line.substring(start, index).takeWhile { it.isDigit() })
        return index
    }

    /**
     * The voice the music is in, and which one is read: [read], or where that is null the first one the tune names.
     */
    private class Voices(private val read: String?) {
        private var first: String? = null
        private var current: String? = null

        /** The first voice not read that holds a chord symbol. */
        var chordVoice: String? = null
            private set

        /** Music before any voice is named is the first voice's, as the standard has it. */
        val isRead get() = if (read == null) current == null || current == first else current == read

        /** Switches to the voice a `V:` value names by its first word, its clef and name following it. */
        fun switchTo(value: String) {
            val id = value.trim().takeWhile { !it.isWhitespace() }
            if (first == null) first = id
            current = id
        }

        fun skippedChord() {
            if (chordVoice == null) chordVoice = current
        }
    }
}
