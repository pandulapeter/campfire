/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.audience

import androidx.compose.ui.geometry.Size
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.audience.parts

/**
 * [frame] ready to be drawn on [screen], or null where there is nothing of it to show or no room to show it.
 *
 * @param previousSize The text size of the page before this one, of the same song on the same screen (`fitAudiencePage`).
 */
internal suspend fun AudienceTypesetter.prepare(frame: AudienceFrame, screen: Size, previousSize: Float?, breathe: suspend () -> Unit): PreparedAudiencePage? {
    val text = audiencePageTextOf(frame) ?: return null
    val margins = audienceMarginsOf(screen)
    val hasTitle = frame.isFirstPage && !text.isTitleCard && (frame.title.isNotBlank() || frame.artist.isNotBlank())
    val measured = measure(text, breathe)
    val layout = fitAudiencePage(
        page = measured,
        // The text set at a size is a hair wider or narrower than its measures say.
        width = (screen.width - 2 * margins.width) * 0.99f,
        height = screen.height - if (hasTitle) titleRoomOf(screen) + margins.height else 2 * margins.height,
        largest = screen.height * if (text.isTitleCard) LARGEST_TITLE else LARGEST_TEXT,
        previousSize = previousSize.takeUnless { text.isTitleCard },
        breathe = { breathe() },
    ) ?: return null
    val page = set(text, measured, layout, breathe)
    return if (hasTitle) page.withTitle(setTitle(frame.title, frame.artist, titleSizeOf(screen), screen.width - 2 * margins.width)) else page
}

/**
 * The song of [frame] ready to be shown by the section on [screen], each of its [parts][AudienceFrame.parts] a page of its
 * own, null for one that says nothing or has no room.
 *
 * They are set in one size, the smallest any of them needs, so that the words do not grow and shrink as the song goes on.
 * But for a part much longer than the others ([LEAST_PART_SIZE]), which alone is set smaller: a song is not to be read
 * from closer up for the sake of one long passage of it.
 */
internal suspend fun AudienceTypesetter.prepareParts(frame: AudienceFrame, screen: Size, breathe: suspend () -> Unit): List<PreparedAudiencePage?> {
    val margins = audienceMarginsOf(screen)
    val width = (screen.width - 2 * margins.width) * 0.99f
    val largest = screen.height * LARGEST_PART_TEXT
    val parts = frame.parts.mapIndexed { index, sections ->
        val hasTitle = index == 0 && frame.isFirstPage && (frame.title.isNotBlank() || frame.artist.isNotBlank())
        val height = screen.height - if (hasTitle) titleRoomOf(screen) + margins.height else 2 * margins.height
        audiencePageTextOf(frame.copy(sections = frame.sections.slice(sections)))?.takeUnless { it.isTitleCard }?.let { text ->
            val measured = measure(text, breathe)
            fitAudiencePage(page = measured, width = width, height = height, largest = largest, breathe = { breathe() })?.let { SongPart(text, measured, it, height, hasTitle) }
        }
    }
    val size = sharedPartSizeOf(parts.mapNotNull { it?.layout?.size }) ?: return parts.map { null }
    return parts.map { part ->
        if (part == null) return@map null
        val layout = part.takeIf { it.layout.size > size }?.let { arrange(it.measured, size, width, it.height) }?.let { layoutOf(part.measured, it) } ?: part.layout
        val page = set(part.text, part.measured, layout, breathe)
        if (part.hasTitle) page.withTitle(setTitle(frame.title, frame.artist, titleSizeOf(screen), screen.width - 2 * margins.width)) else page
    }
}

/** The one size for the parts of a song that fit in [sizes] at most, those too small to have a say in it left out. */
internal fun sharedPartSizeOf(sizes: List<Float>) = sizes.filter { it >= sizes.max() * LEAST_PART_SIZE }.minOrNull()

private class SongPart(val text: AudiencePageText, val measured: MeasuredPage, val layout: AudienceLayout, val height: Float, val hasTitle: Boolean)

/** The song of [frame] ready to be shown by the line on [screen], or null where there is nothing of it to show or no room to show it. */
internal suspend fun AudienceTypesetter.prepareLines(frame: AudienceFrame, screen: Size, breathe: suspend () -> Unit): PreparedAudienceLines? {
    val text = audiencePageTextOf(frame)?.takeUnless { it.isTitleCard } ?: return null
    val margins = audienceMarginsOf(screen)
    val height = screen.height - 2 * margins.height
    val measured = measure(text, breathe)
    val layout = fitAudienceLines(
        page = measured,
        width = (screen.width - 2 * margins.width) * 0.99f,
        height = height,
        largest = screen.height * LARGEST_LINE_TEXT,
        breathe = { breathe() },
    ) ?: return null
    val lines = layout.lineSpansOf(measured)
    val texts = List(lines.size) { mutableListOf<PreparedAudiencePage.PlacedText>() }
    // A heading goes with the line after it.
    setRows(text, measured, layout, breathe).forEach { (row, placed) ->
        val index = lines.indexOfFirst { it.section > row.section || it.section == row.section && it.line >= (row.line ?: 0) }
        if (index >= 0) texts[index] += placed
    }
    return PreparedAudienceLines(
        textSize = layout.size,
        width = layout.width * layout.size,
        lines = lines.map { AudienceLineSpan(it.section, it.line, top = it.top * layout.size, bottom = it.bottom * layout.size) },
        texts = texts,
        height = height,
        announced = colors.announced,
    )
}

/** The largest text, as a part of the screen's height: larger, a short verse is shouted rather than read. */
private const val LARGEST_TEXT = 0.105f
private const val LARGEST_TITLE = 0.13f

/** What is alone on the screen can be larger, being all there is to read. */
private const val LARGEST_PART_TEXT = 0.14f
private const val LARGEST_LINE_TEXT = 0.17f

/** The part of the largest size of the song's parts that a part has to be read in to have a say in the size of all. */
private const val LEAST_PART_SIZE = 0.6f
