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

import com.pandulapeter.campfire.chordpro.convert.SongStructure.Line
import com.pandulapeter.campfire.chordpro.convert.SongStructure.Part

/**
 * The body built so far: the parts closed, the loose lines since the last one, and the section, tab, or grid run open
 * around the next line. Whether a blank line parts what comes next, and whether a wrapped row joins the line above,
 * is read from the last line this would write, so the structure says exactly what the written song shows.
 */
internal class SongStructureBuilder {
    /** Whether a heading names only the paragraph under it, as where the sheet heads or numbers no verse. */
    var namesParagraphs = false

    private val parts = mutableListOf<Part>()
    private val loose = mutableListOf<Line>()
    private var section: OpenSection? = null
    private var run: OpenRun? = null
    val pendingChanges = mutableListOf<String>()
    val sections = SongSections()

    private class OpenSection(val type: String, val label: String?, val ends: End, val isNumbered: Boolean) {
        val lines = mutableListOf<Line>()

        /** Whether it holds lyrics or chords, rather than only blank lines, comments, and runs. */
        var hasText = false
    }

    /**
     * What ends an open section before the next heading does: nothing, the blank line after the one stanza it names, or
     * the first lyric after what is only played in it, unless its look does ([SongSections.endsAt]); or the line its label
     * tells ([ChordSheetChorusLabels.Label.until]) and nothing else.
     */
    private enum class End { AT_HEADING, AT_BLANK, AT_LYRIC, AT_LINE }

    private class OpenRun(val isTab: Boolean, val label: String?, val lines: MutableList<Line> = mutableListOf()) {
        fun closed(): Line = if (isTab) Line.TabRun(label, lines.toList()) else Line.GridRun(label, lines.toList())
    }

    val isInSection get() = section != null
    val isChorusUnsung get() = section?.let { it.type == "chorus" && !it.hasText } == true
    val isInTab get() = run?.isTab == true
    val isInGrid get() = run?.isTab == false

    /** The innermost open container, which the next line goes into. */
    private val container get() = run?.lines ?: section?.lines ?: loose

    fun add(line: Line) {
        if (run == null && (line is Line.Lyric || line is Line.Chords)) section?.hasText = true
        container += line
    }

    /** The last line the song so far would write, its opening directive where the innermost container is empty. */
    private fun lastWritten(): String? {
        run?.let { return it.lines.lastOrNull()?.let(::lastWritten) ?: SongWriter.write(it.closed()).first() }
        section?.let { return it.lines.lastOrNull()?.let(::lastWritten) ?: SongWriter.write(Part.Section(it.type, it.label, emptyList())).first() }
        return loose.lastOrNull()?.let(::lastWritten) ?: parts.lastOrNull()?.let { SongWriter.write(it).last() }
    }

    private fun lastWritten(line: Line) = SongWriter.write(line).last()

    /** Whether the open container's last line is one of the song's, rather than a blank line or its opening. */
    fun endsInContent() = container.lastOrNull().let { it != null && it != Line.Blank }

    fun endsInText() = lastWritten()?.isNotBlank() == true

    /**
     * A lyric line, or where it [continues] the one before (a row a narrow column wrapped), the rest of that line.
     */
    fun addLyric(line: String, continues: Boolean) {
        val previous = lastWritten()
        if (continues && previous != null && previous.isNotBlank() && !previous.startsWith('{')) {
            container[container.lastIndex] = Line.Lyric(ChordSheetWrappedLines.join(previous, line))
        } else add(Line.Lyric(line))
    }

    /** The label printed over the next tab, which it opens with. */
    var pendingTabLabel: String? = null

    /**
     * A heading no section opens for, which ends the lyrics before it only after a blank line; without one it would be a
     * comment inside them, and what follows their continuation.
     */
    fun addComment(label: String) {
        if (endsInText()) add(Line.Blank)
        add(Line.Comment(label, isBoxed = false))
    }

    fun openTab() {
        run = OpenRun(isTab = true, label = pendingTabLabel)
        pendingTabLabel = null
    }

    /** The shape printed over the next grid, which it opens with. */
    var pendingGridShape: String? = null

    fun openGrid() {
        run = OpenRun(isTab = false, label = pendingGridShape)
        pendingGridShape = null
    }

    fun closeTab() { if (isInTab) closeRun() }
    fun closeGrid() { if (isInGrid) closeRun() }

    private fun closeRun() {
        val closed = run?.closed() ?: return
        run = null
        add(closed)
    }

