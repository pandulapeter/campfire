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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.language.textDirection
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.songView.LocalBackingFollower
import com.pandulapeter.campfire.presentation.ui.songView.LocalGridBacking
import com.pandulapeter.campfire.presentation.ui.components.bleedHorizontally
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.LaneSection
import com.pandulapeter.campfire.presentation.ui.chart.LitSung
import com.pandulapeter.campfire.presentation.ui.chart.SECTION_CARD_OUTSET
import com.pandulapeter.campfire.presentation.ui.chart.ReorderableSections
import com.pandulapeter.campfire.presentation.ui.chart.SectionDragScroll
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.SungSuggestionCard
import com.pandulapeter.campfire.presentation.ui.chart.sectionTitleOf
import com.pandulapeter.campfire.presentation.ui.chart.canBeGivenBacking
import com.pandulapeter.campfire.presentation.ui.chart.sungBackingOf

/**
 * The song of the editor's Visual pane, drawn as it is sung and edited in place: under the suggestions to sing
 * sections over a grid they match, its parts in the order the text writes them ([SongChartParts.parts]), a block of
 * grids as the chord lane's sections ([LaneSection]) with all else it holds under them ([PartLines]), any other its
 * head and lines ([VisualLyricPart]), every part
 * dragged by its head's handle or a long press on its name and under a gap to add in ([SongGap]), then Add section ([AddPartButtons]), the section added typed
 * into at once ([editing]: a pending line in it). The bar heard is lit, read by each grid's section ([readLitBar],
 * [readLitPass]; its fill and what is played dimmed by the beat, [readBeat]) so that a beat recomposes only the section
 * it lights and the one it leaves, and the lyric section sung over a grid, read here ([readLitSung], derived by the
 * host, so only a new section sung recomposes this). Without the backing ([isBackingShown] false) the song alone is
 * edited: no suggestions, no Add bars, no head names a style or what is sung over what, and only the parts
 * at [shownBlocks] are drawn, a grid hidden from the song left out (`shownSectionsOf`); a part dragged over one passes it
 * ([blockOffsetOf]). Typing into a line ends where [linesMovedFromOutside] changes ([OutsideLineMoves]).
 */
