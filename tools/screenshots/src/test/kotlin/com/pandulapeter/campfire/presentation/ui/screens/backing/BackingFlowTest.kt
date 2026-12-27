/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.metronome.api.Metronome
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing
import com.pandulapeter.campfire.presentation.resources.backing_actions
import com.pandulapeter.campfire.presentation.resources.backing_add_track
import com.pandulapeter.campfire.presentation.resources.backing_apart_from_songs
import com.pandulapeter.campfire.presentation.resources.backing_bar
import com.pandulapeter.campfire.presentation.resources.backing_bass
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.presentation.resources.backing_count_in
import com.pandulapeter.campfire.presentation.resources.backing_count_in_bars
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.resources.backing_kick
import com.pandulapeter.campfire.presentation.resources.backing_pattern_bars
import com.pandulapeter.campfire.presentation.resources.backing_pattern_fewer_bars
import com.pandulapeter.campfire.presentation.resources.backing_pattern_more_bars
import com.pandulapeter.campfire.presentation.resources.backing_repeat_bar
import com.pandulapeter.campfire.presentation.resources.backing_step_accent
import com.pandulapeter.campfire.presentation.resources.backing_step_choice
import com.pandulapeter.campfire.presentation.resources.backing_step_hit
import com.pandulapeter.campfire.presentation.resources.backing_step_rest
import com.pandulapeter.campfire.presentation.resources.backing_step_root
import com.pandulapeter.campfire.presentation.resources.backing_step_third
import com.pandulapeter.campfire.presentation.resources.backing_style_none_for_meter
import com.pandulapeter.campfire.presentation.resources.backing_track_level
import com.pandulapeter.campfire.presentation.resources.backing_track_mute
import com.pandulapeter.campfire.presentation.resources.backing_track_muted
import com.pandulapeter.campfire.presentation.resources.backing_track_not_heard
import com.pandulapeter.campfire.presentation.resources.backing_track_numbered
import com.pandulapeter.campfire.presentation.resources.backing_track_solo
import com.pandulapeter.campfire.presentation.resources.backing_track_soloed
import com.pandulapeter.campfire.presentation.resources.backing_track_step
import com.pandulapeter.campfire.presentation.resources.backing_tracks
import com.pandulapeter.campfire.presentation.resources.instrument_guitar
import com.pandulapeter.campfire.presentation.resources.instrument_mandolin
import com.pandulapeter.campfire.presentation.resources.keyboard_shortcuts
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.metronome_volume
import com.pandulapeter.campfire.presentation.resources.setlists_move_up
import com.pandulapeter.campfire.presentation.resources.settings_features
import com.pandulapeter.campfire.presentation.resources.settings_preferences
import com.pandulapeter.campfire.presentation.resources.shortcut_backing_play
import com.pandulapeter.campfire.presentation.resources.song_editor_transpose_text_up
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_increase
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.resources.song_file_remove
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.backing.BuiltInBackingStyles
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.platform.ImpersonatedPlatform
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.SilentMetronome
import com.pandulapeter.campfire.screenshots.TestAppearance
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.hover
import com.pandulapeter.campfire.screenshots.openBacking
import com.pandulapeter.campfire.screenshots.openSettingsCategory
import com.pandulapeter.campfire.screenshots.pickerChord
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.tap
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.compose.resources.StringResource
import org.koin.mp.KoinPlatform
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * The Backing screen played: its draft reaches the engine and the step and the bar being heard light; a chord picked in
 * the chord lane reaches the playing loop from the next beat, never starting it over, and is kept in the draft through
 * a second start, and the Features switch takes the screen away. The count-in picked in the Settings is the one a
 * backing from silence asks the engine for, and is kept through a second start; the screen's Preferences button opens
 * the sheet where it is picked.
 */
@OptIn(ExperimentalTestApi::class)
internal class BackingFlowTest {

    @Test
    fun `the Backing screen plays its draft and an edit in the chord lane reaches it from the next beat`() = runAppTest {
        openBacking()
        // Boom-chuck is written in quarters, so the first beat is the grid's first step.
        val firstStep = step(string(Res.string.backing_bass), 1)
        val thirdBar = laneBar(3)
        val unlitStep = colorOf(firstStep)
        scrollToPart(Res.string.backing_chart)
        val unlitBar = colorOf(thirdBar)

        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        // The groovebox's draft goes round for as long as it plays; only a song's backing ends after its last bar.
        assertFalse((metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment!!.isPlayedOnce, "The draft was not looped.")
        metronome.beat(beatIndex = 0, accompanimentBar = 2)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { colorOf(thirdBar) != unlitBar }
        // The style and the chart are one page: scrolling between them neither stops nor restarts the loop.
        scrollToPart(Res.string.backing_style)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { colorOf(firstStep) != unlitStep }
        scrollToPart(Res.string.backing_chart)
        assertEquals(1, metronome.starts, "Scrolling started the backing over.")
        assertTrue(metronome.playback.value is MetronomePlayback.Playing, "Scrolling stopped the backing.")

        tap(laneBar(2))
        tap(pickerChord("A"))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.updatesFromNextBar.isNotEmpty() }
        assertEquals(listOf(false), metronome.updatesFromNextBar.distinct(), "An edit did not reach the engine from the next beat.")
        assertEquals(1, metronome.starts, "An edit started the backing over.")
        pressBack()
        assertEquals("A", onNode(laneBar(2)).fetchSemanticsNode().config[SemanticsProperties.StateDescription])
        // The loop kept its place: the bar heard is the third still, lit as it was.
        metronome.beat(beatIndex = 1, accompanimentBar = 2)
        waitForIdle()
        assertNotEquals(unlitBar, colorOf(thirdBar))
        waitForLibrary { storedBackingDraft()?.contains("| A . . . |") == true }

        restart()
        openBacking()
        scrollToPart(Res.string.backing_chart)
        assertEquals("A", onNode(laneBar(2)).fetchSemanticsNode().config[SemanticsProperties.StateDescription])
    }

