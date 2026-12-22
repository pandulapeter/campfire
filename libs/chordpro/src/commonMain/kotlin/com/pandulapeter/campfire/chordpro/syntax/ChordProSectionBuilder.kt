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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.SungOverDirectives
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.CommentPlacement
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.chordpro.model.SectionType

/**
 * Accumulates the lines of the section that is currently open. Sections are appended to [blocks] when they close,
 * so that a comment or a break appearing inside one can be emitted in the right order.
 */
internal class SectionBuilder(
    private val blocks: MutableList<ChordProBlock>,
    private val recordsGroups: Boolean,
) {

    private var type: SectionType? = null
    private var label: String? = null
    private var lineMode: LineMode? = null

    /** The label of the tab or grid environment that is open, which each of its lines carries. */
    private var lineModeLabel: String? = null

    /** The selector of the tab or delegated environment that is open, which each of its lines and comments carries. */
    private var lineModeSelector: String? = null

    /** The delegated environment that is open (`abc`, `textblock`, …), which says what its lines are. */
    private var delegatedEnvironment: String? = null

    /**
     * Whether that environment runs inside a section the file opened around it, the way a tab does, rather than being
     * the section: its `{end_of_…}` then ends only the environment, and the section goes on after it.
     */
    private var isDelegatedInSection = false
    private val lines = mutableListOf<ChordProLine>()

    /**
     * The written line being read and the one after it (past its continued lines), which the parser sets before handing
     * it over: where a [SectionGroup] opened.
     */
    var line = 0
    var lineEnd = 0

    /** Every section emitted so far, as the file writes it once, in order ([SectionGroup]). */
    val groups = mutableListOf<SectionGroup>()

    /** The section running, and the `{x_campfire_over}` lines read while none runs, which head the next one opened. */
    private var group: SectionGroup? = null
    private var heading = SectionGroup(insertAt = 0, isParagraph = false)

    /** The song's tab environments and what each one's directives say, set on its lines by the parser at the end. */
    val tabs = TabEnvironmentReading()

    /** Whether an `{x_campfire_hidden}` line hides the open grid ([ChordProLine.Grid.isHidden]). */
    private var isGridHidden = false

    /**
     * The colour the last `{chordcolour}` asked for (see [ChordProLine.Lyrics.Chord.color]), which every chord read after
     * it takes, across sections, until another one changes it.
     */
    var chordColor: Int? = null

    /** The colour the last `{textcolour}` asked for (see [ChordProLine.Lyrics.color]), kept the way [chordColor] is. */
    var textColor: Int? = null

    /**
     * How many blank lines [close] trimmed off the end of the section, which a continuation [addBlock] opened carries
     * over so that [rejoin] can put them back between the two halves.
     */
    private var trimmedBlankLineCount = 0

    /**
     * Whether [lines] holds anything but blank lines, kept as they are added: an environment keeps its blank lines,
     * and scanning them again for every block that follows would make a file of blanks and comments quadratic.
     */
    var hasContentLine = false
        private set

    /**
     * The `{comment}` a legacy heading section was opened by, which is what is left of it if no line ever
     * follows: a comment that happens to start with a section name is still a line of the user's file, and a
     * section with nothing in it has nowhere to show it.
     */
    private var headingText: String? = null

    var isExplicit = false
        private set

    private var isContinuation = false

    /** Whether the tab environment that is open has had a line yet, see [ChordProLine.Tab.continuesEnvironment]. */
    private var hasTabLine = false

    /**
     * Whether a part of this section was emitted already, so that a block added now stands inside it rather than
     * at its start (see [CommentPlacement]).
     */
    private var hasEmittedLines = false

    /** Where in [blocks] the comments this section opened with are, which [close] moves out of it if no line follows. */
    private val openingComments = mutableListOf<Int>()

    /**
     * Whether the environment that is open has had a line that is not blank, and where in [blocks] the
     * comments written inside it are. These outlive the cut [addBlock] makes, since the environment does, and only
     * the end of the environment reads them ([finishLineMode]).
     */
    private var hasLineModeLine = false

    /** The margins the open grid's shape gives its lines ([GridShapes]), or null where it names none. */
    private var gridMargins: GridShapes.Margins? = null

    /**
     * The `{start_of_grid}`s read so far that hold a line, and the lines read in the one open; one that holds none leaves
     * nothing in the song, so it numbers no grid either.
     */
    private var gridEnvironments = 0
    private var gridLines = 0

    /** The `{start_of_abc}`s read so far that hold a line, which number the tunes as the grids are numbered. */
    private var abcEnvironments = 0
    private val lineModeComments = mutableListOf<Int>()

    /**
     * Whether a `{start_of_tab}`, a `{start_of_grid}` or one of the verbatim environments is open, which says how
     * lines are read and not what section they are in.
     */
    val isInLineMode get() = lineMode != null

    /** Whether one of the environments ChordPro hands to another program is open, see [ChordProDirectives.matchDelegatedDirective]. */
    val isDelegated get() = lineMode == LineMode.VERBATIM

    /** Whether the running paragraph was opened by the tab or grid environment that is open, see [closeLineMode]. */
    private var isOpenedByLineMode = false

    fun open(
        type: SectionType,
        label: String?,
        isExplicit: Boolean,
        headingText: String? = null,
        isContinuation: Boolean = false,
    ) {
        this.type = type
        this.label = label
        this.isExplicit = isExplicit
        this.headingText = headingText
        this.isContinuation = isContinuation
        hasEmittedLines = isContinuation
        if (!isContinuation) isHeadingNext = false
        if (!isContinuation && recordsGroups) {
            val isParagraph = type == SectionType.Paragraph && !isExplicit && headingText == null
            group = SectionGroup(
                insertAt = if (isParagraph) pendingMarks.startAbove(line) else lineEnd,
                isParagraph = isParagraph,
                startLine = line,
                isExplicit = isExplicit,
            ).apply { headedBy(heading) }
            heading = SectionGroup(insertAt = 0, isParagraph = false)
        }
        hasTabLine = false
        isOpenedByLineMode = false
        openingComments.clear()
        lines.clear()
        hasContentLine = false
        trimmedBlankLineCount = 0
    }

    /**
     * A tab or grid environment starts. It never opens a section of its own, but it does need one to live in,
     * so a file that puts tablature outside every environment gets the same implicit paragraph a bare line of
     * lyrics would get - carrying the environment's own label as its heading. Inside a section that is already
     * running the section's own heading wins, and the environment's label is carried by its lines instead
     * ([ChordProLine.Tab.label], [ChordProLine.Grid.label]), which is where a viewer finds "Riff" for the run.
     */
    fun openLineMode(mode: LineMode, label: String?, selector: String? = null, gridMargins: GridShapes.Margins? = null, isHidden: Boolean = false) {
        startLineMode(mode, label, selector, delegatedEnvironment = null)
        this.gridMargins = gridMargins
        isGridHidden = isHidden
        if (mode == LineMode.GRID) gridLines = 0
    }

    /**
     * A delegated environment starts: inside an explicit section it is a run of that section's lines, like a tab, and
     * anywhere else a section of its own, named after it. Only an explicit section holds it, since a blank line or a
     * heading ends any other, and Prettify sets the environment apart from what stands before it with one.
     */
    fun openDelegated(environment: String, sectionType: SectionType, label: String?, selector: String?) {
        val isInSection = isExplicit && lineMode == null
        if (!isInSection) {
            close()
            open(sectionType, label, isExplicit = true)
        }
        startLineMode(LineMode.VERBATIM, label = null, selector = selector, delegatedEnvironment = environment)
        isDelegatedInSection = isInSection
    }

    /** Whether `{end_of_[environment]}` ends only a delegated run inside the section, see [openDelegated]. */
    fun endsDelegatedRun(environment: String) = isDelegatedInSection && environment == delegatedEnvironment

    private fun startLineMode(mode: LineMode, label: String?, selector: String?, delegatedEnvironment: String?) {
        if (lineMode == LineMode.TAB) tabs.close(hasTabLine)
        if (type == null) {
            open(SectionType.Paragraph, label = label, isExplicit = false)
            isOpenedByLineMode = true
        }
        lineMode = mode
        lineModeLabel = label
        lineModeSelector = selector.takeIf { mode != LineMode.GRID }
        gridMargins = null
        this.delegatedEnvironment = delegatedEnvironment
        hasTabLine = false
        hasLineModeLine = false
        lineModeComments.clear()
    }

    /**
     * An environment that opened a paragraph of its own and wrote nothing in it leaves nothing behind: its label
     * names that environment, and a line after it would otherwise be headed by it.
     */
    fun closeLineMode() {
        finishLineMode()
        lineMode = null
        lineModeLabel = null
        lineModeSelector = null
        delegatedEnvironment = null
        isDelegatedInSection = false
        if (isOpenedByLineMode && lines.all { it == ChordProLine.Blank }) close()
        isOpenedByLineMode = false
    }

    /**
     * A `{x_campfire_over}` saying [value] ([SungOverDirectives.read]) at the line being read: the running section's, else
     * the next one's opened. It cuts nothing and opens nothing.
     */
    fun readSungOver(value: SungOverDirectives.Value?) {
        (group?.takeIf { type != null } ?: heading).read(value, line)
        if (type == null) isHeadingNext = true
    }

    /**
     * Whether an `{x_campfire_over}` read while no section ran heads the next section opened, which a style line read
     * before it heads too. A flag cleared by every section opened rather than a look at [heading], which only a reading
     * that records groups replaces.
     */
    private var isHeadingNext = false

    /**
     * The index of every `{x_campfire_style}` line that is the song's ([readStyle]), in order: what a text edit of the
     * song's own style finds its lines by.
     */
    val songStyleLines = mutableListOf<Int>()

    /**
     * A `{x_campfire_style}` naming [name] (as written) at the line being read, and whether it is a section's rather than
     * the song's. While a section runs it is the section's, as an `{x_campfire_over}` would be, unless a tab, grid, or
     * delegated environment is open, whose own it is (a grid's, read by `grid/`'s `GridSectionStyles`; a later version's
     * otherwise), never the lyric section's. While none runs, it heads the next section opened wherever an
     * `{x_campfire_over}` heading that section was read before it (any lines between), as that directive does; else it
     * is the song's.
     */
    fun readStyle(name: String?): Boolean {
        if (type != null) {
            if (lineMode == null) group?.readStyle(name, line)
            if (lineMode == LineMode.TAB) tabs.readStyle(name)
            return true
        }
        if (isHeadingNext) {
            heading.readStyle(name, line)
            return true
        }
        songStyleLines += line
        return false
    }

    /** An `{x_campfire_tab}` saying [value]: the open tab's, and nothing outside one. */
    fun readTabPlay(value: String?) {
        if (lineMode == LineMode.TAB) tabs.readPlay(value)
    }

    val pendingMarks = PendingLyricMarks()

    /** The line just read, not blank, is the running section's last so far ([SectionGroup.endLine]). */
    fun noteLine() {
        if (type != null) group?.endLine = lineEnd - 1
    }

    fun close() {
        finishLineMode()
        lineMode = null
        lineModeLabel = null
        lineModeSelector = null
        delegatedEnvironment = null
        isDelegatedInSection = false
        val type = type ?: return
        pendingMarks.clear()
        trimmedBlankLineCount = 0
        while (lines.isNotEmpty() && lines.last() == ChordProLine.Blank) {
            lines.removeAt(lines.lastIndex)
            trimmedBlankLineCount++
        }
        if (lines.isNotEmpty()) {
            blocks += ChordProBlock.Section(type = type, label = label, lines = lines.toList(), isContinuation = isContinuation)
            group?.let { emitted ->
                if (emitted.blocks.isEmpty()) groups += emitted
                emitted.blocks += blocks.lastIndex
            }
        } else {
            if (!hasEmittedLines) openingComments.forEach { blocks.replaceComment(it) { copy(placement = CommentPlacement.BETWEEN_SECTIONS) } }
            headingText?.let { blocks += ChordProBlock.Comment(it, CommentStyle.PLAIN) }
        }
        openingComments.clear()
        this.type = null
        label = null
        isExplicit = false
        isContinuation = false
        hasTabLine = false
        isOpenedByLineMode = false
        hasEmittedLines = false
        headingText = null
        lines.clear()
        hasContentLine = false
        group = null
    }

    /**
     * A comment in a tab or grid environment that never had a line is not a note about one: there is nothing it
     * would be hidden with, and nothing for the serializer to write it back inside.
     */
    private fun finishLineMode() {
        if (lineMode == null) return
        if (lineMode == LineMode.TAB) tabs.close(hasTabLine)
        if (!hasLineModeLine) lineModeComments.forEach { blocks.replaceComment(it) { copy(isInTabOrGrid = false, isInTab = false, selector = null) } }
        lineModeComments.clear()
    }

    private fun MutableList<ChordProBlock>.replaceComment(index: Int, change: ChordProBlock.Comment.() -> ChordProBlock.Comment) {
        this[index] = (this[index] as ChordProBlock.Comment).change()
    }

    /**
     * Emits a standalone block without losing the section around it: the section is flushed and then reopened.
     * Only a section with lines in it is flushed, so the heading of the one being reopened has already been shown
     * as its label, and the reopened half does not carry [headingText]: were nothing to follow the block, it
     * would otherwise come back as a comment repeating that label. A tab or grid environment that is open carries
     * on in the reopened half. The reopened half is marked as the continuation it is, so that it is neither headed a
     * second time nor left out of a recall of its chorus.
     */
    fun addBlock(block: ChordProBlock) {
        // Blank lines alone are not a part of the section yet: flushed, they would be trimmed away, and the lines
        // after the block would be the continuation of a section that never started.
        val isCut = type != null && hasContentLine
        val placedBlock = if (block is ChordProBlock.Comment) block.placed(isCut) else block
        if (isCut) {
            val type = this.type!!
            val label = this.label
            val isExplicit = this.isExplicit
            // The block interrupts the section and not the tab or grid environment the file is in the middle of:
            // that one ends at its own `{end_of_…}`, which is where the text transposition, the summary and the
            // highlighter end it as well.
            val lineMode = this.lineMode
            val lineModeLabel = this.lineModeLabel
            val lineModeSelector = this.lineModeSelector
            val hasTabLine = this.hasTabLine
            val delegatedEnvironment = this.delegatedEnvironment
            val isDelegatedInSection = this.isDelegatedInSection
            val group = this.group
            this.lineMode = null
            close()
            val trimmedBlankLineCount = this.trimmedBlankLineCount
            blocks += placedBlock
            open(type, label, isExplicit, isContinuation = true)
            this.group = group
            this.trimmedBlankLineCount = trimmedBlankLineCount
            this.lineMode = lineMode
            this.lineModeLabel = lineModeLabel
            this.lineModeSelector = lineModeSelector
            this.hasTabLine = hasTabLine
            this.delegatedEnvironment = delegatedEnvironment
            this.isDelegatedInSection = isDelegatedInSection
        } else {
            blocks += placedBlock
        }
        if (placedBlock is ChordProBlock.Comment) {
            if (placedBlock.placement == CommentPlacement.START_OF_SECTION) openingComments += blocks.lastIndex
            if (placedBlock.isInTabOrGrid) lineModeComments += blocks.lastIndex
        }
    }

    /**
     * Undoes the cut [addBlock] made for a block that was taken out again: the half it emitted is the last of the
     * [blocks], and it becomes the start of the open section once more, with the blank lines [close] trimmed off it
     * and whatever blank lines the continuation holds already. Nothing happens where the block cut nothing.
     */
    fun rejoin() {
        if (!isContinuation || hasContentLine) return
        val removed = blocks.lastOrNull() as? ChordProBlock.Section ?: return
        if (removed.type != type || removed.label != label) return
        blocks.removeAt(blocks.lastIndex)
        group?.let { rejoined ->
            rejoined.blocks.remove(blocks.size)
            if (rejoined.blocks.isEmpty()) groups.remove(rejoined)
        }
        val continued = lines.toList()
        lines.clear()
        lines += removed.lines
        repeat(trimmedBlankLineCount) { lines += ChordProLine.Blank }
        lines += continued
        isContinuation = removed.isContinuation
        hasEmittedLines = removed.isContinuation
        hasContentLine = true
        trimmedBlankLineCount = 0
    }

    /**
     * Where a comment written now stands. Only an environment is a section to the reader: the lines of an implicit
     * paragraph are just lines, unless a legacy heading named them.
     */
    private fun ChordProBlock.Comment.placed(isCut: Boolean): ChordProBlock.Comment {
        val isInSection = type.let { it != null && (isExplicit || lineMode != null || it != SectionType.Paragraph) }
        return copy(
            placement = when {
                !isInSection -> CommentPlacement.BETWEEN_SECTIONS
                isCut || hasEmittedLines -> CommentPlacement.IN_SECTION
                else -> CommentPlacement.START_OF_SECTION
            },
            isInTabOrGrid = lineMode == LineMode.TAB || lineMode == LineMode.GRID,
            isInTab = lineMode == LineMode.TAB,
            selector = lineModeSelector,
        )
    }

    fun addContent(rawLine: String, trimmedLine: String) {
        if (trimmedLine.isEmpty()) {
            when {
                type == null -> Unit
                isExplicit || lineMode != null -> lines += ChordProLine.Blank
                else -> close() // A blank line ends an implicit paragraph or a legacy heading section.
            }
            return
        }
        if (type == null) {
            open(SectionType.Paragraph, label = null, isExplicit = false)
        }
        lines += when (lineMode) {
            LineMode.TAB -> ChordProLine.Tab(
                text = rawLine,
                continuesEnvironment = hasTabLine,
                label = lineModeLabel,
                selector = lineModeSelector,
                environment = tabs.environmentOf(continues = hasTabLine),
            ).also { hasTabLine = true }
            LineMode.GRID -> ChordProLine.Grid(
                tokens = ChordProTokens.parseGridTokens(trimmedLine, gridMargins),
                label = lineModeLabel,
                environment = if (gridLines == 0) gridEnvironments++ else gridEnvironments - 1,
                line = gridLines++,
                isHidden = isGridHidden,
            )
            LineMode.VERBATIM -> verbatimLine(rawLine)
            null -> ChordProParser.parseLyrics(rawLine).withChordColor(chordColor).copy(color = textColor, marks = pendingMarks.take())
        }
        pendingMarks.clear()
        if (lineMode != null) hasLineModeLine = true
        hasContentLine = true
    }

    /** A line of a delegated environment: a text block's is prose, the others' another program's notation. */
    private fun verbatimLine(rawLine: String): ChordProLine {
        val environment = delegatedEnvironment
        return if (environment == null || environment == TEXTBLOCK) {
            ChordProLine.Lyrics(text = rawLine, chords = emptyList())
        } else {
            val tune = if (environment != ABC) null else if (hasLineModeLine) abcEnvironments - 1 else abcEnvironments++
            ChordProLine.Verbatim(text = rawLine, environment = environment, selector = lineModeSelector, tune = tune)
        }
    }

    private fun ChordProLine.Lyrics.withChordColor(color: Int?) = if (color == null) {
        this
    } else {
        copy(chords = chords.map { if (it.isAnnotation) it else it.copy(color = color) })
    }

    private companion object {
        const val TEXTBLOCK = "textblock"
        const val ABC = "abc"
    }
}
