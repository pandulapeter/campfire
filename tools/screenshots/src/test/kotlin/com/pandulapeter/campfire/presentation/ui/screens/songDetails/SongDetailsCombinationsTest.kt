/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.onRoot
import com.pandulapeter.campfire.data.model.preferences.UserPreferences.Instrument
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.allStringResources
import com.pandulapeter.campfire.presentation.resources.instrument_choose
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.settings_preferences
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play_from_start
import com.pandulapeter.campfire.presentation.resources.song_details_capo_reset
import com.pandulapeter.campfire.presentation.resources.song_details_song_info
import com.pandulapeter.campfire.presentation.resources.song_details_tempo_reset
import com.pandulapeter.campfire.presentation.resources.song_details_transpose_reset
import com.pandulapeter.campfire.presentation.resources.songs_actions
import com.pandulapeter.campfire.presentation.resources.songs_choose_setlists
import com.pandulapeter.campfire.presentation.resources.songs_edit_song
import com.pandulapeter.campfire.presentation.resources.tuner
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.screenshots.AppTestScope
import com.pandulapeter.campfire.screenshots.CrashRecorder
import com.pandulapeter.campfire.screenshots.TestWindow
import com.pandulapeter.campfire.screenshots.checkCombinations
import com.pandulapeter.campfire.screenshots.cutTexts
import com.pandulapeter.campfire.screenshots.hasClickLabel
import com.pandulapeter.campfire.screenshots.label
import com.pandulapeter.campfire.screenshots.leaves
import com.pandulapeter.campfire.screenshots.misplaced
import com.pandulapeter.campfire.screenshots.opensPlayingSheet
import com.pandulapeter.campfire.screenshots.openTempoSheet
import com.pandulapeter.campfire.screenshots.opensTempoSheet
import com.pandulapeter.campfire.screenshots.runAppTest
import com.pandulapeter.campfire.screenshots.show
import com.pandulapeter.campfire.screenshots.tap
import org.jetbrains.compose.resources.StringResource
import kotlin.math.abs
import kotlin.test.Test

/**
 * Song details under every pair of its settings ([songDetailsSettings]): whatever somebody has switched on and off, no
 * control is drawn over another or out of the window, every line is read with the pedal alone, every feature left on is
 * reached once, an override is seen and can be undone, and a switch flipped over the open song ends in the very screen
 * the song opens as. It asks what must hold of any of them, and says nothing of how one looks.
 */
@OptIn(ExperimentalTestApi::class)
internal class SongDetailsCombinationsTest {

    @Test
    fun `every pair of settings keeps the song and its controls whole and within reach on a phone`() = checkIn(TestWindow.PHONE)

    @Test
    fun `every pair of settings keeps the song and its controls whole and within reach on a phone on its side`() = checkIn(TestWindow.PHONE_ON_ITS_SIDE)

    @Test
    fun `every pair of settings keeps the song and its controls whole and within reach on a tablet`() = checkIn(TestWindow.TABLET)

    @Test
    fun `every pair of settings keeps the song and its controls whole and within reach on a desktop`() = checkIn(TestWindow.DESKTOP)

    private fun checkIn(window: TestWindow) = CrashRecorder().use { crashes ->
        runAppTest(window = window, libraryFiles = combinedLibrary()) {
            val start = SongScreen(checkNotNull(viewModel.preferencesController.userPreferences.value))
            checkCombinations(songDetailsSettings, start, crashes, songDetailsCombinations(), isShownHere = { it.window === window }) { screen, before ->
                show(screen)
                open(screen)
                val opened = settledLook()
                val problems = misplacedControls() + missing(screen) + unreadWithPedal()
                close()
                problems + changesWhenSwitched(screen, before, opened)
            }
        }
    }

    private fun AppTestScope.show(screen: SongScreen) = show(screen.storedPreferences(), screen.textScale)

    private fun AppTestScope.open(screen: SongScreen) {
        val setlist = screen.setlistFileName()
        val songs = if (setlist == null) listOf(screen.song) else CombinedSong.entries
        runOnIdle {
            viewModel.navigator.updateBackStack {
                add(CampfireDestination.SongDetails(songs.map { it.fileName }, setlistFileName = setlist, initialIndex = songs.indexOf(screen.song)))
            }
        }
        waitUntil(timeoutMillis = TIMEOUT_MILLIS) { songScroll() != null }
    }

