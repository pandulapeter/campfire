/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.voicings.ChordProDefinitions

/**
 * ChordPro's conditional directives: a directive written with a selector after its name (`{capo-guitar: 5}`,
 * `{comment-ukulele: …}`, `{start_of_verse-guitar}`) is for the players of that instrument alone, and one whose selector
 * ends in `!` (`{comment-guitar!: …}`) for everybody but them. A section, a grid, a tab, or an environment handed to
 * another program (`{start_of_abc-piano}`) whose start fails is left out whole, through its `{end_of_…}`, with nothing in
 * its place: no directive is passed by, and none has a rule of its own.
 *
 * A song is read for somebody by reading [resolved] instead of the file. Nothing else knows who reads: read as written,
 * a selector on the start of a section, a tab, or a handed-over environment is passed over, a negated one holds, and
 * any other directive with one is dropped, which is how the file reads to nobody in particular and what every edit of
 * its text works on.
 *
 * A start that holds for a tab or a handed-over environment keeps its selector, as a chord's definition always does
 * (`{define-ukulele: …}`, unless negated): each also names the instrument the music is written for, which a four-line `-banjo` tab is
 * read by (`ChordProTabRetuner`) and a definition is shown to the players of ([ChordProDefinitions]), so [resolved] leaves
 * those lines as written. A tab with no selector is everybody's, moved to each reader's instrument.
 */
public object ChordProConditionals {

    /**
     * Whether [text] could hold a directive with a selector: one walk over its opening braces, which is all a file
     * without any costs before it is read as written. A name with a dash of its own (`{start_of_pre-chorus}`) says yes
     * too.
     */
    public fun mayHold(text: String): Boolean {
        var index = text.indexOf(DIRECTIVE_OPEN)
        while (index >= 0) {
            var end = index + 1
            while (end < text.length && (text[end] == ' ' || text[end] == '\t')) end++
            var hasSeparator = false
            while (end < text.length && text[end].isNamePart()) {
                if (text[end] == SEPARATOR) hasSeparator = true
                end++
            }
            if (hasSeparator) return true
            index = text.indexOf(DIRECTIVE_OPEN, end)
        }
        return false
    }

    /**
     * [text] as the player of the instrument named by any of [selectors] reads it, with as many lines as it has, so
     * that a line of the result is the same line of the file: a directive whose condition holds is written without its
     * selector (but a tab's or a handed-over environment's start, see [ChordProConditionals]), and one whose condition
     * fails is a bare `#` line, as is every line of a section left out. A section with no end of its own ends before the
     * next section's start or `{new_song}`; a tab, a grid, or a handed-over environment, which holds no other, before any
     * environment's start and at any environment's end, as the parser reads it.
     *
     * With no [selectors] every condition fails and every negated one holds: the reader plays an instrument nothing
     * is written for.
     *
     * Where a chord left out may be what tells that the file's `B` is a German B flat, the whole of [text] is first
     * written in the standard notation, so that the rest is still read as the file is.
     */
    public fun resolved(text: String, selectors: List<String>): String {
        if (!mayHold(text)) return text
        val leftOut = mutableListOf<ChordProLineScanner.ScannedLine>()
        val resolved = resolved(text, selectors, onLeftOut = leftOut::add)
        // Converting parses the whole text, which the lines left out tell is seldom needed.
        if (ChordProNotation.isWrittenInStandard(leftOut.joinToString("\n") { it.raw }, leftOut)) return resolved
        val standard = ChordProNotation.convertText(text, ChordNotation.STANDARD, ChordNotation.STANDARD)
        return if (standard == text) resolved else resolved(standard, selectors, onLeftOut = {})
    }

    private fun resolved(text: String, selectors: List<String>, onLeftOut: (ChordProLineScanner.ScannedLine) -> Unit): String {
        val lines = ChordProLines.splitLines(text).toMutableList()
        var isChanged = false
        var leftOut: String? = null
        ChordProLineScanner.read(text).forEach { line ->
            val directive = line.directive
            fun leaveOut() {
                for (index in line.index until line.index + line.writtenLines.size) lines[index] = ChordProVocabulary.SOURCE_COMMENT
                onLeftOut(line)
                isChanged = true
            }
            leftOut?.let { environment ->
                if (directive != null && endsBefore(directive.name, line.isDelegated, environment)) {
                    leftOut = null
                } else {
                    leaveOut()
                    if (directive != null && endsWith(directive.name, environment)) leftOut = null
                    return@forEach
                }
            }
            if (directive == null || line.isDelegated) return@forEach
            val written = line.writtenLines.first()
            val name = nameOn(written) ?: return@forEach
            val condition = conditionOf(name.text)?.takeIf { it.section != null || it.isLine } ?: return@forEach
            if ((condition.selector in selectors) != condition.isNegated) {
                if (!condition.keepsSelector) {
                    lines[line.index] = written.removeRange(name.start + condition.base.length, name.end)
                    isChanged = true
                }
            } else {
                leaveOut()
                leftOut = condition.section
            }
        }
        return if (isChanged) ChordProLines.joinLines(lines, text) else text
    }