@Composable
internal fun VisualSong(
    modifier: Modifier = Modifier,
    song: ChordProSong,
    parts: SongChartParts,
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
    // The size's animation clips, so it reaches as far into the page's margin as the parts' cards do (DraggedSection).
    modifier = modifier.fillMaxWidth().bleedHorizontally(SECTION_CARD_OUTSET).animateContentSize().padding(horizontal = SECTION_CARD_OUTSET),
) {
    val styles = rememberVisualLineStyles(song.textDirection)
    val typingEndFocus = LocalTypingEndFocus.current
    // Read in the composition the change arrives in: a line's field the change takes away (an undo of the part a pending
    // line stood in) loses its focus and ends the typing before the effect runs, leaving the focus nowhere.
    val isTyping = editing.isTyping
    LaunchedEffect(linesMovedFromOutside) {
        // The line typed into is named by its index, which may now be another line's: typing ends, the focus going back
        // to the editor as at Escape, which ends it too.
        if (isTyping) typingEndFocus?.requestFocus()
        editing.stop()
    }
    EndTypingOfItemGone(parts = parts, editing = editing)
    if (lane != null && isBackingShown) SungSuggestions(parts = parts, lane = lane, onTake = actions.onSuggestionTaken)
    val litSung = readLitSung()
    val shown = remember(parts, shownBlocks) { shownBlocks.map(parts.parts::get) }
    val pasteTarget = remember(parts) { pasteTargetOf(parts.parts) }
    val typedLines = remember(shown) { typedLinesOf(shown) }
    val follower = LocalBackingFollower.current
    val heard = LocalGridBacking.current?.heardBars.orEmpty()
    val playedOver = rememberPlayedOverItems(parts, lane.takeIf { isBackingShown })
    val playOrder = remember(parts, lane, song, heard) { visualPlayOrderOf(parts.parts, lane, song, heard, parts.tuneNames) }
    if (follower != null) SideEffect { follower.order = playOrder }
    ReorderableSections(
        items = shown,
        sectionDragScroll = sectionDragScroll,
        onMoved = { place, offset -> shown[place].block.let { block -> blockOffsetOf(shownBlocks, block, offset)?.let { actions.onPartDragged(block, it) } } },
    ) { _, part, head, handle, isReorderable ->
        SongGap(parts = parts, block = part.block, metadata = song.metadata, editing = editing, actions = actions)
        PartLead(block = part.songBlock, notation = notation, editing = editing, actions = actions)
        when (part) {
            is SongPart.Grids -> if (lane != null) {
                VisualGridPart(
                    part = part,
                    lane = lane,
                    parts = parts,
                    songStyle = songStyle,
                    isBackingShown = isBackingShown,
                    readLitBar = readLitBar,
                    readLitPass = readLitPass,
                    readBeat = readBeat,
                    head = head,
                    handle = handle,
                    isReorderable = isReorderable,
                    notation = notation,
                    styles = styles,
                    editing = editing,
                    actions = actions,
                    typedLines = typedLines,
                    metadata = song.metadata,
                )
            }
            is SongPart.Lyrics -> {
                // A block handed to another program is sung over nothing the pane can show.
                val backing = lane?.takeIf { isBackingShown && part.songBlock.isLyricSection }?.let { part.lyric?.let { lyric -> sungBackingOf(lyric, it, parts.tuneNames) } }
                val isLit = litSung != null && litSung.ordinal == backing?.ordinal
                val title = visualPartTitleOf(parts, part)
                val lyric = part.lyric?.takeIf { isBackingShown && part.songBlock.isLyricSection && it.canBeGivenBacking() && backing?.tune == null }
                VisualLyricPart(
                    part = part,
                    title = title,
                    backing = backing,
                    // A tab or a tune sung over is named by the name the directive finds it by.
                    gridTitle = lane?.let { backing?.grid?.let { grid -> sectionTitleOf(it.sections[grid], grid, parts.gridTitles) } }
                        ?: (backing?.tab ?: backing?.tune)?.let { part.lyric?.sungOver?.name },
                    sungLines = remember(part, song) { sungLineIndicesOf(part.songBlock, song) },
                    litPass = litSung?.pass?.takeIf { isLit && backing.times > 1 },
                    isLit = isLit,
                    head = head,
                    handle = handle,
                    isReorderable = isReorderable,
                    notation = notation,
                    styles = styles,
                    editing = editing,
                    actions = actions,
                    isPasteOffered = part.block == pasteTarget,
                    typedLines = typedLines,
                    playOrder = playOrder,
                    backingOffer = lyric?.let { rememberBackingOffer(actions, part.block, it, title, lane, parts.gridNames, parts.gridTitles) },
                    links = playedOverLinksOf(playedOver, parts, part.block),
                    metadata = song.metadata,
                )
            }
        }
    }
    val last = parts.parts.lastIndex.takeIf { it >= 0 }
    AddPartButtons(
        metadata = song.metadata,
        pictureAfter = pictureLineAfter(parts.parts.lastOrNull()?.songBlock),
        onSectionAdded = { environment, label -> actions.adding.onSectionAdded(last, environment, label)?.let { editing.startPending(PendingLine(block = it, at = 0)) } },
        onChorusRepeated = last?.takeIf { parts.parts.any { it.songBlock.isChorus() } }?.let { after -> { actions.adding.onChorusRepeated(after) } },
        onAdded = { actions.adding.onAdded(last, it) },
    )
}

