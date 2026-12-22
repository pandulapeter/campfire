/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.abc.AbcBars
import com.pandulapeter.campfire.chordpro.abc.AbcLines
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordProChordNames
import com.pandulapeter.campfire.chordpro.voicings.ChordProDefinitions
import com.pandulapeter.campfire.chordpro.voicings.DefinitionWords
import com.pandulapeter.campfire.chordpro.chords.ChordProNashville
import com.pandulapeter.campfire.chordpro.chords.ChordProSargam
import com.pandulapeter.campfire.chordpro.syntax.ChordProKeyNames
import com.pandulapeter.campfire.chordpro.syntax.ChordProColors
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProImageDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProMetaItems
import com.pandulapeter.campfire.chordpro.syntax.ChordProRowMarks
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.ABC
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.ANNOTATION_MARKER
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING_FILL
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.BACKING_TRACK
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.CHORD_COLOUR
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.GRID
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.KEY
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.MARK
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.META
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TAB
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TAB_PLAY
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TUNE
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TEXT_COLOUR
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.TRANSPOSE
import com.pandulapeter.campfire.chordpro.syntax.GridShapes
import com.pandulapeter.campfire.chordpro.syntax.ImageBlocks
import com.pandulapeter.campfire.chordpro.syntax.LyricMarkDirectives
import com.pandulapeter.campfire.chordpro.syntax.MetadataKind
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabTransposer

/**
 * Finds the parts of a ChordPro document an editor wants to colour. It lives next to the parser rather than in the
 * UI so that the two cannot drift apart: what counts as a directive or a chord is decided in exactly one place, and
 * only what those look like on screen is left to the caller.
 *
 * Unlike [ChordProParser] this never rejects anything - a document being typed is malformed most of the time, and
 * the half written line under the caret still has to look like what it is becoming.
 */
public object ChordProHighlighter {

    public enum class TokenType {
        /**
         * `{title` and the colon after it, plus the `}` that closes the directive: everything that is not the value. A
         * backing track's instrument and the colon after it are one too, the header of what the line plays.
         */
        DIRECTIVE_NAME,

        /** What the directive is set to, without the closing brace. */
        DIRECTIVE_VALUE,

        /**
         * A bracketed chord over the lyrics, or one written without brackets: a chord cell of a grid, a name of a line
         * of a tab that holds chord names only (which the viewer draws as chords), or a quoted chord symbol of an ABC
         * tune, quotes included. What sounds the chord is one too: a stroke of a grid's strum row, and a step of a
         * backing track that is struck (a hit, a note, `~`, `strum`).
         */
        CHORD,

        /**
         * `[*text]`, spaces inside the brackets allowed, which the viewer shows in the lyrics rather than as a chord, and
         * the marks around chords: a chord row's bar lines and repeat counts, a grid's bar lines, repeat signs, voltas,
         * beats, `%`, `/`, `~`, and trailing count, and a backing track's rests, holds, and `|`.
         */
        ANNOTATION,

        /** A whole `#` line, which never reaches the rendered song. */
        COMMENT,

        /**
         * A style's name in a directive's value, where the song names the one it plays, a style line names itself, or a
         * section names its own ([StyleNameHighlights]): told apart from the name of a section or a grid, which the
         * same word may be. The rest of the value around it is [DIRECTIVE_VALUE].
         */
        STYLE_NAME,

        /**
         * A whole directive line whose value the app reads as something - a time signature, a tempo, a capo, a
         * duration, a transposition, a cover, a link, a language, a chord's shape or a grid's (one of no cells, which ChordPro
         * refuses with its label) - but cannot make sense of, so that it is as good as
         * missing from the song, or a key that names none (`S`). The parser keeps any key and the app shows it as written, so a key
         * that starts with a note is never one, whatever follows it (`a-moll`, `D dorian`). It takes the place of the directive's own
         * tokens rather than lying over them.
         */
        INVALID,

