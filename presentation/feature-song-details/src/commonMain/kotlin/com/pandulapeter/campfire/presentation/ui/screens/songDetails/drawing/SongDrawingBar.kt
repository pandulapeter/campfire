/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.drawing

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.done
import com.pandulapeter.campfire.presentation.resources.drawing_color_blue
import com.pandulapeter.campfire.presentation.resources.drawing_color_green
import com.pandulapeter.campfire.presentation.resources.drawing_color_red
import com.pandulapeter.campfire.presentation.resources.drawing_color_yellow
import com.pandulapeter.campfire.presentation.resources.drawing_eraser
import com.pandulapeter.campfire.presentation.resources.drawing_highlighter
import com.pandulapeter.campfire.presentation.resources.drawing_pen
import com.pandulapeter.campfire.presentation.resources.ic_check
import com.pandulapeter.campfire.presentation.resources.ic_draw
import com.pandulapeter.campfire.presentation.resources.ic_eraser
import com.pandulapeter.campfire.presentation.resources.ic_highlighter
import com.pandulapeter.campfire.presentation.resources.ic_undo
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.appBar.CampfireTopAppBar
import com.pandulapeter.campfire.presentation.ui.drawing.SongDrawing
import com.pandulapeter.campfire.presentation.ui.drawing.on
import org.jetbrains.compose.resources.painterResource

/**
 * The app bar of song details ([appBar]), or, while the song is drawn on, what it is drawn with in its place: as tall, so
 * that the page does not move under the finger as drawing starts and ends.
 */
@Composable
internal fun AppBarOrDrawingBar(mode: SongDrawingMode, appBar: @Composable () -> Unit) = Crossfade(targetState = mode.active) { drawing ->
    if (drawing == null) appBar() else SongDrawingBar(drawing = drawing, onDone = mode::finish)
}

@Composable
private fun SongDrawingBar(drawing: SongDrawing, onDone: () -> Unit) = CampfireTopAppBar(
    navigationIcon = { CampfireIconButton(icon = painterResource(Res.drawable.ic_check), label = stringResource(Res.string.done), onClick = onDone) },
    title = {},
    actions = {
        SongDrawing.Tool.entries.forEach { tool -> ToolButton(tool = tool, isSelected = drawing.tool == tool, onClick = { drawing.tool = tool }) }
        ColorButton(color = drawing.color, isEnabled = drawing.tool != SongDrawing.Tool.ERASER, onChanged = { drawing.color = it })
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_undo),
            label = stringResource(Res.string.song_editor_undo),
            enabled = drawing.canUndo,
            onClick = drawing::undo,
        )
    },
)

@Composable
private fun ToolButton(tool: SongDrawing.Tool, isSelected: Boolean, onClick: () -> Unit) = CampfireIconButton(
    modifier = Modifier.semantics { selected = isSelected },
    icon = painterResource(
        when (tool) {
            SongDrawing.Tool.PEN -> Res.drawable.ic_draw
            SongDrawing.Tool.HIGHLIGHTER -> Res.drawable.ic_highlighter
            SongDrawing.Tool.ERASER -> Res.drawable.ic_eraser
        },
    ),
    label = stringResource(
        when (tool) {
            SongDrawing.Tool.PEN -> Res.string.drawing_pen
            SongDrawing.Tool.HIGHLIGHTER -> Res.string.drawing_highlighter
            SongDrawing.Tool.ERASER -> Res.string.drawing_eraser
        },
    ),
    colors = if (isSelected) {
        IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
    } else {
        IconButtonDefaults.iconButtonColors()
    },
    onClick = onClick,
)

/** The colour drawn in, a press moving on to the next: four in a row would not fit a narrow bar beside the tools. */
@Composable
private fun ColorButton(color: LyricMark.Color, isEnabled: Boolean, onChanged: (LyricMark.Color) -> Unit) = CampfireIconButton(
    label = stringResource(
        when (color) {
            LyricMark.Color.RED -> Res.string.drawing_color_red
            LyricMark.Color.YELLOW -> Res.string.drawing_color_yellow
            LyricMark.Color.GREEN -> Res.string.drawing_color_green
            LyricMark.Color.BLUE -> Res.string.drawing_color_blue
        },
    ),
    enabled = isEnabled,
    onClick = { onChanged(LyricMark.Color.entries[(color.ordinal + 1) % LyricMark.Color.entries.size]) },
) {
    val shown = color.on(MaterialTheme.colorScheme.background, LyricMark.Tool.PEN)
    Box(
        modifier = Modifier
            .size(24.dp)
            .border(width = 2.dp, color = MaterialTheme.colorScheme.outline, shape = CircleShape)
            .background(color = if (isEnabled) shown else shown.copy(alpha = 0.38f), shape = CircleShape),
    )
}
