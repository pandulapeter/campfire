/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import com.pandulapeter.campfire.presentation.ui.notation.AbcTune
import com.pandulapeter.campfire.presentation.ui.notation.NotationDrawing
import com.pandulapeter.campfire.presentation.ui.notation.groupStartOffsetsOf
import com.pandulapeter.campfire.abc.api.AbcSystem
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.textDirection
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.data.model.preferences.PrintSettings
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.presentation.ui.pictures.withPictureSizes
import com.pandulapeter.campfire.presentation.ui.songLayout.joinCutSections
import com.pandulapeter.campfire.presentation.ui.pictures.SongImageSize
import com.pandulapeter.campfire.presentation.ui.songLayout.withNumberedSections
import com.pandulapeter.campfire.presentation.ui.state.setlists.setlistBreakText
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * [this] with what the app's own Features take away left out too: the scales with the Scales switch, and the tempo and the
 * time signature with the Metronome one. The options themselves are kept as they were chosen, since a switch only hides, and
 * switched back on the export prints them again. The song preferences, how the reader has songs drawn on the screen, take
 * nothing away.
 */
fun PrintSettings.withinFeatures(areScalesEnabled: Boolean, isMetronomeEnabled: Boolean) = copy(
    showScales = showScales && areScalesEnabled,
    showTempo = showTempo && isMetronomeEnabled,
)

/**
 * A single layout for the preview and export. Measuring is supplied by the same Compose text renderer that draws
 * both. A lyric/chord pair is indivisible; a section that fits in a column is kept together. Longer sections flow
 * through columns and pages without reducing the requested size or clipping the remainder.
 *
 * It suspends every few milliseconds: the layout shares the main thread with the app it is shown in, and only while it is
 * suspended can a frame be drawn and a newer choice of options cancel a stale layout.
 */
suspend fun layoutPrintDocument(
    source: PrintSource,
    settings: PrintSettings,
    labels: PrintLabels,
    measureText: (text: String, style: PrintStyle) -> Float,
    notations: Map<String, Map<AbcTune, NotationDrawing>> = emptyMap(),
    measureLyric: PrintLyricMeasure? = null,
    imageSizes: Map<String, SongImageSize> = emptyMap(),
): PrintDocument = PrintLayouter(
    options = settings.normalized().withoutLooksOfHiddenChords(),
    labels = labels,
    measureText = measureText,
    measureLyric = measureLyric,
    notations = notations,
    imageSizes = imageSizes,
).layout(source)

/**
 * [this] with how the chords are drawn left out along with the chords, as the boxes of both fold away with them: a tab's
 * and a staff's chords, and the remarks among the words, are otherwise drawn by a choice nothing on the screen can change.
 */
private fun PrintSettings.withoutLooksOfHiddenChords() = copy(
    showChordsInline = showChordsInline && showChords,
    showChordBackgrounds = showChordBackgrounds && showChords,
)

/** How wide a column of the song sheets is, in PDF points: what an engraved tune is rendered for. */
internal fun printColumnWidth(settings: PrintSettings): Float = settings.normalized().let { options ->
    val width = if (options.isLandscape) options.paper.height else options.paper.width
    (width - 2 * options.marginPoints - COLUMN_GUTTER * (options.columns - 1)) / options.columns
}

/**
 * The PDF points one SVG unit of an engraved tune is printed at where its column allows: its chord symbols and lyrics,
 * set at [AbcSystem.TEXT_SIZE] units, then come out as large as the song's own, as on screen.
 */
internal fun printNotationUnit(settings: PrintSettings) = settings.fontSize / AbcSystem.TEXT_SIZE

private val PrintSettings.marginPoints get() = marginMm * 72f / 25.4f
private const val COLUMN_GUTTER = 18f
private val LAYOUT_SLICE = 8.milliseconds

/**
 * One layout run: the geometry and the styles the options give, and the cursor ([column] and [y] on the last page) that
 * [place] moves on. The rows of a block are built first and placed whole, so that whether they fit is decided once.
 */