    /** A verse its [number] opened, which names its stanza alone where [isStanza]. */
    fun openNumbered(number: String, isStanza: Boolean) = open("verse", number, if (isStanza) End.AT_BLANK else End.AT_HEADING, isNumbered = true)

    /** A chorus its [label] opened on its own first line. */
    fun openLabelled(label: String) = open("chorus", label, End.AT_LINE, isNumbered = false)

    /** Ends a numbered verse where a chorus starts, which its number does not name. */
    fun closeNumbered() { if (section?.let { it.isNumbered && it.hasText } == true) closeSection() }

    fun open(type: String, label: String) =
        open(type, label, if (namesParagraphs) End.AT_BLANK else End.AT_HEADING, isNumbered = false)

    /** A section over what is only played, which no heading of the lyrics' own ends. */
    fun openInstrumental(type: String, label: String) = open(type, label, End.AT_LYRIC, isNumbered = false)

    private fun open(type: String, label: String, ends: End, isNumbered: Boolean) {
        openSection(OpenSection(type, label, ends, isNumbered))
        sections.opened()
    }

    /** Ends a section that names its stanza alone at the blank line under it, unless a headed one [goesOn] after it. */
    fun closeStanza(goesOn: () -> Boolean) {
        val open = section ?: return
        if (open.ends == End.AT_BLANK && open.hasText && (open.isNumbered || !goesOn())) closeSection()
    }

    /** A chorus no heading names, set apart by its type alone, which a return to plain type ends. */
    fun openChorus() {
        if (section != null || run != null) return
        if (endsInText()) add(Line.Blank)
        openSection(OpenSection("chorus", label = null, End.AT_HEADING, isNumbered = false))
        sections.openedUnlabelled()
    }

    private fun openSection(opened: OpenSection) {
        if (loose.isNotEmpty()) parts += Part.Loose(loose.toList())
        loose.clear()
        section = opened
    }

    /**
     * A lyric of [look]: a section set apart from the verses ends where the lyrics return to their look
     * ([SongSections.endsAt]).
     */
    fun follow(look: ChordSheetLook, text: String) {
        if (section?.ends != End.AT_LINE && sections.endsAt(look)) closeBeforeBlanks(isReturn = true)
        sections.record(look, text, isInSection = section != null)
    }

    /** A section ending mid-song ends with its last line, before the blank lines parting it from what follows. */
    private fun closeBeforeBlanks(isReturn: Boolean) {
        val lines = section!!.lines
        val blanks = lines.takeLastWhile { SongWriter.write(it).singleOrNull()?.isBlank() == true }.size
        repeat(blanks) { lines.removeAt(lines.lastIndex) }
        closeSection(isReturn)
        repeat(blanks) { add(Line.Blank) }
    }

    /** Ends the open section at a rule drawn under it: a sheet draws one to part a legend or notes from the song. */
    fun closeAtDivider() { if (section != null) closeBeforeBlanks(isReturn = false) }

    /** Ends an instrumental section where the lyrics start, which no heading of their own opened. */
    fun closeInstrumental() { if (section?.ends == End.AT_LYRIC) closeBeforeBlanks(isReturn = false) }

    fun closeSection(isReturn: Boolean = false) {
        val open = section ?: return
        // Chords played on their own after the section's last words, with any note on them, lead to the next one; one alone is their last bar.
        val sung = open.lines.indexOfLast { it !is Line.Chords && it != Line.Blank && !isNote(it) }
        val interlude = (sung + 1..open.lines.lastIndex).firstOrNull { open.lines[it] == Line.Blank }
            ?.takeIf { open.lines.getOrNull(sung) is Line.Lyric && open.lines.drop(sung + 1).sumOf { line -> (line as? Line.Chords)?.text?.count { it == '[' } ?: 0 } > 1 }
        val after = if (interlude == null) emptyList() else open.lines.drop(interlude).also { repeat(it.size) { open.lines.removeAt(open.lines.lastIndex) } }
        sections.closed(open.type, isReturn)
        section = null
        parts += Part.Section(open.type, open.label, open.lines.toList())
        loose += after
    }

    /** Whether [line] is a remark in brackets (`(Play once)`), with or without chords over it. */
    private fun isNote(line: Line) = line is Line.Lyric && line.text.replace(inlineChord, "").trim().let { it.startsWith('(') && it.endsWith(')') }

    fun flushChanges() {
        pendingChanges.forEach { add(Line.Change(it)) }
        pendingChanges.clear()
    }

    fun built(): List<Part> = if (loose.isEmpty()) parts.toList() else parts + Part.Loose(loose.toList())

    private companion object {
        val inlineChord = Regex("\\[[^\\[\\]]*\\]")
    }
}