/** The suggestions to sing sections over a grid they match, a card each. */
@Composable
private fun SungSuggestions(parts: SongChartParts, lane: ChordLane, onTake: (environment: Int) -> Unit) {
    parts.suggestions.forEach { suggestion ->
        val index = lane.sections.indexOfFirst { it.environment == suggestion.environment }
        SungSuggestionCard(
            count = suggestion.sections.size,
            gridTitle = lane.sections.getOrNull(index)?.let { sectionTitleOf(it, index, parts.gridTitles) } ?: suggestion.name,
            onTake = { onTake(suggestion.environment) },
        )
    }
}

/** The gap over the part at [block] ([AddBetweenParts]): what is picked goes after the part before it, else opens the song. */
@Composable
private fun SongGap(parts: SongChartParts, block: Int, metadata: ChordProMetadata, editing: VisualLineEditing, actions: VisualSongActions) {
    val after = (block - 1).takeIf { it >= 0 }
    AddBetweenParts(
        metadata = metadata,
        pictureAfter = after?.let { pictureLineAfter(parts.parts[it].songBlock) } ?: (parts.parts[block].songBlock.leadLine - 1).coerceAtLeast(0),
        isChangeOffered = after != null && parts.blockTimings.getOrNull(block)?.isOpening != true,
        onSectionAdded = { environment, label -> actions.adding.onSectionAdded(after, environment, label)?.let { editing.startPending(PendingLine(block = it, at = 0)) } },
        onChorusRepeated = after?.takeIf { parts.parts.take(block).any { it.songBlock.isChorus() } }?.let { { actions.adding.onChorusRepeated(it) } },
        onAdded = { addition -> if (addition is PartAddition.Change) actions.adding.onChangeAddedBefore(block, addition.setting) else actions.adding.onAdded(after, addition) },
    )
}

/**
 * A block of grids on the Visual pane: the chord lane's sections it draws ([LaneSection]), the block moving whole by the
 * head of its first, then all else it holds ([PartLines]) and, for the song's last part, its tail.
 */
@Composable
private fun VisualGridPart(
    part: SongPart.Grids,
    lane: ChordLane,
    parts: SongChartParts,
    songStyle: String?,
    isBackingShown: Boolean,
    readLitBar: () -> Int?,
    readLitPass: () -> Int?,
    readBeat: () -> MetronomeBeat?,
    head: Modifier,
    handle: Modifier,
    isReorderable: Boolean,
    notation: ChordNotation,
    styles: VisualLineStyles,
    editing: VisualLineEditing,
    actions: VisualSongActions,
    typedLines: List<Int>,
    metadata: ChordProMetadata,
) {
    shownSectionsOf(part, lane, isBackingShown).forEachIndexed { place, section ->
        // The block moves whole, by the head of its first grid.
        val isFirst = place == 0
        LaneSection(
            lane = lane,
            index = section,
            songParts = parts,
            songStyle = songStyle,
            isBackingShown = isBackingShown,
            readLitBar = readLitBar,
            readLitPass = readLitPass,
            readBeat = readBeat,
            headModifier = if (isFirst) head else Modifier,
            handleModifier = if (isFirst) handle else Modifier,
            isReorderable = isReorderable && isFirst,
            isTimingNamed = !isFirst || !part.songBlock.hasTimingInLead(),
            notation = notation,
            onBarClicked = actions.onBarClicked,
            onBarAdded = actions.onBarAdded,
            onSectionClicked = actions.onSectionClicked,
        )
    }
    PartLines(
        block = part.block,
        songBlock = part.songBlock,
        sungOrdinal = null,
        sungLines = emptyList(),
        notation = notation,
        styles = styles,
        editing = editing,
        actions = actions,
        typedLines = typedLines,
        metadata = metadata,
    )
    PartTail(block = part.songBlock, notation = notation, editing = editing, actions = actions)
}

/** Whether a chip over this block's head ([PartLead]) names a tempo or a time signature, which its head would say again. */
private fun SongBlock.hasTimingInLead() = contents.any {
    it.line < firstLine && it is SongBlockContent.Change && (it.setting == SongBlockContent.Change.Setting.TEMPO || it.setting == SongBlockContent.Change.Setting.TIME)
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
