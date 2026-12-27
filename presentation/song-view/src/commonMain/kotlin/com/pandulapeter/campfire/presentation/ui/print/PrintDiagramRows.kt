/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.presentation.ui.chords.ChordDiagramGeometry
import com.pandulapeter.campfire.presentation.ui.songLayout.balancedRowStarts

/** The rows of chord diagrams a song sheet prints in a column [columnWidth] wide, measured and set by [printRows]. */
internal class PrintDiagramRows(
    private val options: PrintSettings,
    private val labels: PrintLabels,
    private val printRows: PrintRows,
    private val columnWidth: Float,
) {

    /**
     * The song's chord diagrams as the song details screen's Chords section has them, in rows of cells each holding the
     * chord's name, under its second name where it has one, over its diagram, sized by the text so that they grow with
     * it, a row being one unit [place] keeps together, under the line naming the instrument and the tuning
     * ([PrintLabels.chordTuning]), which is not selectable for the reason the names are not: the importer would read it
     * back as a line of the song. As on the screen, where the chords are in more than one key, each key's chords
     * ([PrintChord.keyName]) start a row of their own under a line naming the key, set as a label rather than as a chord,
     * part of that row so that it is never left at the foot of a column. A chord a `{chord}` draws where it stands
     * ([placedRows]) is left out, being on the page already.
     */
    fun songRows(chords: List<PrintChord>): List<Row> {
        val diagramRows = rows(chords.filter { it.places.isEmpty() })
        if (diagramRows.isEmpty()) return diagramRows
        return labels.chordTuning?.let { printRows.wrapped(labels.inAppDirection(it, printRows.direction), printRows.detailStyle, isSelectable = false) + diagramRows } ?: diagramRows
    }

    /** The diagrams a `{chord}` asks for where it stands ([PrintChord.places]), from the [first]th of the song's on. */
    fun placedRows(chords: List<PrintChord>, first: Int, count: Int): List<Row> =
        rows((first until first + count).mapNotNull { place -> chords.firstOrNull { place in it.places }?.copy(keyName = null) })

    private fun rows(chords: List<PrintChord>): List<Row> {
        if (!options.showChordDiagrams || chords.isEmpty()) return emptyList()
        val gap = options.fontSize * DIAGRAM_GAP
        val cells = chords.map { chord ->
            val isFretted = chord.geometry is ChordDiagramGeometry.Fretted
            val diagramWidth = options.fontSize * if (isFretted) FRETTED_DIAGRAM_WIDTH else KEYBOARD_DIAGRAM_WIDTH
            val diagramHeight = options.fontSize * if (isFretted) FRETTED_DIAGRAM_HEIGHT else KEYBOARD_DIAGRAM_HEIGHT
            // A degree is music too ("♭VII"), which a right-to-left paragraph would turn into "VII♭".
            val secondLines = (chord.letterName ?: chord.degree.takeIf { options.showChordDegrees })?.let { wrappedNameLines(it, printRows.detailStyle.copy(direction = WritingDirection.LEFT_TO_RIGHT)) }.orEmpty()
            val nameLines = wrappedNameLines(chord.name, printRows.chordStyle)
            val nameEnd = (secondLines + nameLines).maxOf { line -> line.maxOf { printRows.measure(it.text, it.style) } }
            DiagramCell(chord, diagramWidth, diagramHeight, maxOf(diagramWidth, nameEnd).coerceAtMost(columnWidth), secondLines, nameLines)
        }
        // As on the screen, every name stands under the room the section keeps for the second names over them, so that a
        // row's names share a line whichever chords the key counts.
        val secondHeight = cells.maxOf { cell -> cell.secondLines.sumOf { line -> line.lineHeight().toDouble() }.toFloat() }
        val groupStarts = cells.indices.filter { it == 0 || cells[it].chord.keyName != cells[it - 1].chord.keyName }
        val starts = groupStarts.flatMapIndexed { group, start ->
            val end = groupStarts.getOrNull(group + 1) ?: cells.size
            balancedRowStarts(FloatArray(end - start) { cells[start + it].width }, gap, columnWidth).map { start + it }
        }
        val rows = starts.mapIndexed { index, start -> cells.subList(start, starts.getOrNull(index + 1) ?: cells.size) }
        return rows.mapIndexed { index, row ->
            var x = 0f
            val parts = mutableListOf<Part>()
            val diagrams = mutableListOf<PrintDiagram>()
            var headingHeight = 0f
            row.first().chord.keyName?.takeIf { starts[index] in groupStarts }?.let { key ->
                wrappedNameLines(labels.labelled(labels.key, key), printRows.labelStyle).forEach { line ->
                    line.forEach { run -> parts += Part(run.text, x = 0f, y = headingHeight, style = run.style, isSelectable = false) }
                    headingHeight += line.lineHeight()
                }
                headingHeight += gap
            }
            // The diagrams of a row stand on one line, under the name of the cell that takes the most lines.
            val rowNameHeight = headingHeight + secondHeight + row.maxOf { cell -> cell.nameLines.sumOf { line -> line.lineHeight().toDouble() }.toFloat() }
            row.forEach { cell ->
                var lineTop = headingHeight + secondHeight - cell.secondLines.sumOf { line -> line.lineHeight().toDouble() }.toFloat()
                (cell.secondLines + cell.nameLines).forEach { line ->
                    line.forEach { run ->
                        val runX = (cell.width - printRows.measure(run.text, run.style)).coerceAtLeast(0f) / 2
                        parts += Part(run.text, x = x + runX, y = lineTop, style = run.style, isSelectable = false)
                    }
                    lineTop += line.lineHeight()
                }
                diagrams += PrintDiagram(cell.chord.geometry, x = x + (cell.width - cell.diagramWidth) / 2, y = rowNameHeight, width = cell.diagramWidth, height = cell.diagramHeight)
                x += cell.width + gap
            }
            val height = rowNameHeight + row.maxOf { it.diagramHeight } + if (index < rows.lastIndex) gap else 0f
            if (printRows.direction == WritingDirection.RIGHT_TO_LEFT) {
                // A right-to-left song's chords are listed from the right, each name and diagram kept as it reads.
                Row(
                    parts = parts.map { it.copy(x = columnWidth - it.x - printRows.measure(it.text, it.style)) },
                    height = height,
                    diagrams = diagrams.map { it.copy(x = columnWidth - it.x - it.width) },
                )
            } else {
                Row(parts, height, diagrams = diagrams)
            }
        }
    }

    /** [text] in [style] broken into the lines of a diagram's name, each inside the column like every other text of the page. */
    private fun wrappedNameLines(text: String, style: PrintStyle) =
        wrapPrintText(text, columnWidth) { printRows.measure(it, style) }.readAsCut(style.direction).map { listOf(DiagramNamePart(it, style)) }
}