    /**
     * The selectors the conditions of [text] name, a negated one's without its `!`. [resolved] answers only whether these
     * are among the reader's, so readers naming the same of them read [text] alike.
     */
    public fun selectorsIn(text: String): Set<String> {
        if (!mayHold(text)) return emptySet()
        return ChordProLineScanner.read(text).mapNotNullTo(mutableSetOf()) { line ->
            if (line.directive == null || line.isDelegated) null else conditionOn(line)?.selector
        }
    }

    /**
     * Whether some reader's [resolved] text may differ from [text] in its metadata (its key, tempo, capo, …) or in its
     * grids and the tempo and time each is played at; false only where it cannot, so that a caller may take the file's
     * answers for every reader's. Every line a condition can change, whether it holds or not, is judged in one walk, and
     * none may be a directive but an environment's start or end (no grid's start among them), a block's (a comment), or one
     * a song is played by alone (a style, a hidden grid, a tab's playing), nor stand in a grid. A line any reader leaves out
     * or reads without its selector may start the song's body, or end an environment, earlier or later, so from the first
     * such line on no other directive may stand either.
     */
    public fun mayChangeMetadataOrGrids(text: String): Boolean {
        if (!mayHold(text)) return false
        // Unlike resolved, which reads no condition inside a section it leaves out, every condition is read here, with
        // a section of its own, since another reader may keep the section around it.
        val leftOut = mutableSetOf<String>()
        var isPastCondition = false
        var isGridOpen = false
        for (line in ChordProLineScanner.read(text)) {
            val directive = line.directive
            if (directive != null) leftOut.removeAll { endsBefore(directive.name, line.isDelegated, it) }
            var isConditional = leftOut.isNotEmpty()
            if (directive != null) leftOut.removeAll { endsWith(directive.name, it) }
            val condition = if (directive == null || line.isDelegated) null else conditionOn(line)
            if (condition != null) {
                isConditional = true
                condition.section?.let(leftOut::add)
            }
            if (isConditional && isGridOpen) return true
            if (directive != null && (isConditional || isPastCondition && !line.isDelegated)) {
                val name = condition?.base ?: directive.name.lowercase()
                if (!isInert(name) || isConditional && ChordProEnvironments.startOfEnvironment(name)?.lowercase() == ChordProVocabulary.GRID) return true
            }
            isPastCondition = isPastCondition || isConditional
            // Where GridEnvironmentSpan finds a grid open, including one holding no line yet.
            if (directive != null && !line.isSourceComment && !ChordProDirectives.hasSelectorSuffix(directive.name)) {
                val start = ChordProEnvironments.startOfEnvironment(directive.name)
                if (start != null) {
                    isGridOpen = start.lowercase() == ChordProVocabulary.GRID
                } else if (ChordProEnvironments.endOfEnvironment(directive.name) != null) {
                    isGridOpen = false
                }
            }
        }
        return false
    }

    /**
     * Whether a [selector] as [selectorOn] gives it (`guitar`, or `guitar!` for everybody but its players) holds for the
     * player of the instrument named by any of [selectors]: the one answer [resolved] gives every directive, for a reader
     * of a song already parsed (a tab's [com.pandulapeter.campfire.chordpro.model.ChordProLine.Tab.selector]). A null
     * [selector] is written for everybody.
     */
    public fun holds(selector: String?, selectors: List<String>): Boolean =
        selector == null || (selector.removeSuffix(NEGATION.toString()) in selectors) != selector.endsWith(NEGATION)

    /**
     * The selector written on [line], a directive's (`guitar` for `{comment-guitar: …}`, `guitar!` for a negated one), a
     * tab's, a delegated environment's, and a definition's included; null for a directive without one and for any other
     * line.
     */
    public fun selectorOn(line: String): String? =
        nameOn(line)?.let { conditionOf(it.text) }?.let { if (it.isNegated) it.selector + NEGATION else it.selector }

    /**
     * Whether [line] is a directive a selector can be written on ([withSelector]): the start of a section, a tab, a
     * grid, or a delegated environment, and every directive ChordPro defines but an environment's end, which goes with
     * its start.
     */
    public fun canTakeSelector(line: String): Boolean {
        if (ChordProDirectives.matchDirective(line.trim()) == null) return false
        val name = nameOn(line)?.text ?: return false
        return conditionOf(name) != null || isSelectable(name.removeSuffix(NEGATION.toString()))
    }

