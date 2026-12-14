/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.pandulapeter.campfire.presentation.ui.notation.NotationSystemPaint

/**
 * Where the tune written as the text it is handed has the notes the song's backing plays now (`tuneNotesHeardAt`), none
 * while it plays none of them; song details provides it beside [LocalGridBacking], and it reads state, so only what
 * draws a tune reads it.
 */
val LocalTuneNotesHeard = compositionLocalOf<((tune: String) -> Set<Int>)?> { null }

/**
 * The light on the notes heard of the tune written as [tune] ([LocalTuneNotesHeard]), moving from note to note as a
 * grid's lit bar moves from bar to bar; null where nothing plays the song's tunes.
 */
@Composable
internal fun rememberTuneNoteLight(tune: String): GridBarLight<Set<Int>>? {
    val heard = LocalTuneNotesHeard.current ?: return null
    val light = remember(heard, tune) { GridBarLight<Set<Int>>() }
    LaunchedEffect(light) {
        snapshotFlow { heard(tune).ifEmpty { null } }.collect { light.moveTo(it) }
    }
    return light
}

/** The notes [light] lights in [system], drawn from [top] at [scale] pixels to its unit, behind its heads and stems. */
internal fun DrawScope.drawLitNotes(system: NotationSystemPaint, top: Float, scale: Float, light: GridBarLight<Set<Int>>, color: Color) {
    if (system.notes.isEmpty()) return
    light.forEachLit { offsets, alpha ->
        system.notes.forEach { box ->
            if (box.offset !in offsets) return@forEach
            drawRoundRect(
                color = color,
                topLeft = Offset(box.left * scale, top + box.top * scale),
                size = Size((box.right - box.left) * scale, (box.bottom - box.top) * scale),
                cornerRadius = CornerRadius(LIT_NOTE_CORNER * scale),
                alpha = alpha,
            )
        }
    }
}

private const val LIT_NOTE_CORNER = 3f
