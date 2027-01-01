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

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.language.textDirection
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.songView.LocalBackingFollower
import com.pandulapeter.campfire.presentation.ui.songView.LocalGridBacking
import com.pandulapeter.campfire.presentation.ui.songView.SongPlayOrder
import com.pandulapeter.campfire.presentation.ui.songView.rememberWhileEqual
import com.pandulapeter.campfire.presentation.ui.components.bleedHorizontally
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.LitSung
import com.pandulapeter.campfire.presentation.ui.chart.ReorderableSections
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.SungSuggestionCard
import com.pandulapeter.campfire.presentation.ui.chart.sectionTitleOf

/**
 * The song of the editor's Visual pane, drawn as it is sung and edited in place: under the suggestions to sing
 * sections over a grid they match, its parts in the order the text writes them ([SongChartParts.parts], [VisualSongPart]), every part
 * dragged by its head's handle or a long press on its name, then the same gap after the last ([SongEnd]), a section added typed
 * into at once ([editing]: a pending line in it). The bar heard is lit, read by each grid's section ([readLitBar],
 * [readLitPass]; its fill and what is played dimmed by the beat, [readBeat]) and each lyric part ([readLitSung]), so that a
 * beat recomposes only the part it lights and the one it leaves. Without the backing ([isBackingShown] false) the song alone is
 * edited: no suggestions, no Add bars, no head names a style or what is sung over what, and only the parts
 * at [shownBlocks] are drawn, a grid hidden from the song left out (`shownSectionsOf`); a part dragged over one passes it
 * ([blockOffsetOf]). Typing into a line ends where [linesMovedFromOutside] changes ([OutsideLineMoves]).
 *
 * Only the parts near the viewport are composed ([PartWindow]), the rest standing as placeholders of their height, so that
 * a song of thousands of lines holds a few screens of them; what an edit leaves as it was is skipped ([VisualPart]).
 */
@Composable
internal fun VisualSong(
    modifier: Modifier = Modifier,
    song: ChordProSong,
    parts: SongChartParts,
    drawnContents: VisualDrawnContents?,
    lane: ChordLane?,
    songStyle: String?,
    sectionDragScroll: SectionDragScroll,
    readLitBar: () -> Int?,
    readLitPass: () -> Int?,
    readBeat: () -> MetronomeBeat?,
    readLitSung: () -> LitSung?,
    notation: ChordNotation,
    isBackingShown: Boolean,
    shownBlocks: List<Int>,
    actions: VisualSongActions,
    editing: VisualLineEditing,
    linesMovedFromOutside: Int,
) = Column(
    // The size's animation clips, so it reaches past the page's margin, where the parts' cards and the strokes drawn on them do.
    modifier = modifier.fillMaxWidth().bleedHorizontally(CLIP_OUTSET)
        .animateContentSize(animationSpec = rememberSizeMotion(parts.parts.size)).padding(horizontal = CLIP_OUTSET),
) {
    val typingEndFocus = LocalTypingEndFocus.current
    // Read in the composition the change arrives in: a line's field the change takes away (an undo of the part a pending
    // line stood in) loses its focus and ends the typing before the effect runs, leaving the focus nowhere.
    val isTyping = editing.isTyping
    LaunchedEffect(linesMovedFromOutside) {
        // The line typed into is named by its index, which may now be another line's: typing ends, the focus going back
        // to the editor as at Escape. Ended first, as a field losing the focus may still write to the line it names.
        editing.stop()
        if (isTyping) typingEndFocus?.requestFocus()
    }
    EndTypingOfItemGone(parts = parts, editing = editing)
    if (lane != null && isBackingShown) SungSuggestions(parts = parts, lane = lane, onTake = actions.onSuggestionTaken)
    val currentParts by rememberUpdatedState(parts)
    val writtenParts = remember(parts, shownBlocks, song, lane, isBackingShown, drawnContents) { visualPartsOf(parts, shownBlocks, song, lane, isBackingShown, drawnContents) }
    val visualParts by rememberUpdatedState(writtenParts.typedInto(parts.parts, editing))
    val density = LocalDensity.current
    val window = remember(sectionDragScroll, density) { PartWindow(sectionDragScroll, with(density) { ESTIMATED_LINE_HEIGHT.toPx() }) }
    LaunchedEffect(window, writtenParts) { window.retain(writtenParts.mapTo(HashSet()) { it.windowKey() }) }
    VisualSongParts(
        visualParts = { visualParts },
        window = window,
        readParts = { currentParts.parts },
        lane = lane,
        songStyle = songStyle,
        sectionDragScroll = sectionDragScroll,
        readLitBar = readLitBar,
        readLitPass = readLitPass,
        readBeat = readBeat,
        readLitSung = readLitSung,
        notation = notation,
        styles = rememberVisualLineStyles(song.textDirection),
        isBackingShown = isBackingShown,
        playOrder = rememberPlayOrder(song = song, parts = parts, lane = lane, drawnContents = drawnContents),
        actions = actions,
        editing = editing,
        metadata = song.metadata,
    )
    val last = parts.parts.lastIndex.takeIf { it >= 0 }
    SongEnd(
        metadata = song.metadata,
        pictureAfter = { pictureLineAfter(currentParts.parts.lastOrNull()?.songBlock) },
        onSectionAdded = { environment, label -> actions.adding.onSectionAdded(last, environment, label)?.let { editing.startPending(PendingLine(block = it, before = null)) } },
        onChorusRepeated = last?.takeIf { ChordProSongBlocks.chorusRecallsAfter(parts.parts.map { it.songBlock })[it] }?.let { after -> { actions.adding.onChorusRepeated(after) } },
        onAdded = { actions.adding.onAdded(last, it) },
    )
}