private class PrintLayouter(
    private val options: PrintSettings,
    private val labels: PrintLabels,
    measureText: (text: String, style: PrintStyle) -> Float,
    measureLyric: PrintLyricMeasure?,
    private val notations: Map<String, Map<AbcTune, NotationDrawing>>,
    private val imageSizes: Map<String, SongImageSize>,
) {
    private val width = if (options.isLandscape) options.paper.height else options.paper.width
    private val height = if (options.isLandscape) options.paper.width else options.paper.height
    private val margin = options.marginPoints
    private val gutter = COLUMN_GUTTER

    /** The columns being filled: the song sheets' by default, the running order's while it is laid out. */
    private var columns = options.columns
    private var columnWidth = columnWidthFor(columns)

    /** Where a column after the first starts on the current page: below a heading the running order spans the page with. */
    private var columnTop = 0f
    private val bottom = height - margin - if (options.showPageNumbers) 18f else 0f
    private val capacity = bottom - margin
    private val headingGap = options.fontSize * 0.8f

    private val printRows = PrintRows(
        options = options,
        labels = labels,
        columnWidth = columnWidth,
        capacity = capacity,
        measureText = measureText,
        measureLyric = measureLyric,
    ).also { it.imageSizes = imageSizes }
    private val diagramRows = PrintDiagramRows(options, labels, printRows, columnWidth)

    private val pages = mutableListOf<PageContent>()
    private var column = 0
    private var y = margin
    private var sliceStart = TimeSource.Monotonic.markNow()

    suspend fun layout(source: PrintSource): PrintDocument {
        page()
        printRows.areMarksShown = source.areDrawingsShown && options.showDrawings
        // Only a setlist has a running order to print instead of its song sheets; any other source always prints them.
        val hasSongSheets = !source.hasRunningOrder || options.includeSongSheets
        if (source.hasRunningOrder && options.includeSetlistOverview) {
            overview(source)
            // Song sheets follow the running order on a fresh page, including in the compact layout.
            if (hasSongSheets) newPage()
        }
        if (hasSongSheets) source.songs.forEachIndexed { index, entry ->
            pauseIfDue()
            if (index > 0 && options.startSongsOnNewPage) newPage()
            song(entry, showsTitle = options.showTitle || source.hasSeveralSongs)
        }
        return finish()
    }

    /**
     * Lets a frame be drawn once [LAYOUT_SLICE] has gone by since the last one. A delay rather than a `yield()`: the
     * layout runs on the dispatcher of the composition that shows it, which runs everything queued on it, a coroutine
     * that yielded included, before it goes on to the frame, so a songbook would be laid out whole with the app frozen.
     */
    private suspend fun pauseIfDue() {
        if (sliceStart.elapsedNow() < LAYOUT_SLICE) return
        delay(1)
        sliceStart = TimeSource.Monotonic.markNow()
    }

    private fun columnWidthFor(count: Int) = (width - 2 * margin - gutter * (count - 1)) / count

    private fun page() {
        pages.add(PageContent())
        column = 0
        y = margin
        columnTop = margin
    }

    private fun nextColumn() {
        if (column + 1 < columns) {
            column++
            y = columnTop
        } else {
            page()
        }
    }

    private fun newPage() {
        if (pages.isNotEmpty() && pages.last().hasContent) page()
    }

    private fun space(amount: Float) {
        y = (y + amount).coerceAtMost(bottom)
    }

    /**
     * Puts [rows] under the cursor: [keepWhole] rows that fit a column start a new one rather than being split, and
     * otherwise at least their first two rows go together. Rows holding sheet music always flow on from where the cursor
     * is, a staff system to a row: a tune runs to many systems, and moving it whole would leave most of a page blank.
     */
    private fun place(rows: List<Row>, keepWhole: Boolean = true) {
        val total = rows.height()
        val firstRows = rows.take(2).height()
        val fitsWhole = keepWhole && !rows.holdsSheetMusic() && total <= capacity
        if ((fitsWhole && y + total > bottom) || (!fitsWhole && firstRows <= capacity && y + firstRows > bottom)) nextColumn()
        rows.forEach { row ->
            if (y + row.height > bottom) nextColumn()
            // A right-to-left song's columns are filled from the right, as the screen fills them.
            val x = if (printRows.direction == WritingDirection.RIGHT_TO_LEFT) {
                width - margin - columnWidth - column * (columnWidth + gutter)
            } else {
                margin + column * (columnWidth + gutter)
            }
            row.parts.forEach { part -> pages.last().texts.add(PrintText(part.text, x + part.x, y + part.y, part.style, part.isSelectable, part.formatting, part.isDrawn, part.hidden)) }
            row.rules.forEach { rule -> pages.last().rules.add(rule.copy(x = x + rule.x, y = y + rule.y)) }
            row.boxes.forEach { box -> pages.last().boxes.add(box.copy(x = x + box.x, y = y + box.y)) }
            row.diagrams.forEach { diagram -> pages.last().diagrams.add(diagram.copy(x = x + diagram.x, y = y + diagram.y)) }
            row.notations.forEach { notation -> pages.last().notations.add(notation.copy(x = x + notation.x, y = y + notation.y)) }
            row.images.forEach { image -> pages.last().images.add(image.copy(x = x + image.x, y = y + image.y)) }
            row.marks.forEach { mark -> pages.last().marks.add(mark.movedBy(x, y)) }
            y += row.height
        }
    }

    /**
     * The setlist's title, its date and description, across the page, then one entry per song in its running order, in
     * the running order's own columns ([PrintSettings.overviewColumns]), which start under the heading on its page. The
     * date, the description, and the songs' artists and notes follow [PrintSettings.showOverviewDetails], not the song sheets'
     * artist option. The setlist's breaks stand between its songs, unnumbered.
     */
    private suspend fun overview(source: PrintSource) {
        columns = 1
        columnWidth = columnWidthFor(columns)
        place(printRows.wrapped(source.title, printRows.titleStyle, columnWidth))
        if (options.showOverviewDetails) {
            source.date?.let { place(printRows.wrapped(labels.inAppDirection(it), width = columnWidth)) }
            if (source.description.isNotBlank()) place(printRows.wrapped(source.description, width = columnWidth))
        }
        space(options.fontSize.toFloat())
        columns = options.overviewColumns
        columnWidth = columnWidthFor(columns)
        columnTop = y
        source.songs.forEach { entry ->
            pauseIfDue()
            entry.breaks.forEach(::overviewBreak)
            val detail = entry.song?.metadata?.key?.takeIf { options.showKey }?.let { " (${labels.labelled(labels.key, it)})" }.orEmpty()
            val missing = if (entry.song == null) " [${labels.inAppDirection(labels.missing)}]" else ""
            val title = printRows.wrapped("${entry.index}. ${entry.title.setApart()}$detail$missing", printRows.chordStyle, columnWidth)
            val artist = if (options.showOverviewDetails && !entry.artist.isNullOrBlank()) {
                printRows.wrapped(entry.artist, printRows.overviewArtistStyle, columnWidth)
            } else {
                emptyList()
            }
            val note = if (options.showOverviewDetails && entry.note.isNotBlank()) printRows.wrapped(entry.note, width = columnWidth) else emptyList()
            place(title + artist + note)
            space(options.fontSize / 2f)
        }
        source.closingBreaks.forEach(::overviewBreak)
        columns = options.columns
        columnWidth = columnWidthFor(columns)
    }

    private fun overviewBreak(setlistBreak: Setlist.Break) {
        space(options.fontSize / 2f)
        place(printRows.wrapped(setlistBreakText(setlistBreak, labels.unnamedBreak), printRows.detailStyle, columnWidth))
        space(options.fontSize.toFloat())
    }

    /**
     * One song sheet: its heading, how it is played, its chord diagrams and its scales, then its blocks. Only one song's
     * sheet goes without its title ([showsTitle]): several are told apart by theirs.
     */
    private suspend fun song(entry: PrintSong, showsTitle: Boolean) {
        printRows.notations = notations[entry.fileName].orEmpty()
        val direction = entry.song?.textDirection
        // Columns filled from the other side would run into the ones the song before filled, so a song turning the
        // direction starts a page of its own.
        if (columns > 1 && (direction == WritingDirection.RIGHT_TO_LEFT) != (printRows.direction == WritingDirection.RIGHT_TO_LEFT)) newPage()
        printRows.direction = direction
        printRows.notation = entry.notationChords.notation
        val title = entry.index?.let { "$it. ${entry.title}" } ?: entry.title
        val heading = (if (showsTitle) printRows.wrapped(title, printRows.titleStyle) else emptyList()).toMutableList()
        if (options.showMetadata) entry.artist?.takeIf { it.isNotBlank() }?.let { heading += printRows.wrapped(it) }
        entry.song?.let { heading += printRows.detailRows(playingDetails(entry, it)) }
        // The heading travels with the first segment that prints anything (a missing song's notice standing in for it),
        // or with the chord diagrams and scales where the song has them: that segment whole where heading and segment fit
        // a column together, otherwise its first two rows, after which it flows on from under its heading. A break before
        // the first segment is ignored, since the heading has just started the song where it is. The blocks are grouped
        // as the screen groups them, which joins a change of tempo or time or a diagram over exactly where it is not shown.
        val groups = entry.song?.withPictureSizes(imageSizes)?.blocks.orEmpty().withNumberedSections(labels.sections.copy(shouldNumberSections = options.showSectionNumbers)).joinCutSections(
            joinsTimings = !options.showTempo,
            joinsDiagram = { place -> !options.showChordDiagrams || entry.chords.none { place in it.places } },
        )
        // Worked out once rather than kept while placing, since the groups up to the first that prints are asked for twice.
        val startOffsets = groupStartOffsetsOf(groups)
        val chordRows = entry.song?.let { diagramRows.songRows(entry.chords).withSpaceBetween(scaleRows(entry.scales)) }.orEmpty()
        val diagramStarts = groups.runningFold(0) { count, group -> count + group.count { it is ChordProBlock.ChordDiagram } }
        val headingHeight = heading.height() + if (heading.isEmpty()) 0f else headingGap
        // A picture the song starts with takes what its heading leaves of a column (a point less, for what adding heights
        // up rounds), or a tall one would leave the heading alone on a page; under a heading taller than that it would be
        // shrunk to nothing much, and has the next column.
        val heightUnderHeading = (capacity - headingHeight - 1f).takeIf { chordRows.isEmpty() && it >= capacity / 2 } ?: capacity
        fun segmentsOf(index: Int, isUnderHeading: Boolean) = if (groups[index].first() is ChordProBlock.ChordDiagram) {
            listOf(diagramRows.placedRows(entry.chords, first = diagramStarts[index], count = groups[index].size))
        } else {
            printRows.groupSegments(groups[index], columnWidth, startOffsets[index], imageHeight = if (isUnderHeading) heightUnderHeading else capacity)
        }
        var firstGroup = -1
        var firstSegment = -1
        var firstBlockRows = if (entry.song == null) printRows.wrapped(labels.missing) else emptyList()
        for ((index, group) in groups.withIndex()) {
            if (group.isBreak()) continue
            val segments = segmentsOf(index, isUnderHeading = true)
            firstSegment = segments.indexOfFirst { it.isNotEmpty() }
            if (firstSegment >= 0) {
                firstGroup = index
                firstBlockRows = segments[firstSegment]
                break
            }
        }
        val firstRows = chordRows.ifEmpty { firstBlockRows }
        val keepFirstWhole = !firstRows.holdsSheetMusic() && headingHeight + firstRows.height() <= capacity
        val together = headingHeight + if (keepFirstWhole) firstRows.height() else firstRows.take(2).height()
        if (firstRows.isNotEmpty() && together <= capacity && y + together > bottom) nextColumn()
        place(heading)
        if (heading.isNotEmpty()) space(headingGap)
        if (chordRows.isNotEmpty()) {
            place(chordRows, keepWhole = keepFirstWhole)
            space(options.fontSize * 0.65f)
        }
        if (entry.song == null) {
            place(firstRows, keepWhole = keepFirstWhole)
        } else if (firstGroup >= 0) {
            var timingRows = emptyList<Row>()
            groups.forEachIndexed { index, group ->
                pauseIfDue()
                when {
                    index < firstGroup -> Unit
                    group.isBreak() -> if (y > margin) nextColumn()
                    // A change of tempo or time is kept with what it is written above, the way a heading is; one with
                    // nothing printed after it says nothing and is left out.
                    index > firstGroup && group.singleOrNull() is ChordProBlock.Timing -> timingRows = segmentsOf(index, isUnderHeading = false).single()
                    else -> {
                        val segments = segmentsOf(index, isUnderHeading = index == firstGroup).let { if (index == firstGroup) it.drop(firstSegment) else it }
                        var hasPlaced = false
                        segments.forEachIndexed { segmentIndex, rows ->
                            // A break inside a section starts a new column whether or not anything after it prints.
                            if (segmentIndex > 0 && y > margin) nextColumn()
                            if (index == firstGroup && segmentIndex == 0) {
                                if (chordRows.isEmpty()) place(rows, keepWhole = keepFirstWhole) else place(rows)
                                hasPlaced = true
                            } else if (rows.isNotEmpty()) {
                                place(timingRows + rows)
                                timingRows = emptyList()
                                hasPlaced = true
                            }
                        }
                        if (hasPlaced) space(options.fontSize * 0.65f)
                    }
                }
            }
        }
        space(options.fontSize.toFloat())
    }

    /**
     * The song's suggested scales as its Scales section has them: under the heading, the home's line first, then a line
     * for each other part and chord worth a scale of its own, titled by it. None of it is selectable, for the reason the
     * diagrams' names are not: the importer would read the lines back as the song's own.
     */
    private fun scaleRows(scales: List<PrintScaleRow>): List<Row> {
        if (!options.showScales || scales.isEmpty()) return emptyList()
        val heading = labels.scales?.let { printRows.wrapped(it, printRows.labelStyle, isSelectable = false) }.orEmpty()
        return heading + scales.flatMap { row ->
            printRows.wrapped(row.title?.let { labels.labelledLine(labels.labelled(it, row.text), printRows.direction) } ?: labels.inAppDirection(row.text, printRows.direction), printRows.detailStyle, isSelectable = false)
        }
    }

    /** [this] and [other] one after the other, a diagrams' gap between them where both have rows. */
    private fun List<Row>.withSpaceBetween(other: List<Row>) = when {
        isEmpty() -> other
        other.isEmpty() -> this
        else -> this + Row(emptyList(), options.fontSize * DIAGRAM_GAP) + other
    }

    /**
     * How [song] is played, in the key it is printed in: the key, the transposition that took it there and the capo
     * where there is one, then the tempo and the time signature — each only where the song names it, since a value the
     * file never gave would come back from an import as the song's own. The transposition is named rather than undone,
     * so that a band reading from the page knows the chords are not the ones the song was written in, and the key of the
     * shapes after the capo where the chords are named by them, so that it knows they are not the ones that sound.
     */
    private fun playingDetails(entry: PrintSong, song: ChordProSong): List<String> = listOfNotNull(
        song.metadata.key?.takeIf { options.showKey && it.isNotBlank() }?.let { labels.labelled(labels.key, it) },
        entry.transposition.takeIf { options.showKey && it != 0 }?.let { labels.labelled(labels.transposition, if (it > 0) "+$it" else "$it") },
        song.metadata.capo?.takeIf { options.showKey && it != 0 }?.let { capo ->
            // Where the chords are the shapes fingered above it, the key before it being the one that sounds, it says so,
            // and where they are named as they sound it says that, since an import reads a bare capo's chords as shapes.
            val value = when {
                entry.shapesKey != null -> labels.capoWithShapes("$capo", entry.shapesKey)
                entry.areChordsSounding -> labels.capoSounding("$capo")
                else -> "$capo"
            }
            labels.labelled(labels.capo, value)
        },
    ).plus(printRows.tempoDetails(song.metadata.tempo, song.metadata.time))

    /**
     * The page number sits centred in the band the layout keeps free above the bottom margin (a 9 pt line is about 11 pt
     * tall), so it never reaches into the margin the user chose, where printers may not print.
     */
    private fun finish(): PrintDocument {
        val nonempty = pages.filter { it.hasContent }
        val style = PrintStyle(size = 9f, gray = 90)
        return PrintDocument(
            width = width,
            height = height,
            pages = nonempty.mapIndexed { index, page ->
                val number = "${index + 1} / ${nonempty.size}"
                val texts = if (options.showPageNumbers) {
                    page.texts + PrintText(number, (width - printRows.measure(number, style)) / 2, height - margin - 11f, style)
                } else {
                    page.texts
                }
                PrintPage(texts, page.rules, page.boxes, page.diagrams, page.notations, page.images, page.marks)
            },
        )
    }
}

/** A page while it is being filled. */
private class PageContent {
    val texts = mutableListOf<PrintText>()
    val rules = mutableListOf<PrintRule>()
    val boxes = mutableListOf<PrintBox>()
    val diagrams = mutableListOf<PrintDiagram>()
    val notations = mutableListOf<PrintNotation>()
    val images = mutableListOf<PrintImage>()
    val marks = mutableListOf<PrintMark>()

    /** Whether anything was put on the page: a staff system alone, a tune running on past a page, is something. */
    val hasContent get() = texts.isNotEmpty() || notations.isNotEmpty() || images.isNotEmpty()
}

private fun List<Row>.height() = sumOf { it.height.toDouble() }.toFloat()

private fun List<Row>.holdsSheetMusic() = any { it.notations.isNotEmpty() }

/** Whether a group of `joinCutSections` is a break of its own, which the layout makes rather than prints. */
private fun List<ChordProBlock>.isBreak() = singleOrNull() == ChordProBlock.Break
