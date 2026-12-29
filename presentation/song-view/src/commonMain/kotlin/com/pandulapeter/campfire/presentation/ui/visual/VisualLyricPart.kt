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

import com.pandulapeter.campfire.chordpro.grid.SongBlock
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.listSeparator
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.visual_content_tune_for
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.resources.backing_no_backing
import com.pandulapeter.campfire.presentation.resources.backing_played_under
import com.pandulapeter.campfire.presentation.resources.backing_sung_over
import com.pandulapeter.campfire.presentation.resources.backing_sung_over_bars
import com.pandulapeter.campfire.presentation.ui.chart.HeadNote
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.headNoteOf
import com.pandulapeter.campfire.presentation.ui.chart.SectionHead
import com.pandulapeter.campfire.presentation.ui.chart.jumpTarget
import com.pandulapeter.campfire.presentation.ui.chart.sungPartTitleOf
import com.pandulapeter.campfire.presentation.ui.chart.LitSung
import com.pandulapeter.campfire.presentation.ui.songView.LocalBackingFollower
import com.pandulapeter.campfire.presentation.ui.songView.LocalSectionPlays
import com.pandulapeter.campfire.presentation.ui.songView.SECTION_GAP
import com.pandulapeter.campfire.presentation.ui.songView.SectionPlays
import com.pandulapeter.campfire.presentation.ui.songView.SongPlayOrder
import com.pandulapeter.campfire.presentation.ui.songView.chordOverhang
import com.pandulapeter.campfire.presentation.ui.songView.dimmedBy
import com.pandulapeter.campfire.presentation.ui.songView.rememberSectionFill

/**
 * A part of a song that is no grid on the Visual pane, [lyrics] of [part]: its head, as a grid section's ([title], and for a lyric section
 * on a song with grids what plays under it, in a note as a grid names the parts heard under it: "Played over the bars of Intro", the
 * grid's name a link to it, its times and style on the head's line; else Add backing in the note's place where it can
 * be given backing, else "No backing"; lit while heard,
 * its pencil opening its sheet), then what it holds ([PartLines]). A part with no line
 * yet shows where its first will stand instead ([EmptyPartLine]), and Paste lyrics where the song has none at all
 * ([VisualPartKind.Lyrics.isPasteOffered], [PasteLyricsButton]). What a song without a part holds (`SongBlock.isLoose`)
 * has no head.
 *
 * @param gridTitle The title of what it is played over, null where that is nothing or the song has no grid, which leaves it no note.
 * @param readLitSung The section heard over a grid, read here, so that a new one heard recomposes only the part it lights and
 *   the one it leaves.
 * @param playOrder The order the pane dims what the backing has played by, null while it plays nothing.
 * @param metadata The song's, which heads a tune added under a line.
 */
@Composable
internal fun VisualLyricPart(
    part: VisualPart,
    lyrics: VisualPartKind.Lyrics,
    title: String,
    gridTitle: String?,
    readLitSung: () -> LitSung?,
    head: Modifier,
    handle: Modifier,
    isReorderable: Boolean,
    notation: ChordNotation,
    styles: VisualLineStyles,
    editing: PartLineEditing,
    actions: VisualSongActions,
    playOrder: SongPlayOrder?,
    metadata: ChordProMetadata,
) {
    // What the backing has played of the part is dimmed as song details dims a section: the whole part once it is played,
    // else each line sung.
    val follower = LocalBackingFollower.current
    val plays = remember(playOrder, follower, part.block) {
        if (playOrder == null || follower == null) null else SectionPlays(follower, playOrder, part.block)
    }
    val dimming = remember(plays) { plays?.sectionDimming() }
    CompositionLocalProvider(LocalSectionPlays provides plays) {
        Column(modifier = Modifier.fillMaxWidth().jumpTarget(PartJump.Lyrics(part.block)).then(if (dimming == null) Modifier else Modifier.dimmedBy(dimming, overhang = chordOverhang(styles.lyrics)))) {
            if (part.songBlock.isLoose) {
                Spacer(modifier = Modifier.height(SECTION_GAP))
            } else {
                VisualLyricPartHead(
                    part = part,
                    lyrics = lyrics,
                    title = title,
                    gridTitle = gridTitle,
                    readLitSung = readLitSung,
                    head = head,
                    handle = handle,
                    isReorderable = isReorderable,
                    actions = actions,
                )
            }
            PartLines(
                block = part.block,
                songBlock = part.songBlock,
                sungOrdinal = lyrics.backing?.ordinal,
                sungLines = lyrics.sungLines,
                notation = notation,
                styles = styles,
                editing = editing,
                actions = actions,
                metadata = metadata,
            )
            val block = part.songBlock
            if (rememberShownPending(part.block, editing) == null && block.isLyricSection && block.recall == null && block.contents.none { it.line in block.firstLine..block.lastLine }) {
                EmptyPartLine(
                    styles = styles,
                    metadata = metadata,
                    pictureAfter = { editing.textLineOf(block.startLine) },
                    onStart = { editing.startPending(PendingLine(part.block, before = null)) },
                    // A note opens the part right after its start line, anything else follows the part.
                    onAdded = { addition -> if (addition == PartAddition.Note) actions.lines.typed.onNoteAdded(LinePlace(part.block, -1)) else actions.adding.onAdded(part.block, addition) },
                )
            }
            if (lyrics.isPasteOffered) PasteLyricsButton(onPasted = { text -> actions.lines.onLyricsPasted(PendingLine(part.block, before = null), text) })
            PartTail(block = block, notation = notation, editing = editing, actions = actions)
        }
    }
}

