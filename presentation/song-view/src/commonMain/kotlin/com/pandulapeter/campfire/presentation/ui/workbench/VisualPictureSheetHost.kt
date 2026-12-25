/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.edit.ChordProImages
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineOffsets
import com.pandulapeter.campfire.data.model.image.PictureLinks
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorImagePlace
import com.pandulapeter.campfire.presentation.ui.visual.LocalVisualContentDrawing
import com.pandulapeter.campfire.presentation.ui.visual.LocalVisualPicturePick
import com.pandulapeter.campfire.presentation.ui.visual.PictureReplacement
import com.pandulapeter.campfire.presentation.ui.visual.VisualDrawnContent
import com.pandulapeter.campfire.presentation.ui.visual.VisualPictureSheet
import com.pandulapeter.campfire.presentation.ui.visual.pictureAlignmentChanges
import com.pandulapeter.campfire.presentation.ui.visual.pictureAlignmentOf
import com.pandulapeter.campfire.presentation.ui.visual.pictureSizeChanges
import com.pandulapeter.campfire.presentation.ui.visual.pictureSizeOf

/**
 * The sheet of the picture written on the line [line] of the draft's [text] ([VisualPictureSheet]), where one is open:
 * read from the line as it is, each size or alignment picked one undo step through [edits], a move handing over the line
 * it then stands on ([onMoved]), Replace and Download through the editor's [LocalVisualPicturePick] in the line's place.
 * A line that no longer draws a picture (taken out) shows the picture as it was while the sheet slides away.
 */
@Composable
internal fun VisualPictureSheetHost(line: Int?, text: String, edits: LaneEdits, onMoved: (Int) -> Unit, onDismiss: () -> Unit) {
    val opened = line ?: return
    val written = remember(text, opened) {
        val start = ChordProLineOffsets.lineStartOf(text, opened)
        text.substring(start, ChordProLineOffsets.lineEndOf(text, start)).takeIf { ChordProImages.attributesOn(it) != null }
    }
    // The last picture found, for the sheet to keep showing while it slides out after a Remove.
    val kept = remember(opened) { arrayOfNulls<String>(1) }
    if (written != null) kept[0] = written
    val picture = written ?: kept[0] ?: return
    val attributes = remember(picture) { ChordProImages.attributesOn(picture).orEmpty() }
    val pick = LocalVisualPicturePick.current
    val drawing = LocalVisualContentDrawing.current
    val src = attributes["src"]
    val place = EditorImagePlace.Replacing(opened)
    val (canMoveUp, canMoveDown) = remember(text, opened) { movesOf(text, opened..opened) }
    VisualPictureSheet(
        drawn = drawing?.let { { VisualDrawnContent(drawing = it, text = picture) } },
        replace = pick?.let {
            PictureReplacement(
                canPickPhotos = it.canPickPhotos,
                onPick = { source ->
                    println("Visual picture replaced: ${source.name.lowercase()}")
                    it.onPick(source, place)
                },
                onLink = {
                    println("Visual picture replaced: link")
                    it.onLink(place)
                },
            )
        },
        onDownload = pick?.takeIf { src != null && PictureLinks.isLink(src) }?.let {
            {
                println("Visual picture downloaded")
                it.onDownload(src.orEmpty(), place)
            }
        },
        onMoved = { isUp -> if (written != null) edits.itemMoved(opened..opened, isUp)?.let(onMoved) },
        canMoveUp = canMoveUp,
        canMoveDown = canMoveDown,
        size = pictureSizeOf(attributes),
        onSized = { size ->
            println("Visual picture resized: ${size.name.lowercase()}")
            edits.changeText { current -> ChordProImages.withAttributes(current, opened, pictureSizeChanges(size)) }
        },
        alignment = pictureAlignmentOf(attributes),
        onAligned = { alignment ->
            println("Visual picture aligned: ${alignment.name.lowercase()}")
            edits.changeText { current -> ChordProImages.withAttributes(current, opened, pictureAlignmentChanges(alignment)) }
        },
        onRemove = { if (written != null) edits.itemRemoved(opened..opened) },
        onDismiss = onDismiss,
    )
}