    /**
     * [line] with [selector] written on its directive in place of the one it has (`guitar`, or `guitar!` for everybody
     * but its players), or with none for null; every other character of the line is kept. A short start (`{soc}`) is
     * written out (`{start_of_chorus-guitar}`), since read as written only the long form is the section it starts. A
     * line that [canTakeSelector] refuses is returned as it is.
     */
    public fun withSelector(line: String, selector: String?): String {
        if (!canTakeSelector(line)) return line
        val name = nameOn(line) ?: return line
        val base = conditionOf(name.text)?.base ?: name.text.removeSuffix(NEGATION.toString())
        val writtenBase = line.substring(name.start, name.start + base.length)
        val longBase = ChordProEnvironments.startShortNames[base]?.takeIf { selector != null }?.let { ChordProEnvironments.START_OF_PREFIX + it }
        return line.replaceRange(name.start, name.end, (longBase ?: writtenBase) + selector?.let { SEPARATOR + it }.orEmpty())
    }

    /** The selector written on the line [lineIndex] of [text] ([selectorOn]), null past its last line. */
    public fun selectorOnLine(text: String, lineIndex: Int): String? = ChordProLines.splitLines(text).getOrNull(lineIndex)?.let(::selectorOn)

    /** [text] with its line [lineIndex] written with [selector] ([withSelector]), every other character kept. */
    public fun withSelectorOnLine(text: String, lineIndex: Int, selector: String?): String {
        val lines = ChordProLines.splitLines(text)
        val line = lines.getOrNull(lineIndex) ?: return text
        val written = withSelector(line, selector)
        return if (written == line) text else ChordProLines.joinLines(lines.toMutableList().also { it[lineIndex] = written }, text)
    }

    /**
     * [after], an edit of [before] that added lines (a section, a grid, a comment), with [selector] written on the first
     * line it added that [canTakeSelector], so that what an editor adds is for the players it writes for; [after] itself
     * for a null [selector] or where no added line takes one. The added lines are those between the lines both texts
     * begin and end with.
     */
    public fun withSelectorOnAdded(before: String, after: String, selector: String?): String {
        if (selector == null || before == after) return after
        val old = ChordProLines.splitLines(before)
        val new = ChordProLines.splitLines(after)
        var start = 0
        while (start < old.size && start < new.size && old[start] == new[start]) start++
        var end = 0
        while (end < old.size - start && end < new.size - start && old[old.size - 1 - end] == new[new.size - 1 - end]) end++
        val line = (start until new.size - end).firstOrNull { canTakeSelector(new[it]) } ?: return after
        return withSelectorOnLine(after, line, selector)
    }

    /**
     * The directive a lowercase directive [name] is for some readers, without its selector (`comment` for
     * `comment-guitar` and `comment-guitar!`, `start_of_verse` for `start_of_verse-guitar`), or null for a name that
     * is no condition [resolved] answers (one without a selector, a definition naming its instrument):
     * what an editor shows the line as, since every reader the condition names reads it so.
     */
    internal fun conditionalBaseOf(name: String): String? = conditionOf(name)?.takeIf { it.section != null || it.isLine }?.base

    /** The name of the directive [line] opens with, lowercase, and where it is written; null where it opens with none. */
    private fun nameOn(line: String): Name? {
        var index = 0
        while (index < line.length && line[index].isWhitespace()) index++
        if (index >= line.length || line[index] != DIRECTIVE_OPEN) return null
        index++
        while (index < line.length && line[index].isWhitespace()) index++
        val start = index
        while (index < line.length && line[index].isNamePart()) index++
        return if (index == start) null else Name(start, index, line.substring(start, index).lowercase())
    }

    private class Name(val start: Int, val end: Int, val text: String)

    /**
     * What a directive named [name] says of who it is for, or null for a name without a selector.
     *
     * @property base The directive's own name, as long as it is written.
     * @property section The environment the directive starts, left out whole with it.
     * @property isLine Whether it is a directive of one line that [resolved] answers.
     * @property keepsSelector Whether a start that holds keeps its selector, see [ChordProConditionals].
     */
    private class Condition(val base: String, val selector: String, val isNegated: Boolean, val section: String?, val isLine: Boolean, val keepsSelector: Boolean)

