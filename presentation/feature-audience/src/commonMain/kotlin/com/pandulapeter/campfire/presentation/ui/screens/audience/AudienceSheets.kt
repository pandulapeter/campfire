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
 * Makes the [AudienceSheet]s of a song. One shown by the section or by the line is set as a whole once and kept, so that the
 * next of them is there the moment the song comes to it: the last one of either view, which a song whose lines are known
 * only while it plays goes back and forth between.
 */
internal class AudienceSheets {

    private val kept = mutableMapOf<AudienceView, SetSong>()

    /**
     * What [song] has on [screen] at each place of it, null where there is nothing to show or no room to show it.
     *
     * @param song A frame without its place, which a page has none of.
     * @param font What the texts are set with, which are set again where it is another.
     * @param previousSize The text size of the page before this one (`fitAudiencePage`), read only for a page.
     */
    suspend fun sheetsOf(
        song: AudienceFrame,
        screen: Size,
        font: Any?,
        typesetter: AudienceTypesetter,
        previousSize: Float?,
        breathe: suspend () -> Unit,
    ): (AudienceFrame.Place?) -> AudienceSheet? {
        if (song.view == AudienceView.PAGE) return typesetter.prepare(frame = song, screen = screen, previousSize = previousSize, breathe = breathe).let { page -> { page } }
        kept[song.view]?.takeIf { it.song == song && it.screen == screen && it.font == font }?.let { return it.sheetAt }
        val sheetAt: (AudienceFrame.Place?) -> AudienceSheet? = if (song.view == AudienceView.SECTION) {
            val sheets = typesetter.prepareParts(song, screen, breathe)
            val parts = song.parts
            ({ place -> place?.let { sheets.getOrNull(parts.indexOfFirst { part -> it.section in part }) } })
        } else {
            val lines = typesetter.prepareLines(song, screen, breathe)
            ({ place -> if (place == null || lines == null) null else AudienceLinesSheet(song = lines, sung = lines.indexOf(section = place.section, line = place.line ?: 0)) })
        }
        kept[song.view] = SetSong(song, screen, font, sheetAt)
        return sheetAt
    }

    private class SetSong(val song: AudienceFrame, val screen: Size, val font: Any?, val sheetAt: (AudienceFrame.Place?) -> AudienceSheet?)
}