        /**
         * A whole directive line that says again what the song can only say once — a second title, a second year, a
         * second key — counted by the one name the directive is known by (see [ChordProHeaderLayout.metadataKind]), so a
         * `{t}` after a `{title}` is one too. The parser takes the first line of the kind that says anything and reads
         * past the rest, so every line after that one is marked, an empty one included; an empty line or an [INVALID]
         * one before it says nothing and leaves the kind free. A `{key}` in the body is also one wherever the header
         * has a line of it, empty or not, since the song starts in the header's. The
         * [repeatable][ChordProHeader.repeatableMetadata] and the [changeable][ChordProHeader.changeableMetadata] kinds
         * are never one. It takes the place of the directive's own tokens.
         */
        DUPLICATE,
    }

    /** [start] is inclusive and [end] exclusive, both offsets into the whole text. */
    public data class Token(
        val type: TokenType,
        val start: Int,
        val end: Int,
    )

    public fun tokenize(text: String): List<Token> = highlight(text).tokens

    /**
     * The tokens of [text] with what [highlight] needs to read the next version of it, re-reading only the lines an
     * edit changed: [previous] is the highlighting of the version before, whatever the edit between the two was.
     * The tokens are always those [tokenize] finds in [text].
     *
     * Where the edit is comes from the longest prefix and suffix the two texts share. The lines above the first
     * changed character are kept as they were, and the line it follows a `\r` on is read again too, since a `\n`
     * typed or deleted after one changes where its line ends. From there every line is read until one past the
     * edit is the same line of the old text, at the same place in the unchanged suffix, read in the same state (the
     * open environment, the once-only kinds already said, whether the header has a key) and on the same side of the
     * body's start: everything below it then reads as it did, and its tokens are only moved by the change in length.
     */
    public fun highlight(text: String, previous: ChordProHighlighting? = null): ChordProHighlighting {
        if (previous != null && previous.text == text) return previous
        // The lines and their offsets come from ChordProLines rather than from a walk of their own, so that a file
        // written with any of the three line endings is highlighted the way it is parsed. The body's start is found
        // anew for the whole text, cheaply since it stops at the first line of the body, as an edit in the header
        // can move it and a line's tokens depend on which side of it the line is.
        val lines = ChordProLines.splitLines(text)
        val lineStarts = ChordProLines.lineStartOffsets(text)
        val bodyStart = ChordProHeaderLayout.bodyStartIndex(lines)
        val edit = previous?.let { TextEdit.between(it.text, text) }
        val from = if (previous == null || edit == null) 0 else minOf(lineAt(lineStarts, edit.firstReadOffset(text)), previous.lines.size)
        val tokens = ArrayList<Token>()
        val tokenEnds = IntArray(lines.size)
        val statesAfter = ArrayList<HighlightState>(lines.size)
        if (previous != null && from > 0) {
            tokens.addAll(previous.tokens.subList(0, previous.tokenEnds[from - 1]))
            previous.tokenEnds.copyInto(tokenEnds, endIndex = from)
            statesAfter.addAll(previous.statesAfter.subList(0, from))
        }
        var state = previous?.stateBefore(from) ?: HighlightState.START
        for (scanned in ChordProLineScanner.scan(lines, from, state.environment)) {
            val index = scanned.index
            val oldIndex = index - lines.size + (previous?.lines?.size ?: 0)
            if (previous != null && edit != null && oldIndex in previous.lines.indices &&
                lineStarts[index] >= edit.suffixStart &&
                previous.lineStarts[oldIndex] == lineStarts[index] - edit.lengthDelta &&
                previous.lines[oldIndex] == scanned.raw &&
                previous.stateBefore(oldIndex) == state &&
                (index < bodyStart) == (oldIndex < previous.bodyStart)
            ) {
                val oldTokenStart = previous.tokenStart(oldIndex)
                val tokenDelta = tokens.size - oldTokenStart
                previous.tokens.subList(oldTokenStart, previous.tokens.size).mapTo(tokens) { token ->
                    if (edit.lengthDelta == 0) token else token.copy(start = token.start + edit.lengthDelta, end = token.end + edit.lengthDelta)
                }
                for (line in index until lines.size) {
                    tokenEnds[line] = previous.tokenEnds[line - index + oldIndex] + tokenDelta
                    statesAfter += previous.statesAfter[line - index + oldIndex]
                }
                break
            }
            state = tokenizeLine(scanned, state, lineStarts[index], bodyStart, tokens)
            tokenEnds[index] = tokens.size
            statesAfter += state
        }
        return ChordProHighlighting(
            text = text,
            tokens = tokens,
            lines = lines,
            lineStarts = lineStarts,
            bodyStart = bodyStart,
            tokenEnds = tokenEnds,
            statesAfter = statesAfter,
        )
    }

