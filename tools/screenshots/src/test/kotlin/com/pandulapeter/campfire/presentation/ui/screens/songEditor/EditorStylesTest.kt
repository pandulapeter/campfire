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

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_songs_style_automatic
import com.pandulapeter.campfire.presentation.resources.style_default
import com.pandulapeter.campfire.presentation.resources.backing_swing
import com.pandulapeter.campfire.presentation.resources.backing_view_text
import com.pandulapeter.campfire.presentation.resources.backing_view_visual
import com.pandulapeter.campfire.presentation.resources.close
import com.pandulapeter.campfire.presentation.resources.edit_style
import com.pandulapeter.campfire.presentation.resources.metronome_tempo_slider
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.visual_add_here
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The song's styles in the editor: the Visual pane shows no card of the song (its tempo and time signature are among
 * the Song defaults of the sheet the editor's title opens, edited nowhere else) and the song's style whole from the start, its style
 * pill opening its style sheet, with no swing for the automatic style; a part's play button on the Visual pane plays the song from it, plays
 * on into Text, and stops as the editor closes.
 */
@OptIn(ExperimentalTestApi::class)
internal class EditorStylesTest {

    @Test
    fun `the Visual pane shows the song’s style but no card of the song and its style pill opens the style sheet with no swing for the automatic style`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openEditor()
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.visual_add_here))).fetchSemanticsNodes().isNotEmpty() }
        // The editor's title is the one way to the About the song sheet, whose Song defaults are the tempo and the time
        // signature, edited nowhere on the pane.
        assertEquals(1, onAllNodes(hasClickLabel(string(Res.string.song_details_song_info))).fetchSemanticsNodes().size, "The pane showed a card of the song.")
        assertTrue(onAllNodes(hasContentDescription(string(Res.string.metronome_tempo_slider))).fetchSemanticsNodes().isEmpty(), "The tempo was edited twice.")
        val editStyle = string(Res.string.edit_style)
        tap(hasText(string(Res.string.backing_songs_style_automatic)) and SemanticsMatcher("edits the style") { it.config.getOrNull(SemanticsActions.OnClick)?.label == editStyle })
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) {
            onAllNodes(hasText(string(Res.string.style_default)) and hasAnyAncestor(isDialog())).fetchSemanticsNodes().isNotEmpty()
        }
        // The automatic style has no style to write a swing in, so the sheet offers none.
        onNode(hasText(text(Res.string.backing_swing, "0%")) and hasAnyAncestor(isDialog())).assertDoesNotExist()
    }

    @Test
    fun `the backing played from a part on the Visual pane stops as the editor closes`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openEditor()
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        val play = hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(play).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(play)[0].performScrollTo().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.song_details_backing_stop))).fetchSemanticsNodes().isNotEmpty() }
        tap(hasContentDescription(string(Res.string.close)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
    }

    @Test
    fun `a part’s play button on the Visual pane plays the song from it and plays on into Text`() = runAppTest(
        libraryFiles = mapOf(SONG_PATH to SONG.encodeToByteArray()),
    ) {
        openEditor()
        tap((hasText(string(Res.string.backing_view_visual)) or hasContentDescription(string(Res.string.backing_view_visual))) and hasClickAction())
        val play = hasContentDescription(string(Res.string.song_details_backing_play)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(play).fetchSemanticsNodes().isNotEmpty() }
        onAllNodes(play)[0].performScrollTo().performClick()
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasContentDescription(string(Res.string.song_details_backing_stop))).fetchSemanticsNodes().isNotEmpty() }
        tap((hasText(string(Res.string.backing_view_text)) or hasContentDescription(string(Res.string.backing_view_text))) and hasClickAction())
        waitForIdle()
        assertTrue(metronome.playback.value is MetronomePlayback.Playing, "Text picked, the backing stopped.")
    }

    private fun AppTestScope.openEditor() {
        tap(hasText(TITLE) and hasClickAction())
        waitForIdle()
        tap(hasContentDescription(string(Res.string.songs_actions)))
        tap(hasText(string(Res.string.songs_edit_song)) and hasClickAction())
    }

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        const val TITLE = "Campfire editor styles test"
        const val SONG_PATH = "songs/campfire_tests-editor_styles.cho"
        val SONG = """
            {title: $TITLE}
            {artist: Campfire Tests}
            {tempo: 96}
            {time: 3/4}

            {start_of_grid: label="Verse"}
            | G . . | C . . |
            {end_of_grid}

            [G]Down by the [C]water
        """.trimIndent() + "\n"
    }
}
