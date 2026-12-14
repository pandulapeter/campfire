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
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_content_tune_for
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.songView.SECTION_GAP

/**
 * What a part holds but its lines: a comment ([VisualComment]), or a quiet row for anything else ([VisualOtherContent]), a
 * tab, a tune, or a picture drawn under it ([LocalVisualDrawnContents]).
 */
@Composable
internal fun VisualPartContent(content: SongBlockContent, notation: ChordNotation, actions: VisualSongActions) {
    when (content) {
        is SongBlockContent.Line -> Unit
        is SongBlockContent.Comment -> VisualComment(comment = content, notation = notation, onClick = { actions.onNoteClicked(content) })
        is SongBlockContent.Other -> {
            val drawnContents = LocalVisualDrawnContents.current
            val tune = drawnContents?.tuneOf(content)
            VisualOtherContent(
                icon = otherContentIconOf(content.kind),
                name = tune?.name?.let { textResource(Res.string.visual_content_tune_for, it) } ?: otherContentNameOf(content),
                line = content.line,
                breadcrumb = content.kind.name.lowercase(),
                drawn = drawnContents?.textOf(content),
                written = drawnContents?.writtenOf(content),
                backingPlace = drawnContents?.tabEnvironmentOf(content)?.let(BackingPlace::Tab) ?: tune?.text?.let(BackingPlace::Tune),
            )
        }
    }
}

/**
 * What stands before [block]'s head, its lead (`SongBlock.contents` before its first line: a note under the header, a
 * picture between two parts), drawn a section's gap below what comes before it and moving with the part.
 */
@Composable
internal fun PartLead(block: SongBlock, notation: ChordNotation, actions: VisualSongActions) {
    val lead = remember(block) { block.contents.filter { it.lastLine < block.firstLine } }
    if (lead.isNotEmpty()) {
        Column(modifier = Modifier.padding(top = SECTION_GAP)) {
            lead.forEach { VisualPartContent(content = it, notation = notation, actions = actions) }
        }
    }
}

/** What follows [block]'s own lines where it is the song's last: the tail of the song, drawn under all the part shows. */
@Composable
internal fun PartTail(block: SongBlock, notation: ChordNotation, actions: VisualSongActions) {
    val tail = remember(block) { block.contents.filter { it.line > block.lastLine } }
    tail.forEach { VisualPartContent(content = it, notation = notation, actions = actions) }
}
