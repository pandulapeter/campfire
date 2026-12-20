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

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.GridPartNames
import com.pandulapeter.campfire.presentation.ui.chart.NamedPart
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.SungBacking
import com.pandulapeter.campfire.presentation.ui.chart.canBeGivenBacking
import com.pandulapeter.campfire.presentation.ui.chart.sungBackingOf

/**
 * A part of the song as the Visual pane draws it, holding all it is drawn from and nothing else ([visualPartsOf]), so that
 * an edit leaves every part it does not touch equal to what it was, which is then not drawn again: what a letter costs is
 * the part it is typed in, however long the song. Its lines ([songBlock], [drawnContents]) are counted from its own first
 * ([PartPlace]), or a line added would be a change of every part after it. What only its host needs to know of the rest of
 * the song is asked as it is needed ([VisualSongActions]), never handed to it.
 *
 * @param block Its place among the song's blocks.
 * @param isChangeOffered Whether the gap over it offers a tempo, time signature, or key change holding from it on.
 * @param isChorusOffered Whether the gap over it offers Repeat chorus ([ChordProSongBlocks.chorusRecallsAfter] the part
 *   before it).
 * @param drawnContents What its tabs, tunes, and pictures are drawn from, null where the editor draws none.
 * @param typed What is typed into in it ([typedInto]), null while nothing is.
 */
@Immutable
internal data class VisualPart(
    val block: Int,
    val songBlock: SongBlock,
    val isChangeOffered: Boolean,
    val isChorusOffered: Boolean,
    val drawnContents: VisualDrawnContents?,
    val kind: VisualPartKind,
    val typed: TypedInPart? = null,
)

/** What a [VisualPart] is drawn as. */
@Immutable
internal sealed interface VisualPartKind {

    /** A block of grids: the lane's sections at [sections] (indices among [ChordLane.sections]) with what the song says of each. */
    data class Grids(val sections: List<Pair<Int, GridPartNames>>) : VisualPartKind

    /**
     * Any other block.
     *
     * @param name What names it where it is a section of words, null for a recall or anything else ([namedPartOf]).
     * @param backing What plays under it, null where the song has no grid to play it over or the backing is not shown.
     * @param playedOver The name of what it is played over where the song gives it one: a grid's ([SongChartParts.gridTitles]),
     *   or the tab's or tune's its directive finds it by.
     * @param playedOverItem The block of the tab or tune it is played over ([PlayedOverItems]).
     * @param heardUnder The parts heard over the tab or tune it is, null where none is.
     * @param offeredSection The lyric section Add backing is offered for on its head, null where it is not.
     * @param sungLines Each of its lines' index among its section's as the backing names them ([sungLineIndicesOf]).
     * @param isPasteOffered Whether Paste lyrics stands under it ([pasteTargetOf]).
     */
    data class Lyrics(
        val name: NamedPart?,
        val backing: SungBacking?,
        val playedOver: String?,
        val playedOverItem: Int?,
        val heardUnder: List<NamedPart>?,
        val offeredSection: Int?,
        val sungLines: List<Int?>,
        val isPasteOffered: Boolean,
    ) : VisualPartKind
}

/**
 * The [parts] of [song] at [shownBlocks] as the Visual pane draws them on [lane], each alone, what they are drawn from of
 * [drawnContents] theirs; without the backing ([isBackingShown] false) nothing of what plays under what.
 */
internal fun visualPartsOf(
    parts: SongChartParts,
    shownBlocks: List<Int>,
    song: ChordProSong,
    lane: ChordLane?,
    isBackingShown: Boolean,
    drawnContents: VisualDrawnContents?,
): List<VisualPart> {
    val backingLane = lane?.takeIf { isBackingShown }
    val items = if (backingLane != null && drawnContents != null) playedOverItemsOf(parts, backingLane, drawnContents) else PlayedOverItems()
    val pasteTarget = pasteTargetOf(parts.parts)
    val recalls = ChordProSongBlocks.chorusRecallsAfter(parts.parts.map { it.songBlock })
    return shownBlocks.map { block ->
        val part = parts.parts[block]
        VisualPart(
            block = block,
            songBlock = part.songBlock.inOwnLines(),
            isChangeOffered = block > 0 && parts.blockTimings.getOrNull(block)?.isOpening != true,
            isChorusOffered = recalls.getOrElse(block - 1) { false },
            drawnContents = drawnContents?.ofPart(part.songBlock),
            kind = when (part) {
                is SongPart.Grids -> VisualPartKind.Grids(
                    lane?.let { shownSectionsOf(part, it, isBackingShown).map { section -> section to gridPartNamesOf(parts, it.sections[section].environment) } }.orEmpty(),
                )
                is SongPart.Lyrics -> visualLyricsOf(parts, part, song, backingLane, isBackingShown, items, isPasteOffered = block == pasteTarget)
            },
        )
    }
}

private fun visualLyricsOf(
    parts: SongChartParts,
    part: SongPart.Lyrics,
    song: ChordProSong,
    backingLane: ChordLane?,
    isBackingShown: Boolean,
    items: PlayedOverItems,
    isPasteOffered: Boolean,
): VisualPartKind.Lyrics {
    // A block handed to another program is played over nothing the pane can show.
    val lyric = part.lyric?.takeIf { part.songBlock.isLyricSection }
    val backing = lyric?.let { backingLane?.let { lane -> sungBackingOf(it, lane, parts.tuneNames) } }
    return VisualPartKind.Lyrics(
        name = namedPartOf(parts, part),
        backing = backing,
        // A tab or a tune played under it is named by the name the directive finds it by.
        playedOver = when (val target = backingLane?.let { backing?.targetOn(it) }) {
            null -> null
            else -> if (target.isTab || target.isTune) lyric?.sungOver?.name else parts.gridTitles[target.environment]
        },
        playedOverItem = items.itemOf[part.block],
        heardUnder = items.heardUnder[part.block]?.map(parts::namedPartOf),
        offeredSection = lyric?.takeIf { isBackingShown && it.canBeGivenBacking() && backing?.tune == null }?.section,
        sungLines = sungLineIndicesOf(part.songBlock, song),
        isPasteOffered = isPasteOffered,
    )
}

private fun gridPartNamesOf(parts: SongChartParts, environment: Int) =
    GridPartNames(title = parts.gridTitles[environment], playedUnder = parts.sungOver[environment].orEmpty().map(parts::namedPartOf))
