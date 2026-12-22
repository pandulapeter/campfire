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

/** The largest text, as a part of the screen's height: larger, a short verse is shouted rather than read. */
private const val LARGEST_TEXT = 0.105f
private const val LARGEST_TITLE = 0.13f
