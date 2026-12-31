/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricMarks
import com.pandulapeter.campfire.chordpro.edit.ChordProTabBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.pictures.ChordProSongPictures
import com.pandulapeter.campfire.chordpro.pictures.ChordProSvgPictures
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.presentation.ui.chart.SongPart

/**
 * The text each tab, tune, and picture of the draft is drawn from on the Visual pane ([VisualDrawnContent]), by the written
 * line its run starts at; a run the pane has no drawing for is shown as written ([writtenOf]), one hidden from the reader
 * stays a quiet row named for what it is. The tabs drawn are named by their environments too
 * ([tabEnvironments]), which its row's backing chips stand for and its drawing lights the backing heard in, and an ABC
 * tune by its text and name ([tunes]), which its row's style chip stands for. Each item is typed as written over the
 * draft's [lines] ([sourceOf]), in the song's direction ([isRightToLeft]). A part is handed its own of them alone
 * ([ofPart]), equal for as long as nothing it draws changes.
 */
@Immutable
internal data class VisualDrawnContents(
    private val texts: Map<Int, String>,
    private val tabEnvironments: Map<Int, List<Int>> = emptyMap(),
    private val tunes: Map<Int, VisualTune> = emptyMap(),
    private val written: Map<Int, List<String>> = emptyMap(),
    private val lines: List<String> = emptyList(),
    val isRightToLeft: Boolean = false,
) {

    /** The draft's lines [range] as written, one line break between each, or null where the text has no such lines. */
    fun sourceOf(range: IntRange): String? = if (range.isEmpty() || range.last >= lines.size) null else lines.subList(range.first, range.last + 1).joinToString("\n")

    fun textOf(content: SongBlockContent.Other): String? = texts[content.line]

    /**
     * The lines of [content] as written, where the pane has no drawing for them (other lines, LilyPond, SVG that is not
     * shown); else null.
     */
    fun writtenOf(content: SongBlockContent.Other): List<String>? = written[content.line]

    /**
     * The tab environments (`ChordProLine.Tab.environment`) [content] is drawn from, in order, or null for no tab drawn:
     * several where tabs stand one after another with nothing but blank lines between, which are one item.
     */
    fun tabEnvironmentsOf(content: SongBlockContent.Other): List<Int>? = tabEnvironments[content.line]

    /** The ABC tune [content] is drawn from, or null for no tune drawn. */
    fun tuneOf(content: SongBlockContent.Other): VisualTune? = tunes[content.line]

    /** The block of the part of [parts] each tab and each ABC tune is first drawn in. */
    fun firstDrawnBlocks(parts: List<SongPart>): FirstDrawnBlocks {
        val tabs = mutableMapOf<Int, Int>()
        val tunes = mutableMapOf<VisualTune, Int>()
        parts.forEach { part ->
            part.songBlock.contents.filterIsInstance<SongBlockContent.Other>().forEach { content ->
                tabEnvironmentsOf(content)?.forEach { if (it !in tabs) tabs[it] = part.block }
                tuneOf(content)?.let { if (it !in tunes) tunes[it] = part.block }
            }
        }
        return FirstDrawnBlocks(tabs = tabs, tunes = tunes)
    }

    /** What is drawn of [block] (a block of the text) alone, its lines its own ([SongBlock.inOwnLines]). */
    fun ofPart(block: SongBlock): VisualDrawnContents {
        val first = block.leadLine
        val items = block.contents.filterIsInstance<SongBlockContent.Other>().map { it.line }
        fun <T : Any> Map<Int, T>.ofItems() = items.mapNotNull { line -> this[line]?.let { line - first to it } }.toMap()
        return VisualDrawnContents(
            texts = texts.ofItems(),
            tabEnvironments = tabEnvironments.ofItems(),
            tunes = tunes.ofItems(),
            written = written.ofItems(),
            lines = if (items.isEmpty()) emptyList() else lines.subList(first, minOf(pictureLineAfter(block) + 1, lines.size)).toList(),
            isRightToLeft = isRightToLeft,
        )
    }
}

/**
 * An ABC tune the Visual pane draws: its [text] as the backing names it (`BackingPlace.Tune`, `WrittenTune.text`), the
 * [name] a lyric section's directive finds it by (`ChordProTunes.namesOf`), null where it has none, and its [environment]
 * (`ChordProTunes.environmentsIn`), by which the loop's bars name it (`SongHeardBar.environment`).
 */
internal data class VisualTune(val text: String, val name: String?, val environment: Int)

/**
 * The block of the part each tab (by its environment) and each ABC tune is first drawn in
 * ([VisualDrawnContents.firstDrawnBlocks]), the tunes in the order they are first drawn.
 */