    /** The index of the line [offset] is on, [lineStarts] being the offsets the lines start at. */
    private fun lineAt(lineStarts: IntArray, offset: Int): Int {
        var low = 0
        var high = lineStarts.lastIndex
        while (low < high) {
            val middle = (low + high + 1) / 2
            if (lineStarts[middle] <= offset) low = middle else high = middle - 1
        }
        return low
    }

    /**
     * Adds the tokens of one line to [tokens] and answers the state the line leaves for the next one: [before] itself
     * where it changes nothing, which is most lines, so that the state of a long song is a handful of objects.
     */
    private fun tokenizeLine(
        scanned: ChordProLineScanner.ScannedLine,
        before: HighlightState,
        lineStart: Int,
        bodyStart: Int,
        tokens: MutableList<Token>,
    ): HighlightState {
        // The kinds a line has said something for, and whether the header has a key line, which the parser takes the
        // song's key from even where it is empty.
        var saidOnce = before.saidOnce
        var hasHeaderKey = before.hasHeaderKey
        var abcBlock = before.abcBlock.takeIf { scanned.environment == ABC }
        val gridStart = scanned.directive?.takeIf { ChordProEnvironments.startOfEnvironment(it.name) == GRID }
        val gridMargins = if (gridStart != null) GridShapes.marginsOf(gridStart.value) else before.gridMargins.takeIf { scanned.environmentAfter == GRID }
        val index = scanned.index
        val line = scanned.raw
        // A directive written for some players is shown as those players read it, its selector a part of its name:
        // read as written it is dropped, but marking it would call a whole song's capos and comments for one
        // instrument mistakes. It says no field once, since nobody in particular reads it.
        val conditionalBase = scanned.directive?.let { ChordProConditionals.conditionalBaseOf(it.name) }
        val directive = scanned.directive?.let { written -> conditionalBase?.let { written.copy(name = it) } ?: written }
        when {
            scanned.isSourceComment -> tokens += Token(TokenType.COMMENT, lineStart, lineStart + line.length)

            directive != null -> {
                // A directive that opens or closes an environment is read by the environment it leaves open, which
                // is how a `{start_of_abc: …}` line is left alone like the notation after it.
                val isInDelegate = scanned.isDelegatedAfter
                // A tab's play line and a tune's instrument line say something only inside a tab and a tune.
                val isUnreadable = !isInDelegate && (directive.isUnreadable() || (directive.name == TAB_PLAY && scanned.environment != TAB) || (directive.name == TUNE && scanned.environment != ABC) || (directive.name == MARK && LyricMarkDirectives.read(directive.value) == null))
                // A key that names none is still the song's key to the parser, so it is said once like any other.
                val onceOnlyKind = if (isInDelegate || conditionalBase != null) null else directive.onceOnlyKind()?.takeIf { !isUnreadable || it == KEY }
                val isReadPast = onceOnlyKind != null &&
                    (onceOnlyKind in saidOnce || (onceOnlyKind == KEY && index >= bodyStart && hasHeaderKey))
                if (onceOnlyKind == KEY && index < bodyStart) hasHeaderKey = true
                if (onceOnlyKind != null && onceOnlyKind !in saidOnce && directive.valueText().isNotEmpty()) saidOnce = saidOnce + onceOnlyKind
                tokens += when {
                    isUnreadable -> listOf(Token(TokenType.INVALID, lineStart, lineStart + line.length))
                    isReadPast -> listOf(Token(TokenType.DUPLICATE, lineStart, lineStart + line.length))
                    else -> directive.tokens(
                        line = line,
                        lineStart = lineStart,
                        valueStart = ChordProDirectives.directiveValueStart(scanned.trimmed),
                    )
                }
            }

            // Chords are not chords on the staff of a tab or inside an environment handed to another program: the
            // brackets there are part of the tablature or of the notation, and the viewer leaves them alone too. The
            // other lines of a tab are rows of chord names, whose brackets the transposition renames. A grid has no
            // brackets at all: its cells are chords as they are, and the transposition renames them.
            scanned.environment == GRID -> tokens += GridLineHighlights.tokensOf(line, lineStart, before.gridMargins)

            // An ABC tune is the one delegated environment whose chords the app reads: its chord symbols, which the
            // notation draws over the staff and the import reads into the grid. A `%%begintext` block is free text.
            scanned.environment == ABC -> {
                val openBlock = abcBlock
                if (openBlock != null) {
                    if (AbcLines.closesBlock(line, openBlock)) abcBlock = null
                } else {
                    abcBlock = AbcLines.blockOpenedBy(line)
                    if (abcBlock == null) tokens += AbcBars.chordSymbols(line).map { Token(TokenType.CHORD, lineStart + it.first, lineStart + it.last + 1) }
                }
            }

            // A tab line with no brackets is coloured by the rule the transposition renames it by and the parser counts
            // its chords by, so that what is coloured is what moves and what the song's chord list names.
            scanned.environment == TAB && !ChordProTokens.isStaffLine(line) && !ChordProDirectives.hasBrackets(line) ->
                ChordProTabTransposer.chordWords(line)?.forEach { word ->
                    tokens += Token(TokenType.CHORD, lineStart + word.range.first, lineStart + word.range.last + 1)
                }

            // A chord row's repeat counts and bar lines are shown with its chords, as annotations; the lines of a tab
            // that are not its staff are rows of chord names only to the transposition, never to the parser.
            !scanned.isDelegated && !(scanned.environment == TAB && ChordProTokens.isStaffLine(line)) -> {
                val marks = if (scanned.environment == TAB) emptyList() else ChordProRowMarks.marksIn(line)
                val brackets = ChordProDirectives.brackets(line).mapNotNull { it.token(lineStart) }
                tokens += if (marks.isEmpty()) {
                    brackets
                } else {
                    (brackets + marks.map { Token(TokenType.ANNOTATION, lineStart + it.first, lineStart + it.last + 1) }).sortedBy { it.start }
                }
            }
        }
        if (scanned.environmentAfter != ABC) abcBlock = null
        return if (
            scanned.environmentAfter == before.environment && saidOnce === before.saidOnce && hasHeaderKey == before.hasHeaderKey &&
            abcBlock == before.abcBlock && gridMargins == before.gridMargins
        ) {
            before
        } else {
            HighlightState(environment = scanned.environmentAfter, saidOnce = saidOnce, hasHeaderKey = hasHeaderKey, abcBlock = abcBlock, gridMargins = gridMargins)
        }
    }