    @Test
    fun `a melodic cell takes the strip’s value and a drum cell toggles a hit with its accent a long press away`() = runAppTest {
        openBacking()
        // The first built-in, Boom-chuck: a bass row, then a guitar row; a kick added is the third.
        val bass = step(string(Res.string.backing_bass), 1)
        val kick = step(string(Res.string.backing_kick), 1)
        fun stateOf(step: SemanticsMatcher) = onNode(step).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
        tap(hasContentDescription(string(Res.string.backing_step_choice, string(Res.string.backing_step_third), "3")) and hasClickAction())
        onNode(bass).performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(bass) == string(Res.string.backing_step_third) }

        tap(hasText(string(Res.string.backing_add_track)) and hasClickAction())
        tap(hasText(string(Res.string.backing_kick)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(kick).fetchSemanticsNodes().isNotEmpty() }
        onNode(kick).apply { performScrollTo() }.performTouchInput { click() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(kick) == string(Res.string.backing_step_hit) }
        onNode(kick).performTouchInput { longClick() }
        tap(hasText(string(Res.string.backing_step_choice, string(Res.string.backing_step_accent), "X")) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(kick) == string(Res.string.backing_step_accent) }
        waitForLibrary { storedBackingDraft()?.contains("kick") == true }
    }

    @Test
    fun `Shift F10 opens a focused drum or bass cell’s dropdown and a screen reader offers its choices as actions`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        // A desktop window's rail lists every main screen, the tools among them.
        val backing = string(Res.string.backing)
        tap((hasText(backing) or hasContentDescription(backing)) and hasClickAction())
        val kick = step(string(Res.string.backing_kick), 1)
        fun stateOf(step: SemanticsMatcher) = onNode(step).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
        tap(hasText(string(Res.string.backing_add_track)) and hasClickAction())
        tap(hasText(string(Res.string.backing_kick)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(kick).fetchSemanticsNodes().isNotEmpty() }
        onNode(kick).apply { performScrollTo() }.requestFocus()
        onNode(kick).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }
        tap(hasText(string(Res.string.backing_step_choice, string(Res.string.backing_step_accent), "X")) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(kick) == string(Res.string.backing_step_accent) }

        val rest = string(Res.string.backing_step_rest)
        val actions = onNode(kick).fetchSemanticsNode().config[SemanticsActions.CustomActions]
        runOnUiThread { actions.single { it.label == rest }.action() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(kick) == rest }

