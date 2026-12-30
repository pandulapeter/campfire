/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.forms

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.new_song_placeholder_artist
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_metadata_edit
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** The form of what a song is, filled in by keyboard. */
@OptIn(ExperimentalTestApi::class)
internal class SongMetadataFormTest {

    @Test
    fun `an artist typed after Tab replaces the one a song of no named artist has`() = runFormTest(artist = null) {
        typeIntoArtist("Dave Petrel")
        assertEquals("Dave Petrel", artist())
    }

    @Test
    fun `an artist the song names is kept when Tab reaches it`() = runFormTest(artist = ARTIST) {
        typeIntoArtist("x")
        assertEquals(ARTIST.length + 1, artist().length)
    }

    @Test
    fun `a field touched before its first letter is typed into there`() = runFormTest(artist = ARTIST) {
        onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))[ARTIST_FIELD].performTouchInput { click(Offset(TEXT_INSET, height / 2f)) }
        waitForIdle()
        onNode(hasSetTextAction() and isFocused()).performTextInput("The ")
        waitForIdle()
        assertEquals("The $ARTIST", artist())
    }

    @Test
    fun `a sort name shows gone with a new title and one typed after it is written`() = runFormTest(artist = ARTIST, header = "{sorttitle: Old}\n") {
        assertEquals("Old", field(SORT_TITLE_FIELD))
        retype(field = 0, words = "The Paper Boat")
        assertEquals("", field(SORT_TITLE_FIELD))
        // The very name the old title was sorted by, which is kept for being typed.
        retype(field = SORT_TITLE_FIELD, words = "Old")
        assertEquals("Old", field(SORT_TITLE_FIELD))
        tap(hasText(string(Res.string.save)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitForLibrary { File(library, SONG_PATH).readText().startsWith("{title: The Paper Boat}\n{sorttitle: Old}\n") }
    }

    private fun AppTestScope.retype(field: Int, words: String) {
        onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))[field].performTextReplacement(words)
        waitForIdle()
    }

    /** Moves on by Tab from the field before the artist's and types [words]. */
    private fun AppTestScope.typeIntoArtist(words: String) {
        onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))[ARTIST_FIELD - 1].performSemanticsAction(SemanticsActions.RequestFocus)
        waitForIdle()
        onNode(hasSetTextAction() and isFocused()).performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        // The field before may have a button of its own between the two.
        if (onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().isEmpty()) onNode(isFocused()).performKeyInput { pressKey(Key.Tab) }
        waitForIdle()
        onNode(hasSetTextAction() and isFocused()).performTextInput(words)
        waitForIdle()
    }

    private fun AppTestScope.artist() = field(ARTIST_FIELD)

    private fun AppTestScope.field(index: Int) =
        onAllNodes(hasSetTextAction() and hasAnyAncestor(isDialog()))[index].fetchSemanticsNode().config[SemanticsProperties.EditableText].text

    private fun runFormTest(artist: String?, header: String = "", block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to "{title: $TITLE}\n$header{artist: ${artist ?: PLACEHOLDER}}\n\nWords\n".encodeToByteArray()),
        window = TestWindow.DESKTOP,
    ) {
        assertEquals(PLACEHOLDER, string(Res.string.new_song_placeholder_artist))
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasText(TITLE, substring = true) and hasClickAction())
        onNode(hasClickLabel(string(Res.string.song_details_metadata_edit))).performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        block()
    }

    private companion object {
        const val TITLE = "Campfire form test"
        const val SONG_PATH = "songs/form.cho"
        const val ARTIST = "Campfire Tests"
        const val PLACEHOLDER = "Unknown artist"

        /** The artist's place among the form's fields, after the title and the subtitle. */
        const val ARTIST_FIELD = 2

        /** After the album, the three credits, and the copyright. */
        const val SORT_TITLE_FIELD = 8

        /** Just inside the padding a field's words start after. */
        const val TEXT_INSET = 17f
    }
}