    /**
     * Where two versions of a text differ: [suffixStart] is where the suffix they share starts in the new one, and
     * [lengthDelta] how much longer the new one is.
     */
    private class TextEdit(val prefixLength: Int, val suffixStart: Int, val lengthDelta: Int) {

        /** The first character of the new text whose line has to be read again, see [highlight]. */
        fun firstReadOffset(text: String) = if (prefixLength > 0 && text[prefixLength - 1] == '\r') prefixLength - 1 else prefixLength

        companion object {
            fun between(old: String, new: String): TextEdit {
                val shorter = minOf(old.length, new.length)
                var prefix = 0
                while (prefix < shorter && old[prefix] == new[prefix]) prefix++
                var suffix = 0
                while (suffix < shorter - prefix && old[old.length - 1 - suffix] == new[new.length - 1 - suffix]) suffix++
                return TextEdit(prefixLength = prefix, suffixStart = new.length - suffix, lengthDelta = new.length - old.length)
            }
        }
    }

    /**
     * The name half runs from the opening brace to the colon, or to the whitespace after the name where the directive
     * has no colon (or to the closing brace when it has no value), and the value half is whatever is left before the closing brace. The two braces are a pair and are
     * coloured as one: a directive only matches when both of them are there, so the closing one is as much a sign of
     * what the line is as the opening one, and leaving it plain made a directive look unfinished after its value.
     */
    private fun ChordProDirectives.Directive.tokens(line: String, lineStart: Int, valueStart: Int?): List<Token> {
        val open = line.indexOf('{')
        val close = line.lastIndexOf('}')
        if (open == -1 || close <= open) return emptyList()
        val hasValue = valueStart != null && !value.isNullOrEmpty()
        // Without a value the whole thing is one token, closing brace included; with one the value splits the name
        // in two and the closing brace becomes a token of its own. The trimmed line the value start was counted on
        // begins at the opening brace.
        val nameEnd = if (hasValue) open + valueStart else close + 1
        val name = Token(TokenType.DIRECTIVE_NAME, lineStart + open, lineStart + nameEnd)
        return if (hasValue) {
            buildList {
                add(name)
                addAll(valueTokens(line.substring(nameEnd, close), lineStart + nameEnd))
                add(Token(TokenType.DIRECTIVE_NAME, lineStart + close, lineStart + close + 1))
            }
        } else {
            listOf(name)
        }
    }