internal class FirstDrawnBlocks(val tabs: Map<Int, Int>, val tunes: Map<VisualTune, Int>)

/** The [VisualDrawnContents] of the part drawn ([VisualDrawnContents.ofPart]), null where the editor draws none. */
internal val LocalVisualDrawnContents = compositionLocalOf<VisualDrawnContents?> { null }

/** The [VisualDrawnContents] of [parts], written in [text], where the editor draws them ([LocalVisualContentDrawing]). */
@Composable
internal fun rememberVisualDrawnContents(text: String, parts: List<SongPart>, title: String?, isRightToLeft: Boolean): VisualDrawnContents? {
    val drawing = LocalVisualContentDrawing.current ?: return null
    val selectors = drawing.tabs?.player?.selectors
    return remember(text, parts, title, selectors, isRightToLeft) { visualDrawnContentsOf(text, parts.map { it.songBlock }, title, selectors, isRightToLeft) }
}

/**
 * What the Visual pane draws of the tabs, `abc` tunes, `{image}` pictures, and text blocks of [blocks], written in [text]: each run as a small song of
 * its own lines, those of the environment it is the inside of (an `abc` block's start and end) around it, and the song's
 * [title] above, which a tune named the same leaves to the page. Of the tabs and tunes written for instruments, only
 * the ones song details shows the reader of [selectors] are drawn, by the answer it reads the song by
 * (`ChordProConditionals.holds`); null [selectors] draw every one.
 */
internal fun visualDrawnContentsOf(
    text: String,
    blocks: List<SongBlock>,
    title: String?,
    selectors: List<String>?,
    isRightToLeft: Boolean = false,
): VisualDrawnContents {
    val lines = text.lines()
    val hidden = if (selectors == null) emptySet() else hiddenRunsOf(blocks, selectors)
    // A tab or a tune holds no words to read a direction from, and its place and its strokes' are counted from the song's side.
    val header = title?.let { "{title: $it}\n" }.orEmpty() + if (isRightToLeft) "{language: he}\n" else ""
    val pictures = ChordProSongPictures.definedIn(text)
    val texts = buildMap {
        blocks.forEach { block ->
            block.contents.forEach { content ->
                if (content is SongBlockContent.Other && (content.kind in DRAWN_KINDS || block.isTextBlock()) && content.line !in hidden) {
                    drawnTextOf(lines, block, content, pictures)?.let { put(content.line, header + it) }
                }
            }
        }
    }
    val tabs = blocks.flatMap { it.contents }.filterIsInstance<SongBlockContent.Other>()
        .filter { it.kind == SongBlockContent.Kind.TAB && it.line in texts && lines.getOrNull(it.line)?.isTabStart() == true }
    val tabsByLine = if (tabs.isEmpty()) emptyMap() else ChordProTabBacking.environmentsIn(text)
    val tabEnvironments = tabs.associate { content -> content.line to (content.line..content.lastLine).mapNotNull(tabsByLine::get).distinct() }.filterValues { it.isNotEmpty() }
    val written = blocks.flatMap { block -> block.contents.filterIsInstance<SongBlockContent.Other>().map { block to it } }
        .filter { (block, content) ->
            content.line !in texts && content.line !in hidden && content.lastLine < lines.size &&
                (content.kind in UNDRAWN_KINDS || mayBeUndrawn(lines[content.line]) || block.isOwnEnvironment() && mayBeUndrawn(lines[block.startLine]))
        }
        .associate { (_, content) -> content.line to lines.subList(content.line, content.lastLine + 1) }
    return VisualDrawnContents(texts, tabEnvironments, tunesOf(text, blocks, texts.keys), written, lines, isRightToLeft)
}

/** The ABC tune each drawn run of sheet music among [blocks] (by its first line, among [drawn]) is, read only where one is. */
private fun tunesOf(text: String, blocks: List<SongBlock>, drawn: Set<Int>): Map<Int, VisualTune> {
    val runs = blocks.flatMap { it.contents }.filterIsInstance<SongBlockContent.Other>()
        .filter { it.kind == SongBlockContent.Kind.SHEET_MUSIC && it.line in drawn }
    if (runs.isEmpty()) return emptyMap()
    val song = ChordProParser.parse(text)
    val written = ChordProTunes.tunesOf(song)
    val names = ChordProTunes.namesOf(song)
    val tunesByLine = ChordProTunes.environmentsIn(text)
    return runs.mapNotNull { content ->
        val environment = tunesByLine[content.line] ?: return@mapNotNull null
        written.getOrNull(environment)?.let { content.line to VisualTune(it.text.trim(), names[environment], environment) }
    }.toMap()
}

/**
 * Whether this line starts a tab (`{start_of_tab}`, `{sot}`): a run drawn from it is its tab's whole first run, so its
 * drawn systems are the tab's own from the first, as the backing counts them, and its light lines up.
 */
