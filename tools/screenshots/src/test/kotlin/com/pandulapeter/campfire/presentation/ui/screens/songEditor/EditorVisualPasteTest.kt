/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.presentation.resources.visual_paste_lyrics
import com.pandulapeter.campfire.presentation.resources.visual_type_the_words
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Words pasted into a line of the editor's Visual pane: plain lyrics are cut into a verse per stanza, and a chord sheet's
 * chord rows are set into the words under them, drawn over them. A new song offers Paste lyrics until it has a line.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorVisualPasteTest {

    private val inSheet = hasAnyAncestor(isDialog())

    @Test
    fun `three stanzas pasted into a new song’s verse become three verses`() = runPasteTest {
        assertDrawn(pasteLyrics())
        tap(emptyRow())
        typedLine().performTextInput("Paper boat\nOn the river\n\nDrifting down\n\nTo the sea\nAt last\n")
        assertDrawn(hasContentDescription("Drifting down"))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(pasteLyrics()).fetchSemanticsNodes().isEmpty() }
        save()
        val blocks = ChordProSongBlocks.blocksOf(songFile().readText())
        assertEquals(listOf("verse", "verse", "verse"), blocks.map { it.environment })
        assertEquals(listOf(listOf("Paper boat", "On the river"), listOf("Drifting down"), listOf("To the sea", "At last")), blocks.map { block -> block.lines.map { it.lyrics?.text } })
    }

    @Test
    fun `a chord sheet pasted has its chords drawn over the words`() = runPasteTest {
        tap(emptyRow())
        typedLine().performTextInput("G          C\nPaper boat on the river\nD             G\nDrifting down to the sea\n")
        assertDrawn(hasContentDescription("[G]Paper boat [C]on the river"))
        assertDrawn(hasContentDescription("[D]Drifting down [G]to the sea"))
    }

    @Test
    fun `a page pasted around its lyrics leaves only the lyrics`() = runPasteTest {
        tap(emptyRow())
        typedLine().performTextInput(PAGE)
        assertDrawn(hasContentDescription("Amazing grace, how sweet the sound"))
        save()
        val blocks = ChordProSongBlocks.blocksOf(songFile().readText())
        assertEquals(PAGE_STANZAS, blocks.map { block -> block.lines.map { it.lyrics?.text } })
    }

    @Test
    fun `chordpro pasted keeps its chords and its chorus`() = runPasteTest {
        tap(emptyRow())
        typedLine().performTextInput("{start_of_chorus}\n[G]Sing it [C]loud\n[D]Sing it clear\n{end_of_chorus}\n")
        assertDrawn(hasContentDescription("[G]Sing it [C]loud"))
        save()
        val blocks = ChordProSongBlocks.blocksOf(songFile().readText())
        assertEquals(listOf("chorus"), blocks.map { it.environment })
        assertEquals(listOf("Sing it loud", "Sing it clear"), blocks.single().lines.map { it.lyrics?.text })
    }

    @Test
    fun `a whole song pasted takes the place of the new song’s template`() = runPasteTest {
        tap(emptyRow())
        typedLine().performTextInput(WHOLE_SONG)
        assertDrawn(hasContentDescription("[G]Sing it [C]loud"))
        save()
        assertEquals(WHOLE_SONG_SAVED, songFile().readText())
    }

    @Test
    fun `a whole song pasted into the text of a new song takes its template’s place until undone`() = runPasteTest {
        tap(hasText(string(Res.string.backing_view_text)) and hasClickAction())
        val field = onNode(hasSetTextAction() and !inSheet)
        field.performTextInputSelection(TextRange(NEW_SONG.indexOf("{end_of_verse}") - 1))
        field.performTextInput(WHOLE_SONG)
        waitForIdle()
        field.assertTextEquals(WHOLE_SONG_SAVED)
        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction() and !inSheet)
        field.assertTextEquals(NEW_SONG)
    }

    private val typedField = hasSetTextAction() and isFocused() and !inSheet

    private fun AppTestScope.emptyRow() = hasText(string(Res.string.visual_type_the_words)) and hasClickAction() and !inSheet

    private fun AppTestScope.pasteLyrics() = hasText(string(Res.string.visual_paste_lyrics)) and hasClickAction() and !inSheet

    private fun AppTestScope.typedLine(): SemanticsNodeInteraction {
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(typedField).fetchSemanticsNodes().isNotEmpty() }
        return onNode(typedField)
    }

    private fun AppTestScope.assertDrawn(matcher: SemanticsMatcher) =
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(matcher and !inSheet).fetchSemanticsNodes().isNotEmpty() }

    private fun AppTestScope.save() {
        val before = songFile().readText()
        tap(hasContentDescription(string(Res.string.save)) and hasClickAction() and isEnabled() and !inSheet)
        waitForLibrary { songFile().readText() != before }
    }

    private fun AppTestScope.songFile() = File(library, SONG_PATH)

    private fun runPasteTest(block: AppTestScope.() -> Unit) = runAppTest(
        libraryFiles = mapOf(SONG_PATH to NEW_SONG.encodeToByteArray()),
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
        tap(hasText(string(Res.string.backing_view_visual)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        block()
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire paste test"
        const val SONG_PATH = "songs/campfire_tests-editor_visual_paste.cho"

        val PAGE_STANZAS = listOf(
            listOf("Amazing grace, how sweet the sound", "That saved a wretch like me", "I once was lost, but now am found", "Was blind, but now I see"),
            listOf("’Twas grace that taught my heart to fear", "And grace my fears relieved", "How precious did that grace appear", "The hour I first believed"),
        )

        /** A lyrics page as it is copied whole: its menu over the song, its calls to action under it. */
        val PAGE = "Sign in\nSearch lyrics\nSubscribe to our newsletter\n\n" +
            PAGE_STANZAS.joinToString("\n\n") { it.joinToString("\n") } +
            "\n\nShare on Facebook\nSubmit corrections\nPrivacy policy\n© 2024 All rights reserved\n"

        const val WHOLE_SONG = "{title: Riverlight}\n{tempo: 90}\n\n{start_of_chorus}\n[G]Sing it [C]loud\n[D]Sing it clear\n{end_of_chorus}\n"

        const val WHOLE_SONG_SAVED = "{title: Riverlight}\n{artist: Campfire Tests}\n{key: }\n{capo: 0}\n{tempo: 90}\n{time: 4/4}\n\n" +
            "{start_of_chorus}\n[G]Sing it [C]loud\n[D]Sing it clear\n{end_of_chorus}\n"

        /** As the app writes a new song. */
        val NEW_SONG = "{title: $TITLE}\n{artist: Campfire Tests}\n{key: }\n{capo: 0}\n{tempo: 120}\n{time: 4/4}\n\n{start_of_verse}\n\n{end_of_verse}\n"
    }
}