    /**
     * Whether this is a directive the parser reads a value out of, holding a value it then drops: the same functions
     * read it here as there, so that a line is marked exactly when the song comes out without what it says. A key is
     * the one exception, kept by the parser whatever it says but marked where it names no key. A
     * `{meta: time 3/4}` is the `{time}` it stands for. A directive with no value is left alone: it is what the
     * editor writes into the header for the value to be typed into, and a `{transpose}` without one is a valid one
     * besides, going back to the transposition before it.
     */
    private fun ChordProDirectives.Directive.isUnreadable(): Boolean {
        val directive = ChordProMetaItems.standardMeta(this) ?: this
        val value = valueText()
        if (value.isEmpty()) return false
        ChordProDefinitions.selectorOf(directive.name)?.let { selector ->
            return ChordProDefinitions.read(value, selector.takeIf { it.isNotEmpty() }) == ChordProDefinitions.Reading.Invalid
        }
        return when {
            !ChordProMetaItems.isReadableValue(directive.name, value) -> true
            directive.name == KEY -> !ChordProKeyNames.isKey(value)
            directive.name == TRANSPOSE -> ChordProParser.transposeSemitones(value) == null
            directive.name == CHORD_COLOUR || directive.name == TEXT_COLOUR -> !ChordProColors.isReadable(value)
            directive.name == ChordProImageDirectives.IMAGE -> !ImageBlocks.namesPicture(value)
            ChordProMetaItems.isCoverMeta(directive) -> ChordProMetaItems.cover(directive) == null
            ChordProMetaItems.isLinkMeta(directive) -> ChordProMetaItems.link(directive) == null
            ChordProMetaItems.isAttachmentMeta(directive) -> ChordProMetaItems.attachment(directive) == null
            (ChordProHeaderLayout.metadataAliases[directive.name] ?: directive.name) == ChordProMetaItems.LANGUAGE_NAME ||
                ChordProMetaItems.isLanguageMeta(directive) -> ChordProMetaItems.language(directive) == null
            else -> false
        }
    }

    /** What the directive is set to, trimmed, a `{meta: …}` item's without its name. */
    private fun ChordProDirectives.Directive.valueText(): String {
        val directive = ChordProMetaItems.standardMeta(this) ?: this
        return (if (directive.name == META) ChordProMetaItems.metaValue(directive) else directive.value)?.trim().orEmpty()
    }

    /** The kind of metadata this directive declares where a song can only be one of it, see [TokenType.DUPLICATE]. */
    private fun ChordProDirectives.Directive.onceOnlyKind() = ChordProHeaderLayout.metadataKind(this)
        ?.takeIf { kind -> MetadataKind.of(kind)?.let { it.isRepeatable || it.isCredit || it.isTimingChange } != true }

