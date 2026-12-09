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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_no_backing
import com.pandulapeter.campfire.presentation.resources.backing_sung_over
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.visual_add_line
import com.pandulapeter.campfire.presentation.ui.chart.SectionHead
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.SungBacking
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import org.jetbrains.compose.resources.painterResource

/**
 * A part of a song that is no grid on the Visual pane: its head, as a grid section's (its title, and for a lyric section
 * on a song with grids what plays under it, "Sung over Intro" or "No backing", its times and groove, lit while heard,
 * its pencil opening its sheet), then its lines drawn and edited in place ([VisualLyricLine]), then Add line where it
 * is a section of its own (never a recall, which writes no line).
 *
 * @param backing What plays under it, with the name of the grid it is sung over ([gridTitle]); null where the song has
 *   no grid to sing over, which leaves it no note.
 * @param sungLines Each of its lines' index among its section's as the backing names them (`sungLineIndicesOf`).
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
) = Column(modifier = Modifier.fillMaxWidth()) {
    val isSungOver = backing != null && gridTitle != null
    SectionHead(
        modifier = head,
        handleModifier = handle,
        title = title,
        passes = backing?.times?.takeIf { isSungOver },
        groove = backing?.groove?.takeIf { isSungOver },
        timing = null,
        litPass = litPass,
        isLit = isLit,
        isReorderable = isReorderable,
        isHidden = false,
        notes = when {
            backing == null || part.lyric == null -> emptyList()
            gridTitle == null -> listOf(stringResource(Res.string.backing_no_backing))
            else -> listOf(textResource(Res.string.backing_sung_over, gridTitle))
        },
        onEdit = { actions.onPartClicked(part.block) },
    )
    val ordinal = backing?.ordinal
    part.songBlock.lines.forEachIndexed { index, line ->
        // A line typed into keeps its field while its words are all taken, which leaves a blank line in the text.
        val lyrics = line.lyrics ?: EMPTY_LINE.takeIf { editing.line == line.line }
        if (lyrics == null) {
            Spacer(modifier = Modifier.height(with(LocalDensity.current) { styles.measurements.lyricsLineHeight.toDp() }))
        } else {
            VisualLyricLine(
                line = line,
                lyrics = lyrics,
                sung = ordinal?.let { sung -> sungLines.getOrNull(index)?.let { SungLine(sung, it) } },
                notation = notation,
                styles = styles,
                editing = editing,
                joinedTo = joinedLineOf(part.songBlock.lines, index),
                onChordClicked = actions.onChordClicked,
                onChordMoved = { bracket, position -> actions.onChordMoved(line.line, bracket, position) },
                onWordsEdited = { start, end, words, merge -> actions.onWordsEdited(line.line, start, end, words, merge) },
                onLineJoined = { actions.onLineJoined(line.line) },
            )
        }
    }
    if (part.songBlock.recall == null && part.lyric != null) {
        TextButton(modifier = Modifier.padding(top = 4.dp), onClick = { actions.onLineAdded(part.block) }) {
            Icon(modifier = Modifier.size(18.dp), painter = painterResource(Res.drawable.ic_add), contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(Res.string.visual_add_line))
        }
    }
}

/** The words of a line typed into while all of them are taken. */
private val EMPTY_LINE = ChordProLine.Lyrics(text = "", chords = emptyList())
