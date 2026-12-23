/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.pictures

import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.InlinePicture
import kotlin.math.roundToInt

/** What this picture was read as: a drawing says it itself, a file is among [sizes], by its name. */
fun ChordProBlock.Image.sizeAmong(sizes: Map<String, SongImageSize>): SongImageSize? = when (val drawing = svg) {
    null -> sizes[src]
    else -> drawing.picture?.let { SongImageSize.Known(width = it.width.roundToInt().coerceAtLeast(1), height = it.height.roundToInt().coerceAtLeast(1)) }
}

/** The song with each picture among its words told its size ([ChordProLine.Lyrics.withPictureSizes]). */
fun ChordProSong.withPictureSizes(sizes: Map<String, SongImageSize>): ChordProSong {
    val sized = blocks.withPictureSizes(sizes)
    return if (sized === blocks) this else copy(blocks = sized)
}

private fun List<ChordProBlock>.withPictureSizes(sizes: Map<String, SongImageSize>): List<ChordProBlock> = if (none { it.holdsPictures() }) this else map { block ->
    when {
        !block.holdsPictures() -> block
        block is ChordProBlock.Section -> block.copy(lines = block.lines.map { if (it is ChordProLine.Lyrics) it.withPictureSizes(sizes) else it })
        block is ChordProBlock.ChorusRecall -> block.copy(blocks = block.blocks.withPictureSizes(sizes))
        else -> block
    }
}

private fun ChordProBlock.holdsPictures(): Boolean = when (this) {
    is ChordProBlock.Section -> lines.any { it is ChordProLine.Lyrics && it.pictures.isNotEmpty() }
    is ChordProBlock.ChorusRecall -> blocks.any { it.holdsPictures() }
    else -> false
}

/**
 * The line with each of its pictures told its size, a file's from [sizes]: its layout depends on it, so it is part of what
 * the line is. A picture that cannot be drawn (a file the library lacks, an id nothing has, SVG that is not known) is left
 * out: a placeholder or a sentence in its place would break the line, and a sign over a word is no part of it.
 */
fun ChordProLine.Lyrics.withPictureSizes(sizes: Map<String, SongImageSize>): ChordProLine.Lyrics =
    if (pictures.isEmpty()) this else copy(pictures = pictures.mapNotNull { picture -> picture.sizeAmong(sizes)?.let { picture.copy(size = it) } })

private fun InlinePicture.sizeAmong(sizes: Map<String, SongImageSize>): InlinePicture.Size? = when (val drawing = svg) {
    null -> (sizes[src] as? SongImageSize.Known)?.let { InlinePicture.Size(width = it.width.toFloat(), height = it.height.toFloat()) }
    else -> drawing.picture?.let { InlinePicture.Size(width = it.width, height = it.height) }
}