/**
 * The song's parts ([visualParts], each a place of [readParts]), dragged among each other. Read by each part's own place
 * ([ReorderableSections]), so that nothing here is composed again for an edit within one.
 */
@Composable
private fun VisualSongParts(
    visualParts: () -> List<VisualPart>,
    window: PartWindow,
    readParts: () -> List<SongPart>,
    lane: ChordLane?,
    songStyle: String?,
    sectionDragScroll: SectionDragScroll,
    readLitBar: () -> Int?,
    readLitPass: () -> Int?,
    readBeat: () -> MetronomeBeat?,
    readLitSung: () -> LitSung?,
    notation: ChordNotation,
    styles: VisualLineStyles,
    isBackingShown: Boolean,
    playOrder: SongPlayOrder?,
    actions: VisualSongActions,
    editing: VisualLineEditing,
    metadata: ChordProMetadata,
) = ReorderableSections(
    items = visualParts,
    sectionDragScroll = sectionDragScroll,
    onMoved = { place, offset ->
        val shownBlocks = visualParts().map { it.block }
        shownBlocks.getOrNull(place)?.let { block -> blockOffsetOf(shownBlocks, block, offset)?.let { actions.onPartDragged(block, it) } }
    },
) { index, part, head, handle, isReorderable ->
    WindowedPart(part = part, index = index, window = window, isHeard = { isHeard(part, lane, readLitBar, readLitSung) }) {
        VisualSongPart(
            part = part,
            readParts = readParts,
            lane = lane,
            songStyle = songStyle,
            readLitBar = readLitBar,
            readLitPass = readLitPass,
            readBeat = readBeat,
            readLitSung = readLitSung,
            head = head,
            handle = handle,
            isReorderable = isReorderable,
            notation = notation,
            styles = styles,
            isBackingShown = isBackingShown,
            playOrder = playOrder,
            songActions = actions,
            songEditing = editing,
            metadata = metadata,
        )
    }
}