internal fun String.isTabStart() = trimStart().lowercase().let { it.startsWith("{start_of_tab") || it.startsWith("{sot") }

/**
 * The written lines of [content], wrapped in the start and end lines of [block] where it is the inside of its environment, under
 * the strokes drawn on it, and followed by the drawing an `{image}` names by its id among the song's [pictures].
 */
private fun drawnTextOf(lines: List<String>, block: SongBlock, content: SongBlockContent.Other, pictures: ChordProSongPictures): String? {
    if (content.lastLine >= lines.size || content.line > content.lastLine) return null
    val own = lines.subList(content.line, content.lastLine + 1)
    val isInside = block.isOwnEnvironment() && content.line > block.startLine && block.lastLine in content.lastLine + 1 until lines.size
    val drawn = if (isInside) listOf(lines[block.startLine]) + own + lines[block.lastLine] else own
    // LilyPond is text to the song view, which would show the source rather than the music, and an SVG block it draws
    // nothing of (one with an id, or past what is known of SVG) says more here as written.
    if (mayBeUndrawn(drawn.first()) && !isDrawnSvg(drawn)) return null
    val strokes = ChordProLyricMarks.strokesAbove(lines, if (isInside) block.startLine else content.line)
    val named = if (content.kind == SongBlockContent.Kind.PICTURE) drawn.firstNotNullOfOrNull(pictures::drawingNamedBy) else null
    return (strokes + drawn + listOfNotNull(named)).joinToString("\n")
}

/** Whether [lines], one or more SVG blocks, are drawn where they stand. */
private fun isDrawnSvg(lines: List<String>): Boolean {
    val blocks = ChordProSvgPictures.placed(ChordProParser.parse(lines.joinToString("\n")), notice = "").blocks
    return blocks.any { it is ChordProBlock.Image } && blocks.none { it is ChordProBlock.Comment }
}

/** The first lines of the runs of tabs and tunes the reader of [selectors] is not shown, see [visualDrawnContentsOf]. */
private fun hiddenRunsOf(blocks: List<SongBlock>, selectors: List<String>): Set<Int> = blocks.flatMapTo(mutableSetOf()) { block ->
    block.contents.filterIsInstance<SongBlockContent.Other>()
        .filter { it.kind == SongBlockContent.Kind.TAB || it.kind == SongBlockContent.Kind.SHEET_MUSIC }
        .filterNot { content -> ChordProConditionals.holds(selectorOf(block, content), selectors) }
        .map { it.line }
}

/**
 * The instrument selector of [content]: its own start line's, else, for the inside of an `abc` block, the block's
 * (`{start_of_abc-piano}`), whose start line is the block's own rather than the run's.
 */
private fun selectorOf(block: SongBlock, content: SongBlockContent.Other) = content.selector
    ?: block.environment?.takeIf { block.isOwnEnvironment() && content.line > block.startLine }?.substringAfter('-', "")?.ifEmpty { null }

/**
 * The lines of the item [content] of [block] typed as written: its own, or where it is the inside of its block's own
 * environment (an `abc` block's, a text block's), the whole block, start and end lines included.
 */
internal fun sourceLinesOf(block: SongBlock, content: SongBlockContent.Other): IntRange =
    if (block.isOwnEnvironment() && content.line > block.startLine && block.lastLine > content.lastLine) block.startLine..block.lastLine else content.line..content.lastLine

/** Whether [SongBlock.environment] is one handed to another program, whose start and end lines are the block's own. */
private fun SongBlock.isOwnEnvironment() = environment?.substringBefore('-') in DELEGATED_ENVIRONMENTS

/** Whether this is a text block, whose prose the song view draws as it reads it. */
private fun SongBlock.isTextBlock() = environment?.substringBefore('-') == TEXT_BLOCK

/** Whether [line] starts what the song view may have no drawing of: LilyPond, SVG. */
private fun mayBeUndrawn(line: String) = line.trimStart().lowercase().let { start -> MAYBE_UNDRAWN_STARTS.any(start::startsWith) }

private val UNDRAWN_KINDS = setOf(SongBlockContent.Kind.OTHER, SongBlockContent.Kind.GRID)
private val DRAWN_KINDS = setOf(SongBlockContent.Kind.TAB, SongBlockContent.Kind.SHEET_MUSIC, SongBlockContent.Kind.PICTURE)
private const val TEXT_BLOCK = "textblock"
private val DELEGATED_ENVIRONMENTS = setOf("abc", "ly", "svg", TEXT_BLOCK)
private val MAYBE_UNDRAWN_STARTS = listOf("{start_of_ly", "{start_of_svg")
