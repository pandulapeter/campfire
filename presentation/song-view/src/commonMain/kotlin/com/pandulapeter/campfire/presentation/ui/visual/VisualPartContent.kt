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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProImages
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_content_tune_for
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.songView.SECTION_GAP

/**
 * What [block] holds but its lines: a comment ([VisualComment]), a change ([VisualChange]), or a quiet row for anything else ([VisualOtherContent]), a
 * tab, a tune, or a picture drawn under it ([LocalVisualDrawnContents]), typed as written where the pane draws them
 * ([VisualSourceField], while [editing] names its first line), but for a picture, which opens its sheet, and moved and removed beside its field. The one item of
 * a part ([onlyItemOf]) has no row of its own: its head names it.
 */
@Composable
internal fun VisualPartContent(block: SongBlock, content: SongBlockContent, notation: ChordNotation, editing: PartLineEditing, actions: VisualSongActions) {
    when (content) {
        is SongBlockContent.Line -> Unit
        is SongBlockContent.Comment -> VisualComment(
            comment = content,
            isSongRightToLeft = LocalVisualDrawnContents.current?.isRightToLeft ?: (LocalLayoutDirection.current == LayoutDirection.Rtl),
            notation = notation,
            onClick = { actions.onItemClicked(content) },
        )
        is SongBlockContent.Change -> VisualChange(change = content, notation = notation, onClick = { actions.onItemClicked(content) })
        is SongBlockContent.Other -> {
            val drawnContents = LocalVisualDrawnContents.current
            val tune = drawnContents?.tuneOf(content)
            val lines = remember(block, content) { sourceLinesOf(block, content) }
            val isTyped = drawnContents != null && editing.source == lines.first
            val isNamedByHead = remember(block, content) { onlyItemOf(block) == content }
            val drawn = drawnContents?.textOf(content)
            // A picture written as an `{image}` line opens its sheet; one drawn otherwise (SVG) is typed as written.
            val isPicture = content.kind == SongBlockContent.Kind.PICTURE && drawnContents?.sourceOf(lines)?.let(ChordProImages::attributesOn) != null
            VisualOtherContent(
                modifier = Modifier.heldWhilePressed(place = editing.textLineOf(lines.first), isTyped = isTyped),
                icon = otherContentIconOf(content.kind),
                name = tune?.name?.let { textResource(Res.string.visual_content_tune_for, it) } ?: otherContentNameOf(content),
                drawn = drawn,
                // Under a head naming it, what is not drawn shows its lines as written, so that nothing names it twice.
                written = drawnContents?.writtenOf(content) ?: drawnContents?.sourceOf(lines)?.takeIf { isNamedByHead && drawn == null }?.lines(),
                backingPlace = drawnContents?.tabEnvironmentsOf(content)?.let(BackingPlace::Tabs) ?: tune?.text?.let(BackingPlace::Tune),
                isNamedByHead = isNamedByHead,
                onType = drawnContents?.let {
                    if (isPicture) {
                        { actions.onItemClicked(content) }
                    } else {
                        {
                            println("Visual item typed as written: ${content.kind.name.lowercase()}")
                            editing.startSource(lines.first, lines.count())
                        }
                    }
                },
                source = if (isTyped) {
                    {
                        VisualSourceField(
                            modifier = Modifier.typedLineBackdrop(isTypedInto = true),
                            line = lines.first,
                            written = actions.lines.items.sourceOf(lines.first until lines.first + editing.sourceLineCount).orEmpty(),
                            isRightToLeft = drawnContents.isRightToLeft,
                            drawing = LocalVisualContentDrawing.current,
                            editing = editing,
                            onEdited = actions.lines.items.onEdited,
                            onMoved = { isUp ->
                                val count = editing.sourceLineCount
                                actions.lines.items.onMoved(lines.first until lines.first + count, isUp)?.let { editing.startSource(it, count) }
                            },
                            canMove = { isUp -> actions.lines.items.canMove(lines.first until lines.first + editing.sourceLineCount, isUp) },
                            onRemoved = { actions.lines.items.onRemoved(lines.first until lines.first + editing.sourceLineCount) },
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

/**
 * What stands before the head of [block], the song's part at [index]: its lead (`SongBlock.contents` before its first
 * line: a note under the header, a picture between two parts), drawn a section's gap below what comes before it and
 * moving with the part.
 */
@Composable
internal fun PartLead(index: Int, block: SongBlock, notation: ChordNotation, editing: PartLineEditing, actions: VisualSongActions) {
    val pending = rememberShownPending(index, editing)
    val lead = remember(block, pending) { leadContentsOf(block, pending) }
    if (lead.isNotEmpty()) {
        Column(modifier = Modifier.padding(top = SECTION_GAP)) {
            lead.forEach { VisualPartContent(block = block, content = it, notation = notation, editing = editing, actions = actions) }
        }
    }
}

/** What follows [block]'s own lines where it is the song's last: the tail of the song, drawn under all the part shows. */
@Composable
internal fun PartTail(block: SongBlock, notation: ChordNotation, editing: PartLineEditing, actions: VisualSongActions) {
    val tail = remember(block) { block.contents.filter { it.line > block.lastLine } }
    tail.forEach { VisualPartContent(block = block, content = it, notation = notation, editing = editing, actions = actions) }
}
