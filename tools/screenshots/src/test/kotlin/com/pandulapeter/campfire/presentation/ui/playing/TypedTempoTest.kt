/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.test.pressKey
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.song_details_dock_tempo
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_decrease
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_increase
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_reset
import com.pandulapeter.campfire.presentation.ui.components.controls.STEPPER_BUTTON_LENGTH
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.openSong
import com.pandulapeter.campfire.screenshots.openTempoSheet
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.scrollIntoView
import com.pandulapeter.campfire.screenshots.tap
import org.koin.mp.KoinPlatform
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
internal class TypedTempoTest {

    @Test
    fun `a tempo typed into the stepper is the one the song plays at with no key to confirm it`() = runAppTest {
        openSongTempo()
        typeTempo("132")
        assertEquals("132", tempo())
    }

    @Test
    fun `a tempo typed a digit at a time keeps the digits a number of the range on the way has set`() = runAppTest {
        openSongTempo()
        typeTempo("3")
        typeMore("0")
        assertEquals("30", tempo())
        typeMore("0")
        assertEquals("300", tempo())
    }

    @Test
    fun `a typed number below the range sets nothing while typed and is the range’s lowest end once the typing ends`() = runAppTest {
        openSongTempo()
        typeTempo("1")
        assertEquals(FILE_TEMPO, tempo())
        tempoField().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("30", tempo())
        tempoField().assertTextEquals("30")
    }

    @Test
    fun `a tempo typed with a zero before it is written as its number once the typing ends`() = runAppTest {
        openSongTempo()
        typeTempo("099")
        tempoField().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("99", tempo())
        tempoField().assertTextEquals("99")
    }

    @Test
    fun `Escape puts back the tempo the field was focused at without closing the sheet`() = runAppTest {
        openSongTempo()
        typeTempo("99")
        assertEquals("99", tempo())
        tempoField().performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertEquals(FILE_TEMPO, tempo())
        tempoField().assertExists()
    }

    @Test
    fun `a changed tempo is reset from the icon after its value`() = runAppTest {
        openSongTempo()
        tap(hasContentDescription(string(Res.string.song_details_tempo_increase)))
        assertEquals("237", tempo())
        tap(hasContentDescription(string(Res.string.song_details_tempo_reset)) and hasClickAction())
        assertEquals(FILE_TEMPO, tempo())
    }

    @Test
    fun `the reset icon takes a press as wide as the buttons and its showing leaves the pill as long`() = runAppTest {
        openSongTempo()
        val increase = hasContentDescription(string(Res.string.song_details_tempo_increase))
        scrollIntoView(increase)
        val increaseLeftBefore = onNode(increase).getBoundsInRoot().left
        tap(increase)
        assertEquals("237", tempo())
        onNode(hasContentDescription(string(Res.string.song_details_tempo_reset)) and hasClickAction())
            .assertWidthIsAtLeast(STEPPER_BUTTON_LENGTH)
        assertEquals(increaseLeftBefore, onNode(increase).getBoundsInRoot().left)
    }

    @Test
    fun `a press outside the stepper ends typing and keeps the typed tempo`() = runAppTest {
        openSongTempo()
        typeTempo("132")
        // The sheet's title, plain text above the stepper that takes the press without acting on it.
        tap(hasText(string(Res.string.song_details_dock_tempo)))
        tempoField().assertIsNotFocused()
        assertEquals("132", tempo())
    }

    @Test
    fun `a step while typing steps from the typed tempo`() = runAppTest {
        openSongTempo()
        typeTempo("132")
        tap(hasContentDescription(string(Res.string.song_details_tempo_increase)))
        assertEquals("133", tempo())
    }

    @Test
    fun `a step back to the number typed before is shown in the field`() = runAppTest {
        openSongTempo()
        typeTempo("132")
        tap(hasContentDescription(string(Res.string.song_details_tempo_increase)))
        tempoField().assertTextEquals("133")
        tap(hasContentDescription(string(Res.string.song_details_tempo_decrease)))
        assertEquals("132", tempo())
        tempoField().assertTextEquals("132")
    }

