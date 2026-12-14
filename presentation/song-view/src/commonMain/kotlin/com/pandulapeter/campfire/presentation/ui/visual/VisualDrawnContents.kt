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
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.edit.ChordProTabBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.presentation.ui.chart.SongPart

/**
 * The text each tab, tune, and picture of the draft is drawn from on the Visual pane ([VisualDrawnContent]), by the written
 * line its run starts at; a run with none stays a quiet row. A tab drawn is named by its environment too
 * ([tabEnvironments]), which its row's backing chips stand for and its drawing lights the backing heard in, and an ABC
 * tune by its text and name ([tunes]), which its row's style chip stands for.
 */
internal class VisualDrawnContents(
    private val texts: Map<Int, String>,
    private val tabEnvironments: Map<Int, Int> = emptyMap(),
    private val tunes: Map<Int, VisualTune> = emptyMap(),
) {

    fun textOf(content: SongBlockContent.Other): String? = texts[content.line]

    /** The tab environment (`ChordProLine.Tab.environment`) [content] is drawn from, or null for no tab drawn. */
    fun tabEnvironmentOf(content: SongBlockContent.Other): Int? = tabEnvironments[content.line]

    /** The ABC tune [content] is drawn from, or null for no tune drawn. */
    fun tuneOf(content: SongBlockContent.Other): VisualTune? = tunes[content.line]
}

/**
 * An ABC tune the Visual pane draws: its [text] as the backing names it (`BackingPlace.Tune`, `WrittenTune.text`), and
 * the [name] a lyric section's directive finds it by (`ChordProTunes.namesOf`), null where it has none.
 */
internal data class VisualTune(val text: String, val name: String?)

/** The draft's [VisualDrawnContents], provided by `VisualSongHost` where the editor draws them ([LocalVisualContentDrawing]). */
internal val LocalVisualDrawnContents = compositionLocalOf<VisualDrawnContents?> { null }

/** The [VisualDrawnContents] of [parts], written in [text], where the editor draws them ([LocalVisualContentDrawing]). */
@Composable
internal fun rememberVisualDrawnContents(text: String, parts: List<SongPart>, title: String?): VisualDrawnContents? {
    val drawing = LocalVisualContentDrawing.current ?: return null
    val selectors = drawing.tabs?.player?.selectors
    return remember(text, parts, title, selectors) { visualDrawnContentsOf(text, parts.map { it.songBlock }, title, selectors) }
}

/**
 * What the Visual pane draws of the tabs, `abc` tunes, and `{image}` pictures of [blocks], written in [text]: each run as a small song of
 * its own lines, those of the environment it is the inside of (an `abc` block's start and end) around it, and the song's
 * [title] above, which a tune named the same leaves to the page. Of the tabs and tunes written for instruments, only
 * the ones song details shows the reader of [selectors] are drawn, by the answer it reads the song by
 * (`ChordProConditionals.holds`); null [selectors] draw every one.
 */
internal fun visualDrawnContentsOf(text: String, blocks: List<SongBlock>, title: String?, selectors: List<String>?): VisualDrawnContents {
    val lines = text.lines()
    val hidden = if (selectors == null) emptySet() else hiddenRunsOf(blocks, selectors)
    val header = title?.let { "{title: $it}\n" }.orEmpty()
    val texts = buildMap {
        blocks.forEach { block ->
            block.contents.forEach { content ->
                if (content is SongBlockContent.Other && content.kind in DRAWN_KINDS && content.line !in hidden) {
                    drawnTextOf(lines, block, content)?.let { put(content.line, header + it) }
                }
            }
        }
    }
    val tabEnvironments = blocks.flatMap { it.contents }.filterIsInstance<SongBlockContent.Other>()
        .filter { it.kind == SongBlockContent.Kind.TAB && it.line in texts && lines.getOrNull(it.line)?.isTabStart() == true }
        .mapNotNull { content -> ChordProTabBacking.environmentAt(text, content.line)?.let { content.line to it } }
        .toMap()
    return VisualDrawnContents(texts, tabEnvironments, tunesOf(text, blocks, texts.keys))
}

/** The ABC tune each drawn run of sheet music among [blocks] (by its first line, among [drawn]) is, read only where one is. */
private fun tunesOf(text: String, blocks: List<SongBlock>, drawn: Set<Int>): Map<Int, VisualTune> {
    val runs = blocks.flatMap { it.contents }.filterIsInstance<SongBlockContent.Other>()
        .filter { it.kind == SongBlockContent.Kind.SHEET_MUSIC && it.line in drawn }
    if (runs.isEmpty()) return emptyMap()
    val song = ChordProParser.parse(text)
    val written = ChordProTunes.tunesOf(song)
    val names = ChordProTunes.namesOf(song)
    return runs.mapNotNull { content ->
        val environment = ChordProTunes.environmentAt(text, content.line) ?: return@mapNotNull null
        written.getOrNull(environment)?.let { content.line to VisualTune(it.text.trim(), names[environment]) }
    }.toMap()
}

/**
 * Whether this line starts a tab (`{start_of_tab}`, `{sot}`): a run drawn from it is its tab's whole first run, so its
 * drawn systems are the tab's own from the first, as the backing counts them, and its light lines up.
 */
private fun String.isTabStart() = trimStart().lowercase().let { it.startsWith("{start_of_tab") || it.startsWith("{sot") }

/** The written lines of [content], wrapped in the start and end lines of [block] where it is the inside of its environment. */
private fun drawnTextOf(lines: List<String>, block: SongBlock, content: SongBlockContent.Other): String? {
    if (content.lastLine >= lines.size || content.line > content.lastLine) return null
    val own = lines.subList(content.line, content.lastLine + 1)
    val isInside = block.isOwnEnvironment() && content.line > block.firstLine && block.lastLine in content.lastLine + 1 until lines.size
    val drawn = if (isInside) listOf(lines[block.firstLine]) + own + lines[block.lastLine] else own
    // LilyPond and SVG are text to the song view, which would show the source rather than the music or the picture.
    val start = drawn.first().trimStart().lowercase()
    if (UNDRAWN_STARTS.any(start::startsWith)) return null
    return drawn.joinToString("\n")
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
    ?: block.environment?.takeIf { block.isOwnEnvironment() && content.line > block.firstLine }?.substringAfter('-', "")?.ifEmpty { null }

/** Whether [SongBlock.environment] is one handed to another program, whose start and end lines are the block's own. */
private fun SongBlock.isOwnEnvironment() = environment?.substringBefore('-') in DELEGATED_ENVIRONMENTS

private val DRAWN_KINDS = setOf(SongBlockContent.Kind.TAB, SongBlockContent.Kind.SHEET_MUSIC, SongBlockContent.Kind.PICTURE)
private val DELEGATED_ENVIRONMENTS = setOf("abc", "ly", "svg")
private val UNDRAWN_STARTS = listOf("{start_of_ly", "{start_of_svg")
