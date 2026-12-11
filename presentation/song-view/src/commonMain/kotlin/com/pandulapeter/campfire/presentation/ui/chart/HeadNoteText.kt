/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_go_to_part
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * A head's [note], each part's name in it a link to the part ([PartJumps]) where the pane offers them: drawn in the
 * theme's primary color, underlined, and laid over by a button of its own the shape of the name (a name wrapping onto a
 * second line is pressed on either), with a hand over it, focused by the keyboard as any button is, and read as "Go to
 * Verse 1". Plain text elsewhere.
 */
@Composable
internal fun HeadNoteText(note: HeadNote) {
    val colors = MaterialTheme.colorScheme
    val jumps = LocalPartJumps.current
    if (note.links.isEmpty() || jumps == null) {
        Text(text = note.text, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        return
    }
    val linkColor = colors.primary
    val text = remember(note, linkColor) {
        buildAnnotatedString {
            append(note.text)
            note.links.forEach { addStyle(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline), it.start, it.end) }
        }
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Box {
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, onTextLayout = { layout = it })
        // The layout of a note that changed is the old text's until the new one is laid out, its ranges not the links'.
        layout?.takeIf { it.layoutInput.text == text }?.let { placed -> note.links.forEach { link -> NoteLink(layout = placed, link = link, jumps = jumps) } }
    }
}

/** The button over a [link]'s name, as the [layout] places it, its press taking the page to the part through [jumps]. */
@Composable
private fun NoteLink(layout: TextLayoutResult, link: HeadNoteLink, jumps: PartJumps) {
    val path = remember(layout, link) { layout.getPathForRange(link.start, link.end) }
    val bounds = path.getBounds()
    val shape = remember(path) { GenericShape { _, _ -> addPath(path, Offset(-bounds.left, -bounds.top)) } }
    val label = textResource(Res.string.backing_go_to_part, link.name)
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    Box(
        modifier = Modifier
            .offset { IntOffset(bounds.left.roundToInt(), bounds.top.roundToInt()) }
            .size(with(density) { bounds.width.toDp() }, with(density) { bounds.height.toDp() })
            .clip(shape)
            .pointerHoverIcon(PointerIcon.Hand)
            .semantics { contentDescription = label }
            .clickable(role = Role.Button) { scope.launch { jumps.jumpTo(link.target) } },
    )
}
