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

import com.pandulapeter.campfire.chordpro.voicings.ChordProDefinitions

/**
 * ChordPro's conditional directives: a directive written with a selector after its name (`{capo-guitar: 5}`,
 * `{comment-ukulele: …}`, `{start_of_verse-guitar}`) is for the players of that instrument alone, and one whose selector
 * ends in `!` (`{comment-guitar!: …}`) for everybody but them. A section whose start fails is left out whole, through
 * its `{end_of_…}`.
 *
 * A song is read for somebody by reading [resolved] instead of the file. Nothing else knows who reads: read as written,
 * a selector on a section's start is passed over, a negated one holds, and any other directive with one is dropped,
 * which is how the file reads to nobody in particular and what every edit of its text works on.
 *
 * The selectors of a tab, of an environment handed to another program (`{start_of_abc-piano}`), and of a chord's
 * definition are not conditions of this kind: each names the instrument the music is written for, which
 * `ChordProTabs.select` and [ChordProDefinitions] answer with more than leaving it out, so [resolved] passes them by.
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
     * selector, and one whose condition fails is a bare `#` line, as is every line of a section left out. A section
     * with no end of its own ends before the next section's start or `{new_song}`.
     *
     * With no [selectors] every condition fails and every negated one holds: the reader plays an instrument nothing
     * is written for.
     */
    public fun resolved(text: String, selectors: List<String>): String {
        if (!mayHold(text)) return text
        val lines = ChordProLines.splitLines(text).toMutableList()
        var isChanged = false
        var leftOut: String? = null
        ChordProLineScanner.read(text).forEach { line ->
            val directive = line.directive
            fun leaveOut() {
                for (index in line.index until line.index + line.writtenLines.size) lines[index] = ChordProVocabulary.SOURCE_COMMENT
                isChanged = true
            }
            leftOut?.let { environment ->
                if (directive != null && !line.isDelegated && startsSection(directive.name)) {
                    leftOut = null
                } else {
                    leaveOut()
                    if (directive != null && ChordProEnvironments.endOfEnvironment(directive.name)?.lowercase() == environment) leftOut = null
                    return@forEach
                }
            }
            if (directive == null || line.isDelegated) return@forEach
            val written = line.writtenLines.first()
            val name = nameOn(written) ?: return@forEach
            val condition = conditionOf(name.text)?.takeIf { it.section != null || it.isLine } ?: return@forEach
            if ((condition.selector in selectors) != condition.isNegated) {
                lines[line.index] = written.removeRange(name.start + condition.base.length, name.end)
                isChanged = true
            } else {
                leaveOut()
                leftOut = condition.section
            }
        }
        return if (isChanged) ChordProLines.joinLines(lines, text) else text
    }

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

    /**
     * The index of the line of [text] an editor writes a selector on ([withSelectorOnLine]) for a caret at [offset]: the
     * caret's line where it is a directive that [canTakeSelector], else the start of the grid or of the section that line
     * stands in, where that can take one; null where none can. A tab's or a delegated environment's start is never one,
     * since its selector names what the music is written for, which its own editor asks: a line inside one is the
     * section's.
     */
    public fun selectableLineAt(text: String, offset: Int): Int? {
        val lineStarts = ChordProLines.lineStartOffsets(text)
        var lineIndex = 0
        while (lineIndex < lineStarts.lastIndex && lineStarts[lineIndex + 1] <= offset) lineIndex++
        var sectionStart: Int? = null
        var gridStart: Int? = null
        for (line in ChordProLineScanner.scan(text)) {
            val directive = line.directive?.takeUnless { line.isDelegated }
            val started = directive?.let { ChordProEnvironments.startOfEnvironment(it.name)?.lowercase() }
            val isOwnStart = started != null && (started == ChordProVocabulary.TAB || started in ChordProEnvironments.delegateEnvironments)
            if (line.index == lineIndex) {
                if (directive != null && !isOwnStart && canTakeSelector(line.raw)) return lineIndex
                return gridStart.takeIf { line.environment == ChordProVocabulary.GRID } ?: sectionStart
            }
            when {
                started == ChordProVocabulary.GRID -> gridStart = line.index
                started != null && !isOwnStart -> sectionStart = line.index.takeIf { canTakeSelector(line.raw) }
                directive == null -> Unit
                ChordProEnvironments.endOfEnvironment(directive.name)?.lowercase() == ChordProVocabulary.GRID -> gridStart = null
                ChordProEnvironments.endOfEnvironment(directive.name)?.lowercase().let { it != null && it != ChordProVocabulary.TAB && it !in ChordProEnvironments.delegateEnvironments } ->
                    sectionStart = null
            }
        }
        return null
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
     * The directive a lowercase directive [name] is for some readers, without its selector (`comment` for
     * `comment-guitar` and `comment-guitar!`, `start_of_verse` for `start_of_verse-guitar`), or null for a name that
     * is no condition [resolved] answers (one without a selector, a tab's, a delegated environment's, a definition's):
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
     * @property section The environment the directive starts where it is a section or a grid, left out whole with it.
     * @property isLine Whether it is a directive of one line that [resolved] answers.
     */
    private class Condition(val base: String, val selector: String, val isNegated: Boolean, val section: String?, val isLine: Boolean)

    private fun conditionOf(name: String): Condition? {
        val plain = name.removeSuffix(NEGATION.toString())
        if (NEGATION in plain) return null
        val separator = plain.lastIndexOf(SEPARATOR)
        if (separator <= 0 || separator == plain.lastIndex) return null
        val base = plain.substring(0, separator)
        if (!isSelectable(base)) return null
        val section = startedEnvironment(base)?.takeIf { it in sectionEnvironments }
        return Condition(
            base = base,
            selector = plain.substring(separator + 1),
            isNegated = plain.length < name.length,
            section = section,
            isLine = startedEnvironment(base) == null && ChordProDefinitions.selectorOf(base) == null,
        )
    }

    /** Whether a selector after [base], a directive's name without one, is read as a selector. */
    private fun isSelectable(base: String) = startedEnvironment(base)?.let { it in sectionEnvironments || it in playerEnvironments }
        ?: (ChordProDirectives.hasSelectorSuffix(base + SEPARATOR) || ChordProDirectives.hasSelectorSuffix(base.replace("color", "colour") + SEPARATOR))

    /** The environment a directive named [base] starts, in either spelling, or null for any other directive. */
    private fun startedEnvironment(base: String) = ChordProEnvironments.startShortNames[base]
        ?: base.takeIf { it.startsWith(ChordProEnvironments.START_OF_PREFIX) }?.substring(ChordProEnvironments.START_OF_PREFIX.length)

    /** Whether a directive named [name] starts a section of its own, which ends one left out that has no end line. */
    private fun startsSection(name: String) = name == NEW_SONG || name == NEW_SONG_SHORT ||
        ChordProEnvironments.startOfEnvironment(name)?.lowercase()?.let { it != ChordProVocabulary.TAB && it != ChordProVocabulary.GRID && it !in ChordProEnvironments.delegateEnvironments } == true

    private fun Char.isNamePart() = this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9' || this == '_' || this == SEPARATOR || this == NEGATION

    /** The environments left out whole where their start's condition fails. */
    private val sectionEnvironments = setOf("chorus", "verse", "bridge", ChordProVocabulary.GRID)

    /** The environments whose selector names the instrument the music is written for, see [ChordProConditionals]. */
    private val playerEnvironments = ChordProEnvironments.delegateEnvironments + ChordProVocabulary.TAB

    private const val DIRECTIVE_OPEN = '{'
    private const val SEPARATOR = '-'
    private const val NEGATION = '!'
    private const val NEW_SONG = "new_song"
    private const val NEW_SONG_SHORT = "ns"
}
