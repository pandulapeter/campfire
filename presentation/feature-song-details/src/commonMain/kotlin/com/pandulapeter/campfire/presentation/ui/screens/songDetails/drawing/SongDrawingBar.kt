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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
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
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.drawing.SongDrawing
import com.pandulapeter.campfire.presentation.ui.drawing.on
import org.jetbrains.compose.resources.painterResource

/**
 * The app bar of song details ([appBar]), or, while the song is drawn on, what it is drawn with in its place: as tall, so
 * that the page does not move under the finger as drawing starts and ends. The bar is [width] wide.
 */
@Composable
internal fun AppBarOrDrawingBar(mode: SongDrawingMode, width: Dp, appBar: @Composable () -> Unit) = Crossfade(targetState = mode.active) { drawing ->
    if (drawing == null) appBar() else SongDrawingBar(drawing = drawing, hasRoomForColors = width >= COLORS_IN_BAR_MIN_WIDTH, onDone = mode::finish)
}

@Composable
private fun SongDrawingBar(drawing: SongDrawing, hasRoomForColors: Boolean, onDone: () -> Unit) = CampfireTopAppBar(
    navigationIcon = { CampfireIconButton(icon = painterResource(Res.drawable.ic_check), label = stringResource(Res.string.done), onClick = onDone) },
    title = {},
    actions = {
        SongDrawing.Tool.entries.forEach { tool -> ToolButton(tool = tool, isSelected = drawing.tool == tool, onClick = { drawing.tool = tool }) }
        val isEnabled = drawing.tool != SongDrawing.Tool.ERASER
        if (hasRoomForColors) {
            Spacer(modifier = Modifier.width(16.dp))
            LyricMark.Color.entries.forEach { color ->
                val isSelected = drawing.color == color
                CampfireIconButton(
                    modifier = Modifier.semantics { selected = isSelected },
                    label = color.label(),
                    enabled = isEnabled,
                    onClick = { drawing.color = color },
                ) {
                    ColorDisc(color = color, isEnabled = isEnabled, isRinged = isSelected)
                }
            }
            Spacer(modifier = Modifier.width(16.dp))
        } else {
            ColorMenu(color = drawing.color, isEnabled = isEnabled, onChanged = { drawing.color = it })
        }
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_undo),
            label = stringResource(Res.string.song_editor_undo),
            shortcut = KeyShortcut.UNDO,
            enabled = drawing.canUndo,
            onClick = drawing::undo,
        )
    },
)

/** Takes the last stroke back with Ctrl / Cmd + Z while [mode]'s song is drawn on and nothing covers it ([isUncovered]). */
internal fun Modifier.undoesDrawing(mode: SongDrawingMode, isUncovered: Boolean) = onPreviewKeyEvent { event ->
    val drawing = mode.active?.takeIf { isUncovered && KeyShortcut.UNDO.matches(event) } ?: return@onPreviewKeyEvent false
    if (event.type == KeyEventType.KeyDown) drawing.undo()
    true
}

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

/** The colour drawn in, opening the others under it: four beside the tools would not fit a narrow bar. */
@Composable
private fun ColorMenu(color: LyricMark.Color, isEnabled: Boolean, onChanged: (LyricMark.Color) -> Unit) = OverflowMenu(
    button = { open ->
        CampfireIconButton(label = color.label(), enabled = isEnabled, onClick = open) {
            ColorDisc(color = color, isEnabled = isEnabled, isRinged = true)
        }
    },
) { select ->
    LyricMark.Color.entries.forEach { option ->
        val isSelected = option == color
        CampfireMenuItem(
            modifier = Modifier.semantics { selected = isSelected },
            text = { Text(option.label()) },
            leadingIcon = { ColorDisc(color = option, isEnabled = true, isRinged = isSelected, isNamed = false) },
            onClick = { select { onChanged(option) } },
        )
    }
}

/** A disc of [color] as a pen draws it, in a ring where it [isRinged], the one drawn in. */
@Composable
private fun ColorDisc(color: LyricMark.Color, isEnabled: Boolean, isRinged: Boolean, isNamed: Boolean = true) {
    val label = color.label()
    val shown = color.on(MaterialTheme.colorScheme.background, LyricMark.Tool.PEN).let { if (isEnabled) it else it.copy(alpha = 0.38f) }
    Box(
        modifier = Modifier
            .size(24.dp)
            .then(if (isNamed) Modifier.semantics { contentDescription = label } else Modifier)
            .border(width = 2.dp, color = if (isRinged) shown else Color.Transparent, shape = CircleShape)
            .padding(4.dp)
            .background(color = shown, shape = CircleShape),
    )
}

@Composable
private fun LyricMark.Color.label() = stringResource(
    when (this) {
        LyricMark.Color.RED -> Res.string.drawing_color_red
        LyricMark.Color.YELLOW -> Res.string.drawing_color_yellow
        LyricMark.Color.GREEN -> Res.string.drawing_color_green
        LyricMark.Color.BLUE -> Res.string.drawing_color_blue
    },
)

/** Ten buttons of 48 dp, the room between them, and a little over. */
private val COLORS_IN_BAR_MIN_WIDTH = 520.dp