/**
 * One chord of a row of diagrams, [width] wide: its diagram's, or its names' where they are wider, its second name
 * ([PrintChord.letterName] or [PrintChord.degree]) on [secondLines] over the name's [nameLines].
 */
private data class DiagramCell(
    val chord: PrintChord,
    val diagramWidth: Float,
    val diagramHeight: Float,
    val width: Float,
    val secondLines: List<List<DiagramNamePart>>,
    val nameLines: List<List<DiagramNamePart>>,
)

/** A run of a diagram's name line, centered in its cell as the screen centers it. */
private data class DiagramNamePart(
    val text: String,
    val style: PrintStyle,
)

/** As tall as the largest style of its runs, with the line spacing the rest of the page's names have. */
private fun List<DiagramNamePart>.lineHeight() = maxOf { it.style.size } * 1.45f

// The sizes of a diagram and the gap between two, in multiples of the text size: at 12 pt a guitar diagram is about the
// one the song details screen draws at its own text size, and the cells keep that proportion as the text grows.
private const val FRETTED_DIAGRAM_WIDTH = 3.5f
private const val FRETTED_DIAGRAM_HEIGHT = 4.4f
private const val KEYBOARD_DIAGRAM_WIDTH = 4.75f
private const val KEYBOARD_DIAGRAM_HEIGHT = 2.5f
internal const val DIAGRAM_GAP = 0.75f