    @Test
    fun `digits typed and taken back within a frame leave the tempo at what the field shows`() = runAppTest {
        openSongTempo()
        typeTempo("30")
        typeAtOnce("0", Key.Backspace)
        assertEquals(listOf("30", "30"), listOf(tempo(), textOfField()))
        tempoField().performTextInputSelection(TextRange(0, 2))
        typeAtOnce("565")
        assertEquals(listOf("56", "565"), listOf(tempo(), textOfField()), "The last number of the range on the way.")
    }

    @Test
    fun `Escape and Reset over a number half typed or out of the range or of this very frame put back theirs`() = runAppTest {
        openSongTempo()
        listOf("1", "999", "132").forEach { digits ->
            typeTempo("100")
            tempoField().performKeyInput { pressKey(Key.Enter) }
            tap(tempoFieldMatcher())
            typeAtOnce(digits, Key.Escape)
            assertEquals(listOf("100", "100"), listOf(tempo(), textOfField()), "Escape over $digits.")

            tap(tempoFieldMatcher())
            val reset = onNode(hasContentDescription(string(Res.string.song_details_tempo_reset)) and hasClickAction())
            val press = checkNotNull(reset.fetchSemanticsNode().config[SemanticsActions.OnClick].action)
            digits.forEach(::typeCharacter)
            runOnUiThread { press() }
            waitForIdle()
            assertEquals(listOf(FILE_TEMPO, FILE_TEMPO), listOf(tempo(), textOfField()), "Reset over $digits.")
        }
    }

    @Test
    fun `a click on the tempo selects the number so that typing replaces it`() = runAppTest {
        openSongTempo()
        scrollIntoView(tempoFieldMatcher())
        tempoField().performMouseInput {
            moveTo(center)
            press()
        }
        // Held for a while, as a hand does: the caret a click places comes with the release, frames after the focus.
        mainClock.advanceTimeBy(HELD_CLICK_MILLIS)
        tempoField().performMouseInput { release() }
        waitForIdle()
        tempoField().performTextInput("132")
        waitForIdle()
        assertEquals("132", tempo())
    }

    @Test
    fun `the sheet’s click plays at the typed tempo and its button stops it`() = runAppTest {
        openSongTempo()
        typeTempo("132")
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction() and hasAnyAncestor(isDialog()))
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.bpm == 132 }
        tap(hasContentDescription(string(Res.string.metronome_stop)) and hasClickAction() and hasAnyAncestor(isDialog()))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value !is MetronomePlayback.Playing }
        onNode(hasContentDescription(string(Res.string.metronome_start)) and hasAnyAncestor(isDialog())).assertExists()
    }

    /** Opens the song and its Tempo sheet, where the stepper is. */
    private fun AppTestScope.openSongTempo() {
        openSong()
        openTempoSheet()
    }

    private fun AppTestScope.tempoFieldMatcher() = hasSetTextAction() and hasContentDescription("BPM", substring = true)

    private fun AppTestScope.tempoField() = onNode(tempoFieldMatcher())

    /** Focuses the tempo's value with a tap, which selects the number, and types [digits] over it. */
    private fun AppTestScope.typeTempo(digits: String) {
        tap(tempoFieldMatcher())
        tempoField().performTextInput(digits)
        waitForIdle()
    }

    private fun AppTestScope.typeAtOnce(digits: String, key: Key? = null) {
        digits.forEach(::typeCharacter)
        if (key != null) pressKeyAtOnce(key)
        waitForIdle()
    }

    private fun AppTestScope.textOfField() = tempoField().fetchSemanticsNode().config[SemanticsProperties.InputText].text

    /** Types [digits] after what the focused field holds. */
    private fun AppTestScope.typeMore(digits: String) {
        tempoField().performTextInput(digits)
        waitForIdle()
    }

    /** The tempo the stepper reads, which its buttons carry as their state for a screen reader (`132 BPM`). */
    private fun AppTestScope.tempo() = onNodeWithContentDescription(string(Res.string.song_details_tempo_increase))
        .fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription).orEmpty().substringBefore(' ')
}

private const val HELD_CLICK_MILLIS = 200L

private const val TIMEOUT_MILLIS = 10_000L

/** The demo House of the Rising Sun's `{tempo}`. */
private const val FILE_TEMPO = "236"