    /**
     * The chords of the text of a comment or a label, offsets into [text]: the brackets the transposition moves there.
     * Only a whole chord name counts (a lowercase minor included), since such a text is drawn as it is written: a
     * `[Chorus x2]` is not moved and a `[*softly]` is not lifted out of it the way an annotation is lifted out of the
     * lyrics. [notation] is the one the text is shown in, which in a numbering makes a step of the key a chord too.
     */
    public fun chordsOfShownText(text: String, notation: ChordNotation = ChordNotation.STANDARD): List<Token> = ChordProDirectives.brackets(text)
        .filter { bracket -> bracket.content.trim().let { it.isMovedChordName() || it.isShownStep(notation) } }
        .mapNotNull { it.token(0) }

    /** Whether this is a chord as [notation] shows a step of the key, where it is a numbering. */
    private fun String.isShownStep(notation: ChordNotation) = when (notation) {
        ChordNotation.SARGAM -> ChordProSargam.isDegree(this)
        else -> notation.isNumbering && ChordProNashville.isDegree(this)
    }

    /**
     * The value of a directive, cut around the chords in it where it is text the song shows (see
     * [ChordProDirectives.hasChordsInValue]): those brackets are moved by the transposition, and the editor says so. It
     * is cut around a style's name too ([TokenType.STYLE_NAME]).
     */
    private fun ChordProDirectives.Directive.valueTokens(value: String, valueStart: Int): List<Token> {
        if (name == BACKING_TRACK || name == BACKING_FILL) BackingTrackHighlights.tokensOf(value, valueStart)?.let { return it }
        val chords = when {
            ChordProDirectives.hasChordsInValue(name) -> chordsOfShownText(value).map { it.copy(start = valueStart + it.start, end = valueStart + it.end) }
            // The chord a definition names is the first word of its value, in brackets or not.
            ChordProDefinitions.selectorOf(name) != null -> DefinitionWords.rangesIn(value).take(1)
                .filter { DefinitionWords.chordName(value.substring(it)).isMovedChordName() }
                .map { Token(TokenType.CHORD, valueStart + it.first, valueStart + it.last + 1) }
            else -> emptyList()
        }
        val styles = StyleNameHighlights.rangesIn(name, value).map { Token(TokenType.STYLE_NAME, valueStart + it.first, valueStart + it.last + 1) }
        // A bracket inside a style's name is part of the name, never a chord the transposition moves.
        val marked = (chords.filter { chord -> styles.none { chord.start < it.end && it.start < chord.end } } + styles).sortedBy { it.start }
        val tokens = mutableListOf<Token>()
        var consumedUntil = valueStart
        marked.forEach { chord ->
            if (chord.start > consumedUntil) tokens += Token(TokenType.DIRECTIVE_VALUE, consumedUntil, chord.start)
            tokens += chord
            consumedUntil = chord.end
        }
        if (valueStart + value.length > consumedUntil) tokens += Token(TokenType.DIRECTIVE_VALUE, consumedUntil, valueStart + value.length)
        return tokens
    }

    /** Whether the transposition moves this bracket's content, a lowercase minor (`a` for `Am`) and a Latin name included. */
    private fun String.isMovedChordName() = ChordProChordNames.isChordName(this) ||
        ChordProChordNames.lowercaseMinorExpanded(this) != null ||
        ChordProChordNames.latinExpanded(this, isLowercaseRead = true) != null

    /**
     * The token of a bracket that starts [offset] characters into the text, trimmed and with an empty one left out,
     * because that is how the parser and the transposition read a bracket: a `[ *softly]` is the annotation the viewer
     * will draw in the lyrics, and a `[]` is not a chord to anything downstream. What counts as a chord is decided in
     * one place or in none.
     */
    private fun ChordProDirectives.Bracket.token(offset: Int): Token? {
        val content = content.trim()
        if (content.isEmpty()) return null
        return Token(
            type = if (content.startsWith(ANNOTATION_MARKER)) TokenType.ANNOTATION else TokenType.CHORD,
            start = offset + range.first,
            end = offset + range.last + 1,
        )
    }
}