    private fun AppTestScope.close() {
        runOnIdle { viewModel.navigator.updateBackStack { removeAll { it is CampfireDestination.SongDetails } } }
        waitForIdle()
    }

    /**
     * How [screen] is not as it [opened] once the song is opened under the preferences of the combination [before] and
     * they are switched to its own over it.
     */
    private fun AppTestScope.changesWhenSwitched(screen: SongScreen, before: SongScreen, opened: List<Piece>): List<String> {
        show(screen.copy(preferences = before.preferences))
        open(screen)
        val _ = settledLook()
        show(screen)
        val switched = lookOnce(TIMEOUT_MILLIS) { it.without(opened).isEmpty() && opened.without(it).isEmpty() }
        close()
        return switched.without(opened).map { "$it is there once switched to and not once opened with." } +
            opened.without(switched).map { "$it is there once opened with and not once switched to." }
    }

    /** What is on screen and where, once the app's own threads have handed it all they had. */
    private fun AppTestScope.settledLook(): List<Piece> {
        var last = emptyList<Piece>()
        var since = 0L
        return lookOnce(TIMEOUT_MILLIS) { now ->
            if (now != last) since = System.nanoTime()
            last = now
            System.nanoTime() - since > QUIET_NANOS
        }
    }

    /** What is on screen once it [isAwaited], or at the end of [timeoutMillis] if it never is. */
    private fun AppTestScope.lookOnce(timeoutMillis: Long, isAwaited: (List<Piece>) -> Boolean): List<Piece> {
        var now = emptyList<Piece>()
        try {
            waitUntil(timeoutMillis = timeoutMillis) {
                waitForIdle()
                now = onRoot(useUnmergedTree = true).fetchSemanticsNode().leaves().map { Piece("\"${it.label()}\"", it.boundsInRoot) }
                isAwaited(now)
            }
        } catch (_: ComposeTimeoutException) {
            println("The screen never came to what was awaited.")
        }
        return now
    }

    private fun AppTestScope.controls(): List<SemanticsNode> {
        val song = songScroll()?.id
        return onRoot(useUnmergedTree = true).fetchSemanticsNode().leaves { it.id == song }
    }

    private fun AppTestScope.misplacedControls(): List<String> {
        val controls = controls()
        return misplaced(controls, windowSize) + cutTexts(controls)
    }

