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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.resources.backing_no_backing
import com.pandulapeter.campfire.presentation.resources.backing_played_under
import com.pandulapeter.campfire.presentation.resources.backing_sung_over
import com.pandulapeter.campfire.presentation.resources.ic_redo
import com.pandulapeter.campfire.presentation.ui.chart.BackingOffer
import com.pandulapeter.campfire.presentation.ui.chart.HeadNote
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.headNoteOf
import com.pandulapeter.campfire.presentation.ui.chart.SectionHead
import com.pandulapeter.campfire.presentation.ui.chart.jumpTarget
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.SungBacking
import com.pandulapeter.campfire.presentation.ui.sections.SectionKind
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames
import com.pandulapeter.campfire.presentation.ui.songView.LocalBackingFollower
import com.pandulapeter.campfire.presentation.ui.songView.LocalSectionPlays
import com.pandulapeter.campfire.presentation.ui.songView.SectionPlays
import com.pandulapeter.campfire.presentation.ui.songView.SongPlayOrder
import com.pandulapeter.campfire.presentation.ui.songView.dimmedBy
import com.pandulapeter.campfire.presentation.ui.songView.rememberSectionFill
import org.jetbrains.compose.resources.painterResource

/**
 * A part of a song that is no grid on the Visual pane: its head, as a grid section's (its title, and for a lyric section
 * on a song with grids what plays under it, in a note as a grid names the parts heard under it: "Played over Intro", the
 * grid's name a link to it, its times and style on the head's line; else Add backing in the note's place where it can
 * be given backing, else "No backing"; lit while heard,
 * its pencil opening its sheet), then what it holds ([PartLines]). A part with no line
 * yet shows where its first will stand instead ([EmptyPartLine]), and Paste lyrics where the song has none at all
 * ([isPasteOffered], [PasteLyricsButton]).
 *
 * @param backing What plays under it, with the name of the grid it is sung over ([gridTitle]); null where the song has
 *   no grid to sing over, which leaves it no note.
 * @param backingOffer Add backing on its head, where it holds chords and plays nothing; null for none.
 * @param sungLines Each of its lines' index among its section's as the backing names them (`sungLineIndicesOf`).
 * @param links Its links to the tab or tune it is played over, or from the item it holds to the parts heard over it.
 * @param playOrder The order the pane dims what the backing has played by (`visualPlayOrderOf`), null while it plays nothing.
 */
@Composable
internal fun VisualLyricPart(
    part: SongPart.Lyrics,
    title: String,
    backing: SungBacking?,
    gridTitle: String?,
    sungLines: List<Int?>,
    litPass: Int?,
    isLit: Boolean,
    head: Modifier,
    handle: Modifier,
    isReorderable: Boolean,
    notation: ChordNotation,
    styles: VisualLineStyles,
    editing: VisualLineEditing,
    actions: VisualSongActions,
    isPasteOffered: Boolean,
    typedLines: List<Int>,
    playOrder: SongPlayOrder?,
    backingOffer: BackingOffer?,
    links: PlayedOverLinks,
) {
    // What the backing has played of the part is dimmed as song details dims a section: the whole part once it is played,
    // else each line sung.
    val follower = LocalBackingFollower.current
    val plays = remember(playOrder, follower, part.block) {
        if (playOrder == null || follower == null) null else SectionPlays(follower, playOrder, part.block)
    }
    val dimming = remember(plays) { plays?.sectionDimming() }
    CompositionLocalProvider(LocalSectionPlays provides plays) {
        Column(modifier = Modifier.fillMaxWidth().jumpTarget(PartJump.Lyrics(part.block)).then(if (dimming == null) Modifier else Modifier.dimmedBy(dimming))) {
            VisualLyricPartContent(
                part = part,
                title = title,
                backing = backing,
                gridTitle = gridTitle,
                sungLines = sungLines,
                litPass = litPass,
                isLit = isLit,
                head = head,
                handle = handle,
                isReorderable = isReorderable,
                notation = notation,
                styles = styles,
                editing = editing,
                actions = actions,
                isPasteOffered = isPasteOffered,
                typedLines = typedLines,
                backingOffer = backingOffer,
                links = links,
            )
        }
    }
}

/** What [VisualLyricPart] draws: its head, its lines, and what it offers. */
@Composable
private fun VisualLyricPartContent(
    part: SongPart.Lyrics,
    title: String,
    backing: SungBacking?,
    gridTitle: String?,
    sungLines: List<Int?>,
    litPass: Int?,
    isLit: Boolean,
    head: Modifier,
    handle: Modifier,
    isReorderable: Boolean,
    notation: ChordNotation,
    styles: VisualLineStyles,
    editing: VisualLineEditing,
    actions: VisualSongActions,
    isPasteOffered: Boolean,
    typedLines: List<Int>,
    backingOffer: BackingOffer?,
    links: PlayedOverLinks,
) {
    val isSungOver = backing != null && gridTitle != null
    val place = backing?.ordinal?.takeIf { isSungOver }?.let(BackingPlace::Sung)
    SectionHead(
        modifier = head,
        handleModifier = handle,
        title = title,
        passes = backing?.times?.takeIf { isSungOver },
        // Its style chip names its style.
        styleName = null,
        timing = null,
        litPass = litPass,
        isLit = isLit,
        isReorderable = isReorderable,
        isHidden = false,
        notes = when {
            links.heardUnder != null -> listOf(
                headNoteOf(
                    text = textResource(Res.string.backing_played_under, links.heardUnder.map { it.first }.joinIsolated(", ")),
                    named = links.heardUnder.mapNotNull { (name, target) -> target?.let { name to it } },
                ),
            )
            backing == null || part.lyric == null || backingOffer != null -> emptyList()
            gridTitle == null -> listOf(HeadNote(stringResource(Res.string.backing_no_backing)))
            else -> listOf(
                headNoteOf(textResource(Res.string.backing_sung_over, gridTitle), listOfNotNull((backing.grid?.let(PartJump::Grid) ?: links.sungOver)?.let { gridTitle to it })),
            )
        },
        progress = rememberSectionFill(place),
        place = place,
        backingOffer = backingOffer,
        onEdit = { actions.onPartClicked(part.block) },
    )
    PartLines(
        block = part.block,
        songBlock = part.songBlock,
        sungOrdinal = backing?.ordinal,
        sungLines = sungLines,
        notation = notation,
        styles = styles,
        editing = editing,
        actions = actions,
        typedLines = typedLines,
    )
    val block = part.songBlock
    if (block.recall != null) {
        VisualOtherContent(
            icon = painterResource(Res.drawable.ic_redo),
            name = block.label ?: sectionKindNames().getValue(SectionKind.CHORUS),
            line = block.firstLine,
            breadcrumb = "repeat",
        )
    }
    val isPending = editing.pending?.block == part.block
    if (!isPending && block.isLyricSection && block.recall == null && block.contents.none { it.line in block.firstLine..block.lastLine }) {
        EmptyPartLine(styles = styles, onStart = { editing.startPending(PendingLine(part.block, 0)) })
    }
    if (isPasteOffered) PasteLyricsButton(onPasted = { text -> actions.lines.onLyricsPasted(PendingLine(part.block, 0), text) })
    PartTail(block = block, notation = notation, actions = actions)
}
