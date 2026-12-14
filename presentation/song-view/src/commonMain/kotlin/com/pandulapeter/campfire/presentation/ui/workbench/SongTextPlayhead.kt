/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineOffsets
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraft
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingLoop
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayer
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyleKind
import com.pandulapeter.campfire.presentation.ui.backing.SongGridBacking
import com.pandulapeter.campfire.presentation.ui.backing.beatFractionOf
import com.pandulapeter.campfire.presentation.ui.backing.songGridBackingOf
import com.pandulapeter.campfire.presentation.ui.chordProField.HeardHighlights
import com.pandulapeter.campfire.presentation.ui.visual.sungLineIndicesOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

/**
 * What the song editor's Text pane lights of a song's whole [text] (the field's, in the reader's notation) as its backing
 * plays, the Backing screen's Text view's playhead ([TextPlayhead]) over one field: the grid bar heard at its own place,
 * the steps of the song's own style, and the lyric line sung over a grid (by its section's ordinal and its line, as
 * `SungHeard` names it).
 */
@Immutable
internal class SongTextRanges(
    val text: String,
    val heard: TextHeardRanges,
    val grids: SongGridBacking?,
    val sungLines: Map<Pair<Int, Int>, IntRange>,
    val songStyle: String?,
    val beats: Int,
    val steps: Int,
) {

    companion object {

        /**
         * The ranges of the field's text [shown], what is played read from [standard], the same text in the standard
         * notation (line for line, chord for chord): the field's chords are no chords to the reader where it is in
         * another, so what plays, and which line is sung over which bar, is read from the file's spelling, and only the
         * ranges from the field's. Its tabs are heard as [tabs] reads them, the loop's reader, its ABC tunes as the loop's
         * [tunes]. Reads the whole text: called away from the main thread.
         */
        fun of(shown: String, standard: String, tabs: TabPlayer?, tunes: Map<Int, PlayableTune> = emptyMap()): SongTextRanges {
            val reading = BackingDraftReading(standard)
            val song = reading.song
            val grid = reading.style?.let(::stepGridOf)
            val beats = grid?.beats ?: reading.timeSignature.beats
            val steps = grid?.steps ?: beats
            val lineStarts = lineStartsOf(shown)
            val sungLines = buildMap {
                ChordProSongBlocks.blocksOf(standard).forEach { block ->
                    val ordinal = block.pieces.firstNotNullOfOrNull { (song.blocks.getOrNull(it) as? ChordProBlock.Section)?.sungOver?.ordinal } ?: return@forEach
                    sungLineIndicesOf(block, song).forEachIndexed { index, sungLine ->
                        val line = block.lines[index]
                        val start = lineStarts.getOrNull(line.line) ?: return@forEachIndexed
                        val lastStart = lineStarts.getOrNull(line.lastLine) ?: return@forEachIndexed
                        if (sungLine != null) put(ordinal to sungLine, start until ChordProLineOffsets.lineEndOf(shown, lastStart))
                    }
                }
            }
            return SongTextRanges(
                text = shown,
                heard = TextHeardRanges.of(shown, song, steps, reading.style, tabs, tunes),
                grids = songGridBackingOf(song, standard, builtIns = null, tabs = tabs, tunes = tunes),
                sungLines = sungLines,
                songStyle = reading.style?.name,
                beats = beats,
                steps = steps,
            )
        }

        private fun lineStartsOf(text: String): List<Int> = buildList {
            var offset = 0
            while (true) {
                add(offset)
                val end = ChordProLineOffsets.lineEndOf(text, offset)
                if (end >= text.length) break
                offset = end + ChordProLineOffsets.lineBreakLengthAt(text, end)
            }
        }
    }
}

/**
 * What to light in [ranges]' text while [step] is heard in the whole song's bar [songBar] ([BackingLoop.songBarOf]: a
 * style looped alone counts its own), [fraction] of the way through it: the line sung there where a lyric section is
 * sung over the bar, else the grid bar written there ([heardHighlightsOf]), and the song's style's steps where
 * [lightsTracks]. Nothing while a tab loops alone ([isTabAlone], `BackingLoop.onlyTab`): its bars count its own, none of
 * the song's, and a bar of it stands on several lines, which one range cannot light.
 */
