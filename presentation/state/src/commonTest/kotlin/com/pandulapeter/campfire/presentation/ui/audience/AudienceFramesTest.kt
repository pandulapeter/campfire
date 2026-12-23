/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.audience

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class AudienceFramesTest {

    @Test
    fun `a frame arrives as it was sent`() = assertEquals(FRAME, AudienceFrames.decode(AudienceFrames.encode(FRAME))?.frame)

    @Test
    fun `a black screen arrives as one`() = assertNull(assertNotNull(AudienceFrames.decode(AudienceFrames.encode(null))).frame)

    @Test
    fun `a frame that says less or more than this version knows is still drawn - on black where it does not say`() {
        val received = AudienceFrames.decode(
            """{"version":1,"frame":{"mode":"LYRICS","title":"Song","accentColor":255,"mood":"calm","sections":[{"lines":[{"text":"Words","font":"serif"}]}]}}""",
        )
        assertEquals(
            AudienceFrame(
                mode = AudienceMode.LYRICS,
                title = "Song",
                accentColor = 255,
                sections = listOf(AudienceFrame.Section(lines = listOf(AudienceFrame.Line(text = "Words")))),
            ),
            received?.frame,
        )
        assertEquals(false, received?.frame?.isLight)
        assertEquals(AudienceView.PAGE, received?.frame?.view)
    }

    @Test
    fun `a frame of a newer protocol changes nothing on the screen`() {
        assertNull(AudienceFrames.decode("""{"version":2,"frame":{"mode":"KARAOKE"}}"""))
    }

    @Test
    fun `a message that is no frame changes nothing on the screen`() {
        assertNull(AudienceFrames.decode("hello"))
        assertNull(AudienceFrames.decode("""{"frame":null}"""))
        assertNull(AudienceFrames.decode("""{"version":1,"frame":{"mode":"KARAOKE","title":"","accentColor":0}}"""))
    }

    private companion object {
        val FRAME = AudienceFrame(
            mode = AudienceMode.LYRICS_AND_CHORDS,
            title = "Song",
            artist = "Artist",
            isFirstPage = true,
            isRightToLeft = true,
            isLight = true,
            view = AudienceView.LINES,
            place = AudienceFrame.Place(section = 0, line = 1),
            accentColor = 0xFFB86C,
            sections = listOf(
                AudienceFrame.Section(
                    heading = "Verse",
                    isContinued = true,
                    lines = listOf(
                        AudienceFrame.Line(text = "| Am | F |", kind = AudienceFrame.LineKind.CHORDS),
                        AudienceFrame.Line(
                            text = "Words to sing",
                            chords = listOf(AudienceFrame.Chord(position = 6, name = "Am")),
                            formatting = listOf(AudienceFrame.Formatting(start = 0, end = 5, style = AudienceFrame.Formatting.Style.BOLD)),
                        ),
                    ),
                ),
            ),
        )
    }
}