    private fun conditionOf(name: String): Condition? {
        val plain = name.removeSuffix(NEGATION.toString())
        if (NEGATION in plain) return null
        val separator = plain.lastIndexOf(SEPARATOR)
        if (separator <= 0 || separator == plain.lastIndex) return null
        val base = plain.substring(0, separator)
        if (!isSelectable(base)) return null
        val environment = startedEnvironment(base)
        return Condition(
            base = base,
            selector = plain.substring(separator + 1),
            isNegated = plain.length < name.length,
            section = environment?.takeIf { it in sectionEnvironments || it in playerEnvironments },
            // A negated definition names no instrument the shape is for, only who it is kept from, so it is answered as
            // a line: read as written it is a plain `{define}`, whose frets would hand it to the very players it excludes.
            isLine = environment == null && (ChordProDefinitions.selectorOf(base) == null || plain.length < name.length),
            keepsSelector = environment in playerEnvironments,
        )
    }

    /** Whether a selector after [base], a directive's name without one, is read as a selector. */
    private fun isSelectable(base: String) = startedEnvironment(base)?.let { it in sectionEnvironments || it in playerEnvironments }
        ?: (ChordProDirectives.hasSelectorSuffix(base + SEPARATOR) || ChordProDirectives.hasSelectorSuffix(base.replace("color", "colour") + SEPARATOR))

    /** The condition [resolved] answers on the directive [line], or null where it answers none. */
    private fun conditionOn(line: ChordProLineScanner.ScannedLine) =
        nameOn(line.writtenLines.first())?.let { conditionOf(it.text) }?.takeIf { it.section != null || it.isLine }

    /**
     * Whether a directive named [name] (lowercase, without a selector) changes neither the song's metadata nor its grids
     * and their timing wherever it stands outside a grid, see [mayChangeMetadataOrGrids].
     */
    private fun isInert(name: String) = ChordProEnvironments.startOfEnvironment(name) != null ||
        ChordProEnvironments.endOfEnvironment(name) != null || name in ChordProHeaderLayout.blockNames || name in inertNames

    private val inertNames = setOf(ChordProVocabulary.STYLE, ChordProVocabulary.OVER, ChordProVocabulary.HIDDEN, ChordProVocabulary.TAB_PLAY, ChordProVocabulary.TUNE, ChordProVocabulary.MARK)

    /** The environment a directive named [base] starts, in either spelling, or null for any other directive. */
    private fun startedEnvironment(base: String) = ChordProEnvironments.startShortNames[base]
        ?: base.takeIf { it.startsWith(ChordProEnvironments.START_OF_PREFIX) }?.substring(ChordProEnvironments.START_OF_PREFIX.length)

    /**
     * Whether a directive named [name] ends the [environment] left out before it: for one that holds no other (a tab, a
     * grid, a handed-over environment), any environment's start, which the scanner reads as a directive inside a
     * handed-over one only where the parser does ([isDelegated]); for a lyric section, which may hold those, the next
     * section's start.
     */
    private fun endsBefore(name: String, isDelegated: Boolean, environment: String) = when {
        !environment.holdsOthers() -> ChordProEnvironments.startOfEnvironment(name) != null || !isDelegated && (name == NEW_SONG || name == NEW_SONG_SHORT)
        else -> !isDelegated && startsSection(name)
    }

    /** Whether a directive named [name] is the last line of the [environment] left out: its own end, or any for one holding none. */
    private fun endsWith(name: String, environment: String) =
        ChordProEnvironments.endOfEnvironment(name)?.lowercase()?.let { it == environment || !environment.holdsOthers() } == true

    private fun String.holdsOthers() = this != ChordProVocabulary.TAB && this != ChordProVocabulary.GRID && this !in ChordProEnvironments.delegateEnvironments

    /** Whether a directive named [name] starts a section of its own, which ends one left out that has no end line. */
    private fun startsSection(name: String) = name == NEW_SONG || name == NEW_SONG_SHORT ||
        ChordProEnvironments.startOfEnvironment(name)?.lowercase()?.holdsOthers() == true

    private fun Char.isNamePart() = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9' || this == '_' || this == SEPARATOR || this == NEGATION

    /** The environments left out whole where their start's condition fails, beside [playerEnvironments]. */
    private val sectionEnvironments = setOf("chorus", "verse", "bridge", ChordProVocabulary.GRID)

    /**
     * The environments left out whole where their start's condition fails whose selector also names the instrument the
     * music is written for, kept on a start that holds, see [ChordProConditionals].
     */
    private val playerEnvironments = ChordProEnvironments.delegateEnvironments + ChordProVocabulary.TAB

    private const val DIRECTIVE_OPEN = '{'
    private const val SEPARATOR = '-'
    private const val NEGATION = '!'
    private const val NEW_SONG = "new_song"
    private const val NEW_SONG_SHORT = "ns"
}