        // A melodic cell's list too, its pick that step's alone: the strip keeps the bass's root, which Enter then writes.
        val bass = { number: Int -> step(string(Res.string.backing_bass), number) }
        val third = string(Res.string.backing_step_third)
        val root = string(Res.string.backing_step_root)
        onNode(bass(1)).apply { performScrollTo() }.requestFocus()
        onNode(bass(1)).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }
        tap(hasText(string(Res.string.backing_step_choice, third, "3")) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(bass(1)) == third }
        onNode(hasContentDescription(string(Res.string.backing_step_choice, root, "R")) and isSelected()).assertExists("A pick from the list changed the strip's value.")
        onNode(bass(2)).requestFocus()
        onNode(bass(2)).performKeyInput { pressKey(Key.Enter) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(bass(2)) == root }
    }

    @Test
    fun `the pattern length stepper adds and takes a bar at a time and a run of presses is undone at once`() = runAppTest {
        openBacking()
        val bass = string(Res.string.backing_bass)
        fun barsOf(count: Int) = pluralString(Res.plurals.backing_pattern_bars, count)
        fun patternBars() = storedBackingDraft()
            ?.let(BackingDraftText::styleOf)?.tracks?.map { (it.pattern as? BackingPattern.Steps)?.bars?.size }
        val stepsPerBar = generateSequence(1) { it + 1 }.first { onAllNodes(step(bass, it + 1)).fetchSemanticsNodes().isEmpty() }
        val more = hasContentDescription(string(Res.string.backing_pattern_more_bars)) and hasClickAction()
        val fewer = hasContentDescription(string(Res.string.backing_pattern_fewer_bars)) and hasClickAction()
        onNode(more).performScrollTo()
        onNode(hasText(barsOf(1))).assertExists("The stepper does not name the length.")
        onNode(fewer).assertIsNotEnabled()
        tap(more)
        tap(more)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(step(bass, 2 * stepsPerBar + 1)).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText(barsOf(3))).assertExists("The stepper does not name the new length.")
        waitForLibrary { patternBars()?.all { it == 3 } == true }
        tap(fewer)
        waitForLibrary { patternBars()?.all { it == 2 } == true }

        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction())
        waitForLibrary { patternBars()?.all { it == 1 } == true }
        assertTrue(onAllNodes(step(bass, stepsPerBar + 1)).fetchSemanticsNodes().isEmpty(), "Undo left the second bar.")
    }

    @Test
    fun `a bar the pattern length stepper takes off comes back with the next press`() = runAppTest {
        openBacking()
        val bass = string(Res.string.backing_bass)
        fun patterns() = storedBackingDraft()?.let(BackingDraftText::styleOf)?.tracks?.map { (it.pattern as? BackingPattern.Steps)?.bars }
        val stepsPerBar = generateSequence(1) { it + 1 }.first { onAllNodes(step(bass, it + 1)).fetchSemanticsNodes().isEmpty() }
        val more = hasContentDescription(string(Res.string.backing_pattern_more_bars)) and hasClickAction()
        val fewer = hasContentDescription(string(Res.string.backing_pattern_fewer_bars)) and hasClickAction()
        onNode(more).performScrollTo()
        tap(more)
        waitForLibrary { patterns()?.all { it?.size == 2 } == true }
        val lengthened = patterns()
        // The second bar's second step made a root of its own, so that the bar is no repeat of the first.
        val edited = step(bass, stepsPerBar + 2)
        onNode(edited).apply { performScrollTo() }.requestFocus()
        onNode(edited).performKeyInput { pressKey(Key.Enter) }
        waitForLibrary { patterns() != lengthened }
        val written = patterns()

        onNode(fewer).performScrollTo()
        tap(fewer)
        waitForLibrary { patterns()?.all { it?.size == 1 } == true }
        tap(more)
        waitForLibrary { patterns()?.all { it?.size == 2 } == true }
        assertEquals(written, patterns())
    }

    @Test
    fun `the Backing screen says that its draft is apart from the songs, whose backing is made in their editor`() = runAppTest {
        openBacking()
        onNode(hasText(string(Res.string.backing_apart_from_songs))).assertExists()
    }

    @Test
    fun `with the songs off or in read only mode the Backing screen names no song’s editor`() = listOf("areSongsEnabled" to false, "isPerformanceModeEnabled" to true).forEach { (preference, value) ->
        runAppTest(extraPreferences = mapOf(preference to JsonPrimitive(value))) {
            openBacking()
            onNode(hasText(string(Res.string.backing_chart))).assertExists()
            onNode(hasText(string(Res.string.backing_apart_from_songs))).assertDoesNotExist()
        }
    }

    @Test
    fun `the Features switch takes the Backing screen away`() = runAppTest {
        openBacking()
        openSettingsCategory(string(Res.string.settings_features))
        val switch = hasText(string(Res.string.backing_tracks)) and isToggleable()
        onNode(switch).performScrollTo()
        onNode(switch).performSemanticsAction(SemanticsActions.OnClick)
        waitForLibrary { storedPreferences()["areBackingTracksEnabled"]?.jsonPrimitive?.boolean == false }
        repeat(2) { pressBack() }
        waitForIdle()
        assertFalse(CampfireDestination.Backing in runOnIdle { viewModel.navigator.backStack.toList() })
        val backing = string(Res.string.backing)
        assertTrue(onAllNodes((hasText(backing) or hasContentDescription(backing)) and hasClickAction()).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `two bars of count-in picked in the Settings reach a backing started from silence and a second start`() = runAppTest {
        openSettingsCategory(string(Res.string.backing))
        val twoBars = hasText(pluralString(Res.plurals.backing_count_in_bars, 2)) and hasClickAction()
        onNode(twoBars).performScrollTo()
        tap(twoBars)
        waitForLibrary { storedPreferences()["backingCountInBars"]?.jsonPrimitive?.int == 2 }

        openBacking()
        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        assertEquals(2, (metronome.playback.value as MetronomePlayback.Playing).pattern.accompaniment?.countInBars)

        restart()
        openSettingsCategory(string(Res.string.backing))
        onNode(twoBars).performScrollTo()
        onNode(twoBars).assertIsSelected()
    }

    @Test
    fun `the menu’s Preferences open the sheet on the count-in and the mix`() = runAppTest {
        openBacking()
        tap(hasContentDescription(string(Res.string.backing_actions)) and hasClickAction())
        tap(hasText(string(Res.string.settings_preferences)) and hasClickAction() and hasAnyAncestor(isPopup()))
        val inSheet = hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.backing_count_in)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        onNode(hasText(pluralString(Res.plurals.backing_count_in_bars, 2)) and hasClickAction() and inSheet).performScrollTo().assertExists()
    }

    @Test
    fun `a key moved at 360 dp keeps every chord of the lane in a bar that fits the row`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to longChordsDraft()),
    ) {
        openBacking()
        scrollToPart(Res.string.backing_chart)
        val up = hasContentDescription(string(Res.string.song_editor_transpose_text_up)) and hasClickAction()
        onNode(up).performScrollTo()
        repeat(3) { tap(up) }
        waitForLibrary { storedBackingDraft()?.contains("{key: C}") == false }
        waitForIdle()
        val window = onRoot().fetchSemanticsNode().boundsInRoot
        val bars = (1..3).map { number -> onNode(laneBar(number)).apply { performScrollTo() }.fetchSemanticsNode() }
        val names = bars.map { bar -> bar.config[SemanticsProperties.StateDescription].split(' ', '~').filter { it.isNotEmpty() } }
        assertEquals(listOf(3, 5, 1), names.map { it.size }, "A chord of the lane is gone: $names")
        assertTrue(names.flatten().none { "…" in it }, "A chord of the lane is ellipsized: $names")
        bars.forEach { bar -> assertTrue(bar.boundsInRoot.left >= window.left && bar.boundsInRoot.right <= window.right, "A bar overflows the row.") }
        assertEquals(1, bars.map { it.boundsInRoot.width }.distinct().size, "The bars of a section are not as wide as each other.")
    }

    @Test
    fun `a removed track’s sheet slides out showing that track`() = runAppTest {
        openBacking()
        // The first built-in's bass and guitar, and a kick added as the third row.
        tap(hasText(string(Res.string.backing_add_track)) and hasClickAction())
        tap(hasText(string(Res.string.backing_kick)) and hasClickAction())
        val kick = string(Res.string.backing_kick)
        val guitar = string(Res.string.instrument_guitar)
        val inSheet = hasAnyAncestor(isDialog())
        val mute = hasText(string(Res.string.backing_track_mute)) and isToggleable() and inSheet
        openTrackSheet(kick)
        tap(mute)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }

        openTrackSheet(guitar)
        mainClock.autoAdvance = false
        onNode(hasContentDescription(string(Res.string.song_file_remove)) and hasClickAction() and inSheet).performClick()
        repeat(2) { mainClock.advanceTimeByFrame() }
        onNode(hasText(guitar) and isSelected() and inSheet).assertExists("The sheet sliding out shows another track.")
        onNode(mute).assertIsOff()
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        val heads = onAllNodes(isTrackHead()).fetchSemanticsNodes()
        assertEquals(listOf(string(Res.string.backing_bass), kick), heads.map { it.config[SemanticsProperties.Text].joinToString() })
    }

    @Test
    fun `the last bar’s sheet slides out after its removal`() = runAppTest {
        openBacking()
        scrollToPart(Res.string.backing_chart)
        onNode(laneBar(4)).performScrollTo()
        tap(laneBar(4))
        val inSheet = hasAnyAncestor(isDialog())
        val repeatBar = hasText(string(Res.string.backing_repeat_bar)) and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(repeatBar).fetchSemanticsNodes().isNotEmpty() }
        mainClock.autoAdvance = false
        onNode(hasContentDescription(string(Res.string.song_file_remove)) and hasClickAction() and inSheet).performClick()
        mainClock.advanceTimeByFrame()
        onNode(repeatBar).assertExists("The removed bar's sheet left at once instead of sliding out.")
        mainClock.autoAdvance = true
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        assertTrue(onAllNodes(laneBar(4)).fetchSemanticsNodes().isEmpty(), "The last bar was not removed.")
    }

    @Test
    fun `M plays and stops the Backing screen’s draft`() = runAppTest(window = TestWindow.DESKTOP, platform = ImpersonatedPlatform.WINDOWS) {
        // A desktop window's rail lists every main screen, the tools among them.
        val backing = string(Res.string.backing)
        tap((hasText(backing) or hasContentDescription(backing)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        onRoot().performKeyInput { pressKey(Key.M) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        onRoot().performKeyInput { pressKey(Key.M) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Stopped }

        val play = string(Res.string.metronome_start)
        onNode(hasContentDescription(play) and hasClickAction()).hover()
        val tooltip = hasText(play, substring = true) and hasText(keys(KeyShortcut.METRONOME), substring = true)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(tooltip).fetchSemanticsNodes().isNotEmpty() }

        // The keyboard shortcuts sheet lists the screen's own group, M named for the backing rather than the click.
        // The tooltip's popup is a root of its own, so the keys go to the window's.
        onAllNodes(isRoot())[0].performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Slash) } }
        val inSheet = hasAnyAncestor(isDialog())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(string(Res.string.keyboard_shortcuts)) and inSheet).fetchSemanticsNodes().isNotEmpty() }
        // A song's Space plays its backing too, so the line is found under the screen's own heading, not the first one.
        val heading = hasText(backing) and isHeading()
        onAllNodes(hasScrollToNodeAction() and inSheet)[0].performScrollToNode(heading)
        onAllNodes(heading and inSheet)[0].assertExists()
        onAllNodes(hasText(string(Res.string.shortcut_backing_play), substring = true) and inSheet)[0].assertExists()
    }

    @Test
    fun `a step back stops the Backing screen’s draft and only the next one leaves the screen`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        val backing = string(Res.string.backing)
        tap((hasText(backing) or hasContentDescription(backing)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        onRoot().performKeyInput { pressKey(Key.M) }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        val play = hasContentDescription(string(Res.string.metronome_start)) and hasClickAction()
        val stop = hasContentDescription(string(Res.string.metronome_stop)) and hasClickAction()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stop).fetchSemanticsNodes().isNotEmpty() }
        // A gesture dragged, which the screen claims: the back stack's own handler would preview the screen leaving. The
        // button already offers play, and stop again once the gesture is called off.
        startBackGesture()
        dragBackGesture(0.5f)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(play).fetchSemanticsNodes().isNotEmpty() }
        cancelBackGesture()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(stop).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(metronome.playback.value is MetronomePlayback.Playing, "A gesture called off stopped the backing.")
        swipeBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { metronome.playback.value is MetronomePlayback.Stopped }
        assertEquals(CampfireDestination.Backing, viewModel.navigator.backStack.last(), "The step back that stopped the backing left the screen too.")
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { viewModel.navigator.backStack.lastOrNull().let { it != null && it != CampfireDestination.Backing } }
    }

    @Test
    fun `a style picked over an edited one is undone with its tracks and the picker marks the built-in only while it is unchanged`() = runAppTest(
        window = TestWindow.DESKTOP,
        platform = ImpersonatedPlatform.WINDOWS,
    ) {
        val backing = string(Res.string.backing)
        tap((hasText(backing) or hasContentDescription(backing)) and hasClickAction())
        val inSheet = hasAnyAncestor(isDialog())
        tap(stylePill(BOOM_CHUCK))
        onNode(hasText(BOOM_CHUCK) and isSelected() and inSheet).assertExists("The built-in played unchanged is not marked.")
        tap(hasText(BOOM_CHUCK) and hasClickAction() and inSheet)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }

        val bass = step(string(Res.string.backing_bass), 1)
        val third = string(Res.string.backing_step_third)
        fun stateOfFirstRow() = onNode(bass).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
        // No long press on a desktop: the cell's list opens on Shift + F10.
        onNode(bass).apply { performScrollTo() }.requestFocus()
        onNode(bass).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }
        tap(hasText(string(Res.string.backing_step_choice, third, "3")) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOfFirstRow() == third }
        tap(stylePill(BOOM_CHUCK))
        assertTrue(onAllNodes(hasText(BOOM_CHUCK) and isSelected() and inSheet).fetchSemanticsNodes().isEmpty(), "An edited style is marked as the built-in.")
        tap(hasText(FOLK) and hasClickAction() and inSheet)
        // The edited style is discarded only once that is confirmed.
        val discard = hasText(string(Res.string.song_editor_discard)) and hasClickAction() and inSheet
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(discard).fetchSemanticsNodes().isNotEmpty() }
        tap(discard)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { storedStyleName() == FOLK && onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }

        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { storedStyleName() == BOOM_CHUCK && stateOfFirstRow() == third }
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { withKeyDown(Key.ShiftLeft) { pressKey(Key.Z) } } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { storedStyleName() == FOLK }
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { storedStyleName() == BOOM_CHUCK && stateOfFirstRow() == third }
    }

    @Test
    fun `Ctrl Z in the typed tempo leaves the draft alone`() = runAppTest(window = TestWindow.DESKTOP, platform = ImpersonatedPlatform.WINDOWS) {
        val backing = string(Res.string.backing)
        tap((hasText(backing) or hasContentDescription(backing)) and hasClickAction())
        val bass = step(string(Res.string.backing_bass), 1)
        val third = string(Res.string.backing_step_third)
        fun stateOfFirstRow() = onNode(bass).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
        // No long press on a desktop: the cell's list opens on Shift + F10.
        onNode(bass).apply { performScrollTo() }.requestFocus()
        onNode(bass).performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }
        tap(hasText(string(Res.string.backing_step_choice, third, "3")) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOfFirstRow() == third }

        val tempoField = hasSetTextAction() and hasContentDescription("BPM", substring = true)
        tap(tempoField)
        onNode(tempoField).performTextInput("90")
        waitForLibrary { storedBackingDraft()?.contains("{tempo: 90}") == true }
        // Twice, and judged by the step edited before the typing: the field's own undo, which the key is on every host but
        // a Mac, may take back the typed tempo, but only the draft's undo could reach the step behind it.
        repeat(2) {
            onNode(tempoField).performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.Z) } }
            waitForIdle()
        }
        assertEquals(third, stateOfFirstRow(), "Ctrl Z in the typed tempo undid the draft.")
    }

    @Test
    fun `the tempo’s steps beside the key set the draft’s tempo and are undone as one`() = runAppTest {
        openBacking()
        val increase = hasContentDescription(string(Res.string.song_details_tempo_increase)) and hasClickAction()
        onNode(increase).performScrollTo()
        repeat(3) { tap(increase) }
        waitForLibrary { storedBackingDraft()?.contains("{tempo: 123}") == true }
        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction())
        waitForLibrary { storedBackingDraft()?.contains("{tempo: 120}") == true }
    }

    @Test
    fun `the style picker says no built-in fits in two four`() = runAppTest {
        openBacking()
        val inSheet = hasAnyAncestor(isDialog())
        val noneFits = hasText(string(Res.string.backing_style_none_for_meter, "2/4")) and inSheet
        tap(hasText("4/4") and hasClickAction())
        tap(hasText("2/4") and hasClickAction() and inSheet)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        tap(stylePill(BOOM_CHUCK))
        onNode(noneFits).assertExists()
        assertTrue(onAllNodes(hasText(FOLK) and inSheet).fetchSemanticsNodes().isEmpty(), "A built-in of another meter is listed.")
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }

        tap(hasText("2/4") and hasClickAction())
        tap(hasText("4/4") and hasClickAction() and inSheet)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        tap(stylePill(BOOM_CHUCK))
        onNode(hasText(FOLK) and inSheet).assertExists()
        assertTrue(onAllNodes(hasText(string(Res.string.backing_style_none_for_meter, "4/4"))).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun `a locked track as the last row leaves the rows scrolling sideways`() = runAppTest(
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to lockedLastDraft()),
    ) {
        openBacking()
        val firstStep = onAllNodes(isStep(1))[0]
        val leftBefore = firstStep.getBoundsInRoot().left
        firstStep.performTouchInput { swipeLeft() }
        waitForIdle()
        assertTrue(firstStep.getBoundsInRoot().left < leftBefore, "The rows did not scroll sideways.")
    }

    /** A draft whose style is a kick of two bars of eight steps, then a strummed guitar, which the grid cannot edit. */
    private fun lockedLastDraft() = draftOf(
        "{x_campfire_start_of_style: label=\"Locked last\" time=\"4/4\"}\n" +
            "{x_campfire_track: kick: x . . . x . . . | x . x . x . . .}\n{x_campfire_track: guitar: strum}",
    )

    /** A draft whose style is a bass of two bars of eight steps, wider than a phone's grid. */
    private fun twoBarBassDraft() = draftOf(
        "{x_campfire_start_of_style: label=\"Two bars\" time=\"4/4\"}\n{x_campfire_track: bass: R . . . 5 . . . | R . 3 . 5 . . .}",
    )

    private fun draftOf(styles: String) =
        BackingDraftText.withStyle(BackingDraftText.of(bpm = 120, style = null), ChordProBacking.stylesIn(styles).single())

    @Test
    fun `time runs from the left on the Backing screen in Hebrew`() = runAppTest(
        appearance = TestAppearance(language = AppLanguage.HEBREW),
        // Longer than a bar of eight, which fits whole beside the heads, so that the rows scroll sideways.
        preferenceFiles = mapOf(BACKING_DRAFT_FILE to twoBarBassDraft()),
    ) {
        openBacking()
        fun step(number: Int) = onAllNodes(isStep(number))[0]
        val head = onAllNodes(isTrackHead())[0].getBoundsInRoot()
        val first = step(1).getBoundsInRoot()
        assertTrue(head.right <= first.left, "A head is not left of its steps.")
        assertTrue(first.right <= step(2).getBoundsInRoot().left, "Step 1 is not left of step 2.")
        scrollToPart(Res.string.backing_chart)
        assertTrue(onNode(laneBar(1)).getBoundsInRoot().right <= onNode(laneBar(2)).getBoundsInRoot().left, "Bar 1 is not left of bar 2.")
        scrollToPart(Res.string.backing_style)

        step(1).performTouchInput { swipeLeft() }
        waitForIdle()
        assertTrue(step(1).getBoundsInRoot().left < first.left, "The rows did not scroll forward from bar 1.")

        step(2).performTouchInput { longClick() }
        val third = string(Res.string.backing_step_choice, string(Res.string.backing_step_third), "3")
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(hasText(third)).fetchSemanticsNodes().isNotEmpty() }
        // The choice's radio button leads it, on its right in Hebrew, so its words end short of the item's right edge.
        val item = onNode(hasText(third) and hasClickAction()).getBoundsInRoot()
        val words = onNode(hasText(third) and !hasClickAction(), useUnmergedTree = true).getBoundsInRoot()
        assertTrue(words.right < item.right - 24.dp, "The step's dropdown is not laid out from the right.")
    }

    @Test
    fun `two guitars read apart at large text`() = runAppTest(appearance = TestAppearance(textScale = 2f)) {
        openBacking()
        val guitar = string(Res.string.instrument_guitar)
        tap(hasText(string(Res.string.backing_add_track)) and hasClickAction())
        // At twice the text size the menu's entries may lie past the window's edge, where a touch lands on nothing.
        onNode(hasText(guitar) and hasClickAction() and hasAnyAncestor(isPopup())).performSemanticsAction(SemanticsActions.OnClick)
        val second = trackHead(string(Res.string.backing_track_numbered, guitar, 2))
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(second).fetchSemanticsNodes().isNotEmpty() }
        onNode(trackHead(guitar)).assertExists()
        val head = onNode(second).getBoundsInRoot()
        val words = onNode(hasText(string(Res.string.backing_track_numbered, guitar, 2)) and !hasClickAction(), useUnmergedTree = true).getBoundsInRoot()
        assertTrue(head.height >= words.height, "The head cuts its name at a large text size.")
    }

    @Test
    fun `a muted track moved up keeps its mute, and so does the move undone`() = runAppTest {
        openBacking()
        val bass = string(Res.string.backing_bass)
        val guitar = string(Res.string.instrument_guitar)
        val muted = string(Res.string.backing_track_muted)
        val inSheet = hasAnyAncestor(isDialog())
        fun stateOf(head: String) = onNode(trackHead(head)).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
        fun heads() = onAllNodes(isTrackHead()).fetchSemanticsNodes().map { it.config[SemanticsProperties.Text].joinToString() }
        openTrackSheet(guitar)
        tap(hasText(string(Res.string.backing_track_mute)) and isToggleable() and inSheet)
        tap(hasText(string(Res.string.setlists_move_up)) and hasClickAction() and inSheet)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() && heads() == listOf(guitar, bass) }
        assertEquals(muted, stateOf(guitar))
        assertEquals(null, stateOf(bass))

        tap(hasContentDescription(string(Res.string.song_editor_undo)) and hasClickAction())
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { heads() == listOf(bass, guitar) }
        assertEquals(muted, stateOf(guitar), "The mute stayed in the moved track's place.")
        assertEquals(null, stateOf(bass))
    }

    @Test
    fun `a muted track’s head says so, a track left out of a solo says it is not heard, and another instrument renames a row`() = runAppTest {
        openBacking()
        val bass = string(Res.string.backing_bass)
        val guitar = string(Res.string.instrument_guitar)
        val inSheet = hasAnyAncestor(isDialog())
        fun stateOf(head: String) = onNode(trackHead(head)).fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
        assertEquals(null, stateOf(bass))
        openTrackSheet(bass)
        onNode(hasText(string(Res.string.metronome_volume)) and isHeading() and inSheet).assertExists("The sheet has no Volume section.")
        onNode(hasContentDescription(string(Res.string.backing_track_level)) and inSheet).assertExists("The level slider is not named.")
        tap(hasText(string(Res.string.backing_track_mute)) and isToggleable() and inSheet)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(bass) == string(Res.string.backing_track_muted) }

        openTrackSheet(bass)
        tap(hasText(string(Res.string.backing_track_mute)) and isToggleable() and inSheet)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(inSheet).fetchSemanticsNodes().isEmpty() }
        openTrackSheet(guitar)
        tap(hasText(string(Res.string.backing_track_solo)) and isToggleable() and inSheet)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { stateOf(bass) == string(Res.string.backing_track_not_heard) }
        assertEquals(string(Res.string.backing_track_soloed), stateOf(guitar))

        // Another instrument picked in a track's sheet is that row's from then on, its head named for it.
        val mandolin = string(Res.string.instrument_mandolin)
        openTrackSheet(guitar)
        val mandolinChip = hasText(mandolin) and hasClickAction() and inSheet
        onNode(mandolinChip).performScrollTo()
        tap(mandolinChip)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(trackHead(mandolin)).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(onAllNodes(trackHead(guitar)).fetchSemanticsNodes().isEmpty(), "The guitar row kept its name.")
        waitForLibrary { storedBackingDraft()?.contains("mandolin") == true }
    }

    @Test
    fun `a track’s level is kept with the draft over a restart and its mute is not`() = runAppTest {
        openBacking()
        val bass = string(Res.string.backing_bass)
        val inSheet = hasAnyAncestor(isDialog())
        val slider = hasContentDescription(string(Res.string.backing_track_level)) and inSheet
        val mute = hasText(string(Res.string.backing_track_mute)) and isToggleable() and inSheet
        fun level() = onNode(slider).fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
        openTrackSheet(bass)
        val full = level()
        onNode(slider).performSemanticsAction(SemanticsActions.SetProgress) { setProgress -> assertTrue(setProgress(full / 2)) }
        tap(mute)
        val lowered = level()
        assertNotEquals(full, lowered)
        waitForLibrary { File(dataDirectory, "preferences/backing-draft-origin.json").let { it.exists() && it.readText().contains("trackVolumes") } }

        restart()
        openBacking()
        openTrackSheet(bass)
        assertEquals(lowered, level())
        onNode(mute).assertIsOff()
    }

    @Test
    fun `a muted track’s steps are faded and not lit as the backing plays until it is heard again`() = runAppTest {
        openBacking()
        val bass = string(Res.string.backing_bass)
        val mute = hasText(string(Res.string.backing_track_mute)) and isToggleable() and hasAnyAncestor(isDialog())
        val bassStep = step(bass, 1)
        val guitarStep = step(string(Res.string.instrument_guitar), 1)
        val heardStep = colorOf(bassStep)
        val unlitGuitarStep = colorOf(guitarStep)
        openTrackSheet(bass)
        tap(mute)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        waitForIdle()
        val mutedStep = colorOf(bassStep)
        assertNotEquals(heardStep, mutedStep, "The muted track's steps look as if they were heard.")
        assertEquals(unlitGuitarStep, colorOf(guitarStep), "Muting a track faded another.")

        tap(hasContentDescription(string(Res.string.metronome_start)) and hasClickAction())
        val metronome = KoinPlatform.getKoin().get<Metronome>() as SilentMetronome
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { (metronome.playback.value as? MetronomePlayback.Playing)?.pattern?.accompaniment != null }
        metronome.beat(beatIndex = 0, accompanimentBar = 0)
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { colorOf(guitarStep) != unlitGuitarStep }
        assertEquals(mutedStep, colorOf(bassStep), "The playhead lit a track that is not heard.")

        openTrackSheet(bass)
        tap(mute)
        pressBack()
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { onAllNodes(isDialog()).fetchSemanticsNodes().isEmpty() }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { colorOf(bassStep) == colorOf(guitarStep) }
    }

    /** The name of the style the stored draft plays, once its write has reached the preferences. */
    private fun AppTestScope.storedStyleName() =
        storedBackingDraft()?.let(BackingDraftText::styleOf)?.name

    /** A draft in C whose bars hold long names, parts, and halves, which a few semitones up lengthen further. */
    private fun longChordsDraft(): String {
        val text = "{key: C}\n{tempo: 120}\n{time: 4/4}\n\n{start_of_grid}\n" +
            "| Cm7~Fsus4 . Ebmaj7 . | Bbdim7~Ebm7b5 . Gm7~Csus2 F7 | C . . . |\n{end_of_grid}\n"
        val style = runBlocking { BuiltInBackingStyles.read(BuiltInBackingStyles.ids.first()) }
        return BackingDraftText.withStyle(text, checkNotNull(style))
    }

    /** The cell of step [number] on the row of the track named [track]. */
    private fun AppTestScope.step(track: String, number: Int) =
        hasContentDescription(text(Res.string.backing_track_step, track, number.toString())) and hasClickAction()

    /** The cells of step [number], one a row, whichever track each is on. */
    private fun AppTestScope.isStep(number: Int): SemanticsMatcher {
        val (prefix, suffix) = text(Res.string.backing_track_step, "\u0000", number.toString()).split('\u0000')
        return SemanticsMatcher("step $number") { node ->
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().any { it.startsWith(prefix) && it.endsWith(suffix) }
        } and hasClickAction()
    }

    /** The style pill, named [style] (with the `*` it carries once edited), never the picker's row of that name over it. */
    private fun stylePill(style: String) = hasText(style, substring = true) and hasClickAction() and !hasAnyAncestor(isDialog())

    /** Scrolls the Backing screen's page to its part named [name], the style (headed by its name too) or the chart. */
    private fun AppTestScope.scrollToPart(name: StringResource) {
        // Not the pill under the Chart heading, which names the chart too (in Hebrew in the heading's own form).
        onNode(hasText(string(name), substring = true) and !hasClickAction()).performScrollTo()
        waitForIdle()
    }

    private fun AppTestScope.laneBar(number: Int) = hasContentDescription(string(Res.string.backing_bar, number)) and hasClickAction()

    /** The color [matcher]'s first node is filled with, read off its top edge, clear of its text and rounded corners. */
    private fun AppTestScope.colorOf(matcher: SemanticsMatcher): Color {
        val node = onAllNodes(matcher)[0]
        node.performScrollTo()
        val pixels = node.captureToImage().toPixelMap()
        return pixels[pixels.width / 2, 5]
    }
}

private const val TIMEOUT_MILLIS = 10_000L

/** The first built-in of 4/4, the draft's starting style: a bass row, then a guitar row. */
private const val BOOM_CHUCK = "Boom-chuck"

/** A built-in of 4/4 whose first row is a guitar. */
private const val FOLK = "Folk"
