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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.LaneSection
import com.pandulapeter.campfire.presentation.ui.chart.LitSung
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.sectionTitleOf
import com.pandulapeter.campfire.presentation.ui.songView.SongPlayOrder

/**
 * One [part] of the Visual pane's song ([VisualSong]), drawn from itself alone: the gap over it ([AddBetweenParts]), what
 * stands before its head ([PartLead]), then a block of grids as the chord lane's sections ([LaneSection]) with all else it
 * holds under them, or any other its head and lines ([VisualLyricPart]). Its lines are its own ([PartPlace]), and so are
 * those of its typing ([PartLineEditing]) and of what it asks of the host ([ofPart]), by where it stands among the parts
 * ([readParts]) as it asks.
 */
@Composable
internal fun VisualSongPart(
    part: VisualPart,
    readParts: () -> List<SongPart>,
    lane: ChordLane?,
    songStyle: String?,
    readLitBar: () -> Int?,
    readLitPass: () -> Int?,
    readBeat: () -> MetronomeBeat?,
    readLitSung: () -> LitSung?,
    head: Modifier,
    handle: Modifier,
    isReorderable: Boolean,
    notation: ChordNotation,
    styles: VisualLineStyles,
    isBackingShown: Boolean,
    playOrder: SongPlayOrder?,
    songActions: VisualSongActions,
    songEditing: VisualLineEditing,
    metadata: ChordProMetadata,
) {
    val place = remember(part.block, readParts) { PartPlace(part.block, readParts) }
    val typed by rememberUpdatedState(part.typed)
    val editing = remember(songEditing, place) { PartLineEditing(songEditing, place, readTyped = { typed }) }
    val actions = remember(songActions, place) { songActions.ofPart(place) }
    CompositionLocalProvider(
        LocalVisualDrawnContents provides part.drawnContents,
        LocalPickedChordPlace provides LocalPickedChordPlace.current?.ofPart(place),
    ) {
        PartGap(part = part, readParts = readParts, metadata = metadata, editing = songEditing, adding = songActions.adding)
        PartLead(index = part.block, block = part.songBlock, notation = notation, editing = editing, actions = actions)
        when (val kind = part.kind) {
            is VisualPartKind.Grids -> {
                if (lane != null) {
                    kind.sections.forEachIndexed { index, (section, names) ->
                        // The block moves whole, by the head of its first grid.
                        val isFirst = index == 0
                        LaneSection(
                            lane = lane,
                            index = section,
                            names = names,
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
                    metadata = metadata,
                )
                PartTail(block = part.songBlock, notation = notation, editing = editing, actions = actions)
            }
            is VisualPartKind.Lyrics -> VisualLyricPart(
                part = part,
                lyrics = kind,
                title = visualPartTitleOf(part.songBlock, part.block, kind.name),
                gridTitle = kind.backing?.grid?.let { grid -> lane?.let { sectionTitleOf(it.sections[grid], grid, kind.playedOver) } } ?: kind.playedOver,
                readLitSung = readLitSung,
                head = head,
                handle = handle,
                isReorderable = isReorderable,
                notation = notation,
                styles = styles,
                editing = editing,
                actions = actions,
                playOrder = playOrder,
                metadata = metadata,
            )
        }
    }
}

/** The gap over [part] ([AddBetweenParts]): what is picked goes after the part before it, else opens the song. */
@Composable
private fun PartGap(part: VisualPart, readParts: () -> List<SongPart>, metadata: ChordProMetadata, editing: VisualLineEditing, adding: VisualAddActions) {
    val block = part.block
    val after = (block - 1).takeIf { it >= 0 }
    AddBetweenParts(
        metadata = metadata,
        pictureAfter = { readParts().let { parts -> if (after != null) pictureLineAfter(parts[after].songBlock) else parts[block].songBlock.leadLine - 1 } },
        isChangeOffered = part.isChangeOffered,
        onSectionAdded = { environment, label -> adding.onSectionAdded(after, environment, label)?.let { editing.startPending(PendingLine(block = it, before = null)) } },
        onChorusRepeated = after?.takeIf { part.isChorusOffered }?.let { { adding.onChorusRepeated(it) } },
        onAdded = { addition -> if (addition is PartAddition.Change) adding.onChangeAddedBefore(block, addition.setting) else adding.onAdded(after, addition) },
    )
}

/** Whether a chip over this block's head ([PartLead]) names a tempo or a time signature, which its head would say again. */
private fun SongBlock.hasTimingInLead() = contents.any {
    it.line < firstLine && it is SongBlockContent.Change && (it.setting == SongBlockContent.Change.Setting.TEMPO || it.setting == SongBlockContent.Change.Setting.TIME)
}
