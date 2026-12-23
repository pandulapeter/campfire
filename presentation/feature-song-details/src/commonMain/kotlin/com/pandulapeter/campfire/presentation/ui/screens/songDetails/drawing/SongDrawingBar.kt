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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.drawing_color_blue
import com.pandulapeter.campfire.presentation.resources.drawing_color_green
import com.pandulapeter.campfire.presentation.resources.drawing_color_red
import com.pandulapeter.campfire.presentation.resources.drawing_color_yellow
import com.pandulapeter.campfire.presentation.resources.drawing_eraser
import com.pandulapeter.campfire.presentation.resources.drawing_highlighter
import com.pandulapeter.campfire.presentation.resources.drawing_pen
import com.pandulapeter.campfire.presentation.resources.drawing_remove_all
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.resources.ic_delete
import com.pandulapeter.campfire.presentation.resources.ic_draw
import com.pandulapeter.campfire.presentation.resources.ic_eraser
import com.pandulapeter.campfire.presentation.resources.ic_highlighter
import com.pandulapeter.campfire.presentation.resources.ic_redo
import com.pandulapeter.campfire.presentation.resources.ic_save
import com.pandulapeter.campfire.presentation.resources.ic_undo
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_redo
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.ui.chordProField.undoShortcuts
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.appBar.CampfireTopAppBar
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.components.saveShortcut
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
    if (drawing == null) appBar() else SongDrawingBar(drawing = drawing, width = width, canSave = mode.canSave, onClose = mode::leave, onSave = mode::finish)
}

@Composable
private fun SongDrawingBar(drawing: SongDrawing, width: Dp, canSave: Boolean, onClose: () -> Unit, onSave: () -> Unit) = CampfireTopAppBar(
    navigationIcon = { CampfireIconButton(icon = painterResource(Res.drawable.ic_clear), label = stringResource(Res.string.close), onClick = onClose) },
    title = {},
    actions = {
        val hasRoomForTools = width >= TOOLS_IN_BAR_MIN_WIDTH
        if (hasRoomForTools) {
            SongDrawing.Tool.entries.forEach { tool ->
                val isSelected = drawing.tool == tool
                ToolButton(modifier = Modifier.semantics { selected = isSelected }, tool = tool, isSelected = isSelected, onClick = { drawing.tool = tool })
            }
        } else {
            ToolMenu(drawing)
        }
        ColorPicker(drawing = drawing, isMenu = width < COLORS_IN_BAR_MIN_WIDTH)
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_undo),
            label = stringResource(Res.string.song_editor_undo),
            shortcut = KeyShortcut.UNDO,
            enabled = drawing.canUndo,
            onClick = drawing::undo,
        )
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_redo),
            label = stringResource(Res.string.song_editor_redo),
            shortcut = KeyShortcut.REDO,
            enabled = drawing.canRedo,
            onClick = drawing::redo,
        )
        if (hasRoomForTools) {
            CampfireIconButton(
                icon = painterResource(Res.drawable.ic_delete),
                label = stringResource(Res.string.drawing_remove_all),
                enabled = drawing.hasMarks,
                onClick = drawing::removeAll,
            )
        }
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_save),
            label = stringResource(Res.string.save),
            shortcut = KeyShortcut.SAVE,
            enabled = canSave,
            onClick = onSave,
        )
    },
)

/** The bar's keys while [mode]'s song is drawn on and nothing covers it ([isUncovered]): undo, redo, and save. */
internal fun Modifier.drawingShortcuts(mode: SongDrawingMode, isUncovered: Boolean): Modifier {
    val drawing = mode.active?.takeIf { isUncovered } ?: return this
    return undoShortcuts(onUndo = drawing::undo, onRedo = drawing::redo).saveShortcut { if (mode.canSave) mode.finish() }
}

private fun SongDrawing.removeAll() {
    println("Drawing: every stroke removed")
    clear()
}

/** The colours beside one another, or, where there is no room for them ([isMenu]), the one drawn in, opening the others. */
@Composable
private fun ColorPicker(drawing: SongDrawing, isMenu: Boolean) {
    val isEnabled = drawing.tool != SongDrawing.Tool.ERASER
    if (isMenu) return ColorMenu(color = drawing.color, isEnabled = isEnabled, onChanged = { drawing.color = it })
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
}

/** The tool drawn with, opening the others under it and, last, what takes every stroke out: a phone's bar has no room for them all. */
@Composable
private fun ToolMenu(drawing: SongDrawing) = OverflowMenu(
    button = { open -> ToolButton(tool = drawing.tool, isSelected = true, onClick = open) },
) { select ->
    SongDrawing.Tool.entries.forEach { tool ->
        val isSelected = drawing.tool == tool
        CampfireMenuItem(
            modifier = Modifier.semantics { selected = isSelected },
            text = { Text(tool.label()) },
            leadingIcon = { Icon(painter = painterResource(tool.icon), contentDescription = null) },
            onClick = { select { drawing.tool = tool } },
        )
    }
    CampfireMenuItem(
        text = { Text(stringResource(Res.string.drawing_remove_all)) },
        leadingIcon = { Icon(painter = painterResource(Res.drawable.ic_delete), contentDescription = null) },
        enabled = drawing.hasMarks,
        onClick = { select(drawing::removeAll) },
    )
}

@Composable
private fun ToolButton(modifier: Modifier = Modifier, tool: SongDrawing.Tool, isSelected: Boolean, onClick: () -> Unit) = CampfireIconButton(
    modifier = modifier,
    icon = painterResource(tool.icon),
    label = tool.label(),
    colors = if (isSelected) {
        IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
    } else {
        IconButtonDefaults.iconButtonColors()
    },
    onClick = onClick,
)

private val SongDrawing.Tool.icon
    get() = when (this) {
        SongDrawing.Tool.PEN -> Res.drawable.ic_draw
        SongDrawing.Tool.HIGHLIGHTER -> Res.drawable.ic_highlighter
        SongDrawing.Tool.ERASER -> Res.drawable.ic_eraser
    }

@Composable
private fun SongDrawing.Tool.label() = stringResource(
    when (this) {
        SongDrawing.Tool.PEN -> Res.string.drawing_pen
        SongDrawing.Tool.HIGHLIGHTER -> Res.string.drawing_highlighter
        SongDrawing.Tool.ERASER -> Res.string.drawing_eraser
    },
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

/** Nine buttons of 48 dp and a little over. */
private val TOOLS_IN_BAR_MIN_WIDTH = 456.dp

/** Twelve buttons, the room around the colours, and a little over. */
private val COLORS_IN_BAR_MIN_WIDTH = 632.dp