/** The head of [VisualLyricPart]. */
@Composable
private fun VisualLyricPartHead(
    part: VisualPart,
    lyrics: VisualPartKind.Lyrics,
    title: String,
    gridTitle: String?,
    readLitSung: () -> LitSung?,
    head: Modifier,
    handle: Modifier,
    isReorderable: Boolean,
    actions: VisualSongActions,
) {
    val backing = lyrics.backing
    val isSungOver = backing != null && gridTitle != null
    val litSung by remember(readLitSung, backing?.ordinal) { derivedStateOf { readLitSung()?.takeIf { it.ordinal == backing?.ordinal } } }
    // A part that is one tab or tune plays it from its head, which stands for the item as a row of its own would.
    val item = rememberOnlyItemHead(part.songBlock)
    val place = backing?.ordinal?.takeIf { isSungOver }?.let(BackingPlace::Sung) ?: item?.place
    SectionHead(
        modifier = head,
        handleModifier = handle,
        title = item?.tuneName?.takeIf { part.songBlock.label == null }?.let { withInstrumentOf(part.songBlock, textResource(Res.string.visual_content_tune_for, it)) } ?: title,
        passes = backing?.times?.takeIf { isSungOver },
        // Its style chip names its style.
        styleName = null,
        // A chip over the head names each ([PartLead]).
        timing = null,
        litPass = litSung?.pass?.takeIf { backing != null && backing.times > 1 },
        isLit = litSung != null,
        isReorderable = isReorderable,
        isHidden = false,
        notes = notesOf(lyrics, gridTitle),
        progress = rememberSectionFill(place),
        place = place,
        backingOffer = lyrics.offeredSection?.let { rememberBackingOffer(actions, part.block, it, title) },
        onEdit = { actions.onPartClicked(part.block) },
    )
}

/**
 * What the head of [lyrics] says of what plays with it, each name a link: the parts heard over the tab or tune it is, else
 * what it is played over ([gridTitle]).
 */
@Composable
private fun notesOf(lyrics: VisualPartKind.Lyrics, gridTitle: String?): List<HeadNote> {
    val backing = lyrics.backing
    if (lyrics.heardUnder != null) {
        val heard = lyrics.heardUnder.map { sungPartTitleOf(it) to it.block?.let(PartJump::Lyrics) }
        return listOf(
            headNoteOf(
                text = textResource(Res.string.backing_played_under, heard.map { it.first }.joinIsolated(listSeparator())),
                named = heard.mapNotNull { (name, target) -> target?.let { name to it } },
            ),
        )
    }
    if (backing == null || lyrics.offeredSection != null) return emptyList()
    if (gridTitle == null) return listOf(HeadNote(stringResource(Res.string.backing_no_backing)))
    // A grid is named as its bars: a chorus over its own grid would else read as played over itself.
    val (text, target) = when (val grid = backing.grid) {
        null -> Res.string.backing_sung_over to lyrics.playedOverItem?.let(PartJump::Lyrics)
        else -> Res.string.backing_sung_over_bars to PartJump.Grid(grid)
    }
    return listOf(headNoteOf(textResource(text, gridTitle), listOfNotNull(target?.let { gridTitle to it })))
}

/**
 * The head of a part that is one item and nothing else ([onlyItemOf]), which stands for the item: where the backing plays
 * the tab or tune from ([place], for its chips), and the name a tune is found by ([tuneName], which its head takes, as
 * the links of the parts played over it name it). Null for any other part, and where the pane draws nothing.
 */
@Composable
private fun rememberOnlyItemHead(block: SongBlock): OnlyItemHead? {
    val drawnContents = LocalVisualDrawnContents.current ?: return null
    val item = remember(block) { onlyItemOf(block) } ?: return null
    val tune = drawnContents.tuneOf(item)
    return OnlyItemHead(place = drawnContents.tabEnvironmentsOf(item)?.let(BackingPlace::Tabs) ?: tune?.text?.let(BackingPlace::Tune), tuneName = tune?.name)
}

/** What [rememberOnlyItemHead] finds. */
private data class OnlyItemHead(val place: BackingPlace?, val tuneName: String?)