    /** What [screen] promises a reader that is not there, or is there against its switches. */
    private fun AppTestScope.missing(screen: SongScreen): List<String> {
        val preferences = screen.preferences
        val isReadOnly = preferences.isPerformanceModeEnabled || screen.source == SongSource.ARCHIVED_SETLIST
        val hasClick = preferences.isMetronomeEnabled && preferences.isDockMetronomeEnabled
        val isTunerInDock = preferences.isTunerEnabled && preferences.isDockTunerEnabled && preferences.areChordsEnabled
        // A capo the band plays with raises the pitch for a pianist too, unless it keeps the key.
        val isCapoShown = preferences.instrument != Instrument.KEYBOARD || !preferences.capoKeepsKey
        val problems = mutableListOf<String>()
        fun expect(what: String, count: Int, vararg matchers: SemanticsMatcher) {
            val found = matchers.sumOf { onAllNodes(it).fetchSemanticsNodes().size }
            if (found != count) problems += "$what is there $found times rather than $count."
        }
        // A singer who hides the chords still agrees a key for a gig.
        val isKeyShown = preferences.areChordsEnabled || screen.setlistFileName() != null
        expect("The key chip's way to the Playing sheet", count(isKeyShown && !isReadOnly), opensPlayingSheet())
        expect("The click", count(hasClick), described(Res.string.metronome_start))
        expect("The backing", count(preferences.areBackingTracksEnabled && screen.song.hasBacking), described(Res.string.song_details_backing_play_from_start))
        expect("The instrument", count(preferences.areChordsEnabled && (preferences.areChordDiagramsEnabled || isTunerInDock)), hasClickLabel(string(Res.string.instrument_choose)))
        val tunersInDock = onAllNodes(described(Res.string.tuner)).fetchSemanticsNodes().size
        val tempoChips = onAllNodes(opensTempoSheet()).fetchSemanticsNodes().size
        val setlistStars = onAllNodes(described(Res.string.songs_choose_setlists)).fetchSemanticsNodes().size

        tap(described(Res.string.songs_actions))
        expect("The tuner", count(preferences.isTunerEnabled) - tunersInDock, named(Res.string.tuner))
        expect("Choose setlists", count(screen.source.areSetlistsEnabled && !isReadOnly) - setlistStars, named(Res.string.songs_choose_setlists))
        expect("Preferences", 1, named(Res.string.settings_preferences))
        expect("About the song", count(!isReadOnly || screen.song.hasInfo), named(Res.string.song_details_song_info))
        expect("Edit song file", count(!preferences.isPerformanceModeEnabled), named(Res.string.songs_edit_song))
        if (preferences.isTunerEnabled) {
            if (tunersInDock > 0) {
                pressBack()
                tap(described(Res.string.tuner))
            } else {
                tap(named(Res.string.tuner))
            }
            waitForIdle()
            // Whichever of the dock and the sheet has it: a tuner never listens for an instrument there is no way to change.
            expect("The way to change the instrument the open tuner listens for", 1, hasClickLabel(string(Res.string.instrument_choose)) and isEnabled())
        }
        pressBack()

        val scaleChips = scaleChips()
        if (scaleChips.isNotEmpty()) {
            tap(SemanticsMatcher("is the first scale chip") { it.id == scaleChips.first().id })
            expect("The way to change the instrument the open scale is drawn on", 1, hasClickLabel(string(Res.string.instrument_choose)) and isEnabled())
            pressBack()
        } else if (preferences.areChordsEnabled && preferences.areScalesEnabled && preferences.areScaleSuggestionsEnabled && screen.song == CombinedSong.CHORDS_AND_TABS) {
            problems += "No scale is suggested."
        }

        if (isKeyShown && !isReadOnly) {
            tap(opensPlayingSheet())
            expect("The way to undo the transposition", count(screen.overrides.transposition != 0 && screen.song.canTranspose), undoes(Res.string.song_details_transpose_reset))
            expect("The way to undo the capo", count(screen.overrides.capo != null && isCapoShown && preferences.areChordsEnabled), undoes(Res.string.song_details_capo_reset))
            pressBack()
        }
        if (tempoChips > 0) {
            openTempoSheet()
            // Beside a number that is typed into, so a button of its own.
            expect("The way to undo the tempo", count(screen.overrides.tempo != null), described(Res.string.song_details_tempo_reset) and isEnabled())
            pressBack()
        }
        return problems
    }

    /** The chips naming a scale, whichever the language. */
    private fun AppTestScope.scaleChips(): List<SemanticsNode> {
        // The shortest ("In") are in other words too, and no song here suggests them.
        val names = scaleNames.map { string(it) }.filter { it.length > 3 }
        return onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { node ->
            node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { text -> names.any { it in text.text } }
        }
    }

    private fun count(isThere: Boolean) = if (isThere) 1 else 0

    private fun AppTestScope.described(resource: StringResource) = hasContentDescription(string(resource)) and hasClickAction()

    /** A stepper's value with something to take back: one that is the song's own has the press and is disabled. */
    private fun AppTestScope.undoes(resource: StringResource) = hasClickLabel(string(resource)) and isEnabled()

    private fun AppTestScope.named(resource: StringResource) = hasText(string(resource)) and hasClickAction()

    /** Something on screen: what it says and where. */
    private data class Piece(val label: String, val bounds: Rect)

    /**
     * These pieces with one of the [others] taken away for each that is the same piece in the same place, to the pixel a
     * name shrunk into its room is rounded to, which depends on the sizes it was measured at before.
     */
    private fun List<Piece>.without(others: List<Piece>): List<Piece> {
        val left = others.toMutableList()
        return filterNot { piece ->
            val same = left.indexOfFirst { it.label == piece.label && it.bounds.isAt(piece.bounds) }
            if (same >= 0) left.removeAt(same)
            same >= 0
        }
    }

    private fun Rect.isAt(other: Rect) =
        abs(left - other.left) <= 1f && abs(top - other.top) <= 1f && abs(right - other.right) <= 1f && abs(bottom - other.bottom) <= 1f

    private companion object {
        val scaleNames = Res.allStringResources.filterKeys { it.startsWith("scale_") }.values
        const val QUIET_NANOS = 100_000_000L
        const val TIMEOUT_MILLIS = 10_000L
    }
}