/** Whether what [part] draws is heard now: one of its grids' bars, or the play of what is sung over in it. */
private fun isHeard(part: VisualPart, lane: ChordLane?, readLitBar: () -> Int?, readLitSung: () -> LitSung?) = when (val kind = part.kind) {
    is VisualPartKind.Grids -> lane != null && readLitBar()?.let(lane::sectionOf)?.let { heard -> kind.sections.any { it.first == heard } } == true
    is VisualPartKind.Lyrics -> kind.backing?.ordinal?.let { it == readLitSung()?.ordinal } == true
}

/** What a line of a part never yet composed is guessed to take, until the pane has measured some ([PartWindow]). */
private val ESTIMATED_LINE_HEIGHT = 40.dp

/**
 * How the song's size follows a change: gliding where its parts came or went ([partCount] changed in this composition),
 * at once for any other edit, whose lines below it move at once anyway. Every frame of a glide measures the whole song
 * again, and Compose then walks every node of every part, so a glide per line typed would cost a long song's typing in
 * proportion to its length.
 */
@Composable
private fun rememberSizeMotion(partCount: Int): FiniteAnimationSpec<IntSize> {
    val drawnCount = remember { intArrayOf(partCount) }
    val isPartsChanged = drawnCount[0] != partCount
    SideEffect { drawnCount[0] = partCount }
    return if (isPartsChanged) PARTS_CHANGED_MOTION else snap()
}

private val PARTS_CHANGED_MOTION = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntSize.VisibilityThreshold)

/** The order the pane dims what the backing has played by, which the page's follower reads too; null where nothing is heard. */
@Composable
private fun rememberPlayOrder(song: ChordProSong, parts: SongChartParts, lane: ChordLane?, drawnContents: VisualDrawnContents?): SongPlayOrder? {
    val heard = LocalGridBacking.current?.heardBars.orEmpty()
    val places = rememberWhileEqual(
        remember(parts, lane, song, heard, drawnContents) {
            lane?.takeIf { heard.isNotEmpty() }?.let { visualPlayedPlacesOf(parts.parts, it, song, parts.tuneNames, drawnContents) }
        },
    )
    val order = remember(places, heard) { places?.let { SongPlayOrder(gridLineSections = it.gridLines, sungLineSections = it.sungLines, heard = heard, tabSections = it.tabs, tuneSections = it.tunes) } }
    LocalBackingFollower.current?.let { follower -> SideEffect { follower.order = order } }
    return order
}

/** The suggestions to sing sections over a grid they match, a card each. */
@Composable
private fun SungSuggestions(parts: SongChartParts, lane: ChordLane, onTake: (environment: Int) -> Unit) {
    parts.suggestions.forEach { suggestion ->
        val index = lane.sections.indexOfFirst { it.environment == suggestion.environment }
        SungSuggestionCard(
            count = suggestion.sections.size,
            gridTitle = lane.sections.getOrNull(index)?.let { sectionTitleOf(it, index, parts.gridTitles[it.environment]) } ?: suggestion.name,
            onTake = { onTake(suggestion.environment) },
        )
    }
}

/**
 * Ends the typing of an item as written once the song holds no item starting at its first line any more (its lines typed
 * into something else, a directive or a line of words, or taken whole): its field has left the page with the focus,
 * which goes back to the editor as at Escape.
 */
@Composable
private fun EndTypingOfItemGone(parts: SongChartParts, editing: VisualLineEditing) {
    val source = editing.source ?: return
    val isShown = remember(parts, source) {
        parts.parts.any { part -> part.songBlock.contents.any { it is SongBlockContent.Other && sourceLinesOf(part.songBlock, it).first == source } }
    }
    if (isShown) return
    val typingEndFocus = LocalTypingEndFocus.current
    LaunchedEffect(source) {
        typingEndFocus?.requestFocus()
        editing.stop()
    }
}

/** Further than any margin of the page, whose scroll clips what reaches past it. */
private val CLIP_OUTSET = 48.dp
