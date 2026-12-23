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
import com.pandulapeter.campfire.presentation.ui.audience.AudienceView
import com.pandulapeter.campfire.presentation.ui.audience.parts

/**
 * Makes the [AudienceSheet] of a frame. A song shown by the section or by the line is set as a whole once and kept, so that
 * the next of them is there the moment the song comes to it.
 */
internal class AudienceSheets {

    /** The song set last, as [Setting] says it was. */
    private var setting: Setting? = null
    private var parts: List<PreparedAudiencePage?> = emptyList()
    private var lines: PreparedAudienceLines? = null

    /**
     * [frame] ready to be drawn on [screen], or null where there is nothing of it to show or no room to show it.
     *
     * @param font What the texts are set with, which are set again where it is another.
     * @param previousSize The text size of the page before this one (`fitAudiencePage`), read only for a page.
     */
    suspend fun sheetOf(frame: AudienceFrame, screen: Size, font: Any?, typesetter: AudienceTypesetter, previousSize: Float?, breathe: suspend () -> Unit): AudienceSheet? {
        val place = frame.place
        if (frame.view == AudienceView.PAGE || place == null) return typesetter.prepare(frame = frame, screen = screen, previousSize = previousSize, breathe = breathe)
        val wanted = Setting(song = frame.copy(place = null), screen = screen, font = font)
        if (setting != wanted) {
            // Forgotten first, as another frame may come while this one is being set.
            setting = null
            parts = if (frame.view == AudienceView.SECTION) typesetter.prepareParts(frame, screen, breathe) else emptyList()
            lines = if (frame.view == AudienceView.LINES) typesetter.prepareLines(frame, screen, breathe) else null
            setting = wanted
        }
        return if (frame.view == AudienceView.SECTION) {
            parts.getOrNull(frame.parts.indexOfFirst { place.section in it })
        } else {
            lines?.let { AudienceLinesSheet(song = it, sung = it.indexOf(section = place.section, line = place.line ?: 0)) }
        }
    }

    private data class Setting(val song: AudienceFrame, val screen: Size, val font: Any?)
}
