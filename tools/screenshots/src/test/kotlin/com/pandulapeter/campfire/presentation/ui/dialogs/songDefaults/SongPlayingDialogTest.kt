/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.songDefaults

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.save
import com.pandulapeter.campfire.presentation.resources.song_details_capo_decrease
import com.pandulapeter.campfire.presentation.resources.song_details_capo_increase
import com.pandulapeter.campfire.presentation.resources.song_details_capo_reset
import com.pandulapeter.campfire.presentation.resources.song_details_playing_edit
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_decrease
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_increase
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_reset
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.HOUSE_OF_THE_RISING_SUN
import com.pandulapeter.campfire.screenshots.demoSongText
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.openAboutTheSongTile
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Song defaults sheet, its steppers' place and what they make of a file whose capo and tempo are far past what anything plays. */
@OptIn(ExperimentalTestApi::class)
internal class SongPlayingDialogTest {

    @Test
    fun `a tempo typed past its range and saved by the keyboard is the nearest end and not the digits typed on the way`() = runHostileSongTest {
        tap(tempoField())
        onNode(tempoField()).performTextInput("45")
        waitForIdle()
        onNode(tempoField()).performTextInput("0")
        onNode(tempoField()).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.S) } }
        waitForLibrary { metadata().tempo == "300" }
        assertEquals(Int.MAX_VALUE, metadata().capo)
    }

    @Test
    fun `a tempo typed under its range is saved by the first Save of the keyboard where it is the sheet’s only change`() = runSongWithoutTempoTest {
        tap(tempoField())
        onNode(tempoField()).performTextInput("25")
        onNode(saveButton()).assertIsNotEnabled()
        onNode(tempoField()).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.S) } }
        waitForLibrary { metadata().tempo == "30" }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(tempoField()).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `text pasted into the tempo leaves only its digits and never a directive`() = runHostileSongTest {
        tap(tempoField())
        onNode(tempoField()).performTextInput("}\n{title: 96" + "}".repeat(10_000))
        tap(saveButton())
        waitForLibrary { metadata().tempo == "96" }
        assertEquals(ChordProParser.parse(HOSTILE_SONG).metadata.title, metadata().title)
    }

    @Test
    fun `a capo past its range steps down from the last fret`() = runHostileSongTest {
        tap(control(Res.string.song_details_capo_decrease))
        tap(saveButton())
        waitForLibrary { metadata().capo == 11 }
    }

    @Test
    fun `only a value changed in the sheet can be reset and goes back to the file’s`() = runHostileSongTest {
        onNode(control(Res.string.song_details_tempo_reset)).assertDoesNotExist()
        onNode(capoReset()).assertIsNotEnabled()
        onNode(saveButton()).assertIsNotEnabled()
        tap(control(Res.string.song_details_tempo_decrease))
        tap(control(Res.string.song_details_capo_decrease))
        onNode(saveButton()).assertIsEnabled()
        tap(control(Res.string.song_details_tempo_reset))
        onNode(capoReset()).assertIsEnabled()
        tap(capoReset())
        onNode(saveButton()).assertIsNotEnabled()
        onNode(control(Res.string.song_details_tempo_reset)).assertDoesNotExist()
    }

    @Test
    fun `the capo and the tempo stand side by side on the smallest phone`() = runAppTest {
        openAboutTheSongTile(Res.string.song_details_playing_edit)
        val tops = listOf(Res.string.song_details_capo_increase, Res.string.song_details_tempo_increase).map {
            onNode(control(it)).fetchSemanticsNode().boundsInRoot.top
        }
        assertEquals(tops.first(), tops.last())
    }

    private fun runHostileSongTest(test: suspend AppTestScope.() -> Unit) = runSongTest(HOSTILE_SONG, test)

    private fun runSongWithoutTempoTest(test: suspend AppTestScope.() -> Unit) = runSongTest(SONG_WITHOUT_TEMPO, test)

    private fun runSongTest(song: String, test: suspend AppTestScope.() -> Unit) = runAppTest(
        platform = ImpersonatedPlatform.WINDOWS,
        libraryFiles = mapOf("songs/$HOUSE_OF_THE_RISING_SUN" to song.encodeToByteArray()),
    ) {
        openAboutTheSongTile(Res.string.song_details_playing_edit)
        test()
    }

    private fun AppTestScope.control(description: StringResource) = hasContentDescription(string(description)) and hasAnyAncestor(isDialog())

    /** The capo is not typed into, so a press on its value resets it. */
    private fun AppTestScope.capoReset() = hasClickLabel(string(Res.string.song_details_capo_reset)) and hasAnyAncestor(isDialog())

    private fun tempoField() =
        hasSetTextAction() and hasContentDescription(" BPM", substring = true) and hasAnyAncestor(isDialog())

    private fun AppTestScope.saveButton() = hasText(string(Res.string.save)) and hasClickAction() and hasAnyAncestor(isDialog())

    private fun AppTestScope.metadata() = ChordProParser.parse(songsFolder.resolve(HOUSE_OF_THE_RISING_SUN).readText()).metadata

    private companion object {
        const val TIMEOUT_MILLIS = 10_000L
        val SONG_WITHOUT_TEMPO = demoSongText(HOUSE_OF_THE_RISING_SUN).lines().filterNot { it.startsWith("{tempo") }.joinToString("\n")
        val HOSTILE_SONG = demoSongText(HOUSE_OF_THE_RISING_SUN).lines()
            .filterNot { it.startsWith("{capo") || it.startsWith("{tempo") }
            .joinToString(separator = "\n", prefix = "{capo: ${Int.MAX_VALUE}}\n{tempo: 99999999999999999999}\n")
    }
}