internal fun songTextHighlightsOf(
    ranges: SongTextRanges,
    step: HeardStep,
    songBar: Int,
    fraction: Double,
    lightsTracks: Boolean,
    isTabAlone: Boolean,
): HeardHighlights? {
    if (isTabAlone) return null
    val written = heardHighlightsOf(ranges.heard, step.copy(loopBar = songBar), lightsTracks = lightsTracks)
    val grids = ranges.grids
    val sung = grids?.heardAt(songBar)?.let { grids.sungLines.heardAt(it, fraction) }?.let { ranges.sungLines[it.sung to it.line] }
    return HeardHighlights(bar = sung ?: written.bar, steps = written.steps)
}

/**
 * The song editor's Text pane's playhead over the field showing [SongTextRanges.text], read only while drawing
 * ([highlightsIn]), so that a step heard redraws the field and composes nothing.
 */
@Stable
class SongTextPlayhead internal constructor(
    private val ranges: State<SongTextRanges?>,
    private val heardStep: State<HeardStep?>,
    private val loop: State<BackingLoop?>,
    private val heardBeat: StateFlow<MetronomeBeat?>,
) {

    /**
     * What to light over the field showing [shown]: nothing while nothing is heard, and nothing while it shows a text
     * other than the one the ranges were read from (typing not yet rested), rather than a wrong place.
     */
    fun highlightsIn(shown: CharSequence): HeardHighlights? {
        val step = heardStep.value ?: return null
        val read = ranges.value?.takeIf { it.text.contentEquals(shown) } ?: return null
        val playing = loop.value
        val style = playing?.styleAt(step.loopBar)
        val beat = heardBeat.value
        return songTextHighlightsOf(
            ranges = read,
            step = step,
            songBar = playing?.songBarOf(step.loopBar) ?: step.loopBar,
            fraction = beat?.let { beatFractionOf(it.beatIndex, it.timeSignature.beats) } ?: 0.0,
            lightsTracks = style?.kind == BackingStyleKind.CUSTOM && style.name == read.songStyle,
            isTabAlone = playing?.onlyTab != null,
        )
    }
}

/**
 * The [SongTextPlayhead] of the field holding [text] ([standardTextOf] giving it in the standard notation, its tabs read
 * for [tabs], the reader the editor's loop is handed, its ABC tunes the loop's [tunes]), whatever [player] plays of it: its ranges read off the main thread only while the backing plays, once on the start and then
 * once the typing rests, so that a pane nobody plays under reads nothing and a keystroke never reads the whole song.
 */
@Composable
fun rememberSongTextPlayhead(
    text: State<String>,
    player: BackingPlayer,
    standardTextOf: (String) -> String,
    tabs: TabPlayer?,
    tunes: Map<Int, PlayableTune>,
): SongTextPlayhead {
    val currentStandardTextOf by rememberUpdatedState(standardTextOf)
    val currentTabs by rememberUpdatedState(tabs)
    val currentTunes by rememberUpdatedState(tunes)
    val isPlaying by player.isPlaying.collectAsStateWithLifecycle()
    val loop = player.loop.collectAsStateWithLifecycle()
    val ranges = produceState<SongTextRanges?>(initialValue = null, isPlaying, text) {
        if (!isPlaying) {
            value = null
            return@produceState
        }
        snapshotFlow { text.value }.collectLatest { typed ->
            if (value != null) delay(BackingDraft.TYPING_REST_MILLIS)
            value = withContext(Dispatchers.Default) { SongTextRanges.of(shown = typed, standard = currentStandardTextOf(typed), tabs = currentTabs, tunes = currentTunes) }
        }
    }
    val read = ranges.value
    val heardStep = rememberHeardStep(heardBeat = player.heardBeat, loop = loop.value, beats = read?.beats ?: 1, steps = read?.steps ?: 1)
    return remember(ranges, heardStep, loop, player) { SongTextPlayhead(ranges = ranges, heardStep = heardStep, loop = loop, heardBeat = player.heardBeat) }
}
