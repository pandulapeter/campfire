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

import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame

/** The text of a page of the audience screen as rows are made of it: a frame's sections, or the title of a page with none. */
internal class AudiencePageText(
    val sections: List<Section>,
    val isRightToLeft: Boolean,
    val isTitleCard: Boolean,
) {

    /** @param source The index of the frame's section it is of, null for the title of a page with none. */
    class Section(val source: Int?, val heading: Line?, val lines: List<Line>)

    class Line(
        val style: AudienceRowStyle,
        val text: String,
        val chords: List<AudienceFrame.Chord> = emptyList(),
        val formatting: List<AudienceFrame.Formatting> = emptyList(),
    )
}

/**
 * What [frame]'s page says. One with nothing to sing on it is the song's title: the screen is then neither empty nor
 * showing the name of a section nobody can sing, and at the start of a song that opens with an intro it is what an
 * audience wants to know. Null for a frame that has not even that, which is a black screen.
 */
internal fun audiencePageTextOf(frame: AudienceFrame): AudiencePageText? {
    val isTitleCard = frame.sections.none { it.lines.isNotEmpty() }
    val sections = if (isTitleCard) {
        listOf(
            AudiencePageText.Section(
                source = null,
                heading = null,
                lines = listOf(
                    AudiencePageText.Line(style = AudienceRowStyle.TITLE, text = frame.title),
                    AudiencePageText.Line(style = AudienceRowStyle.ARTIST, text = frame.artist),
                ).filter { it.text.isNotBlank() },
            ),
        )
    } else {
        frame.sections.mapIndexed { index, section ->
            AudiencePageText.Section(
                source = index,
                heading = section.heading?.takeIf { it.isNotBlank() }?.let { AudiencePageText.Line(style = AudienceRowStyle.HEADING, text = it) },
                lines = section.lines.filter { it.text.isNotBlank() }.map { line ->
                    AudiencePageText.Line(style = line.kind.rowStyle, text = line.text, chords = line.chords, formatting = line.formatting)
                },
            )
        }
    }.filter { it.heading != null || it.lines.isNotEmpty() }
    return if (sections.isEmpty()) null else AudiencePageText(sections = sections, isRightToLeft = frame.isRightToLeft, isTitleCard = isTitleCard)
}

private val AudienceFrame.LineKind.rowStyle
    get() = when (this) {
        AudienceFrame.LineKind.LYRICS -> AudienceRowStyle.LYRICS
        AudienceFrame.LineKind.CHORDS -> AudienceRowStyle.CHORDS
        AudienceFrame.LineKind.NOTE -> AudienceRowStyle.NOTE
    }
