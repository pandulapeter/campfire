/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.GridPlayedChord
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.grid.TuneNote
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning
import com.pandulapeter.campfire.data.model.style.StoredBackingDraft
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.ui.metronome.ClickDecisions
import com.pandulapeter.campfire.presentation.ui.metronome.RecordingMetronome
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class BackingSessionTest {

    private val metronome = RecordingMetronome()

    @Test
    fun `a text the field comes to hold keeps the mix on the tracks it was set for`() = runTest(UnconfinedTestDispatcher()) {
        val session = fieldSession(opened = songOf("bass", "kick"))
        // The kick muted after the guitar's removal, which the editor's undo then puts back.
        session.player.updateTrackMix { with("Rock") { withTrack(1) { copy(isMuted = true) } } }
        session.follow(songOf("bass", "guitar", "kick"), isHistoryMove = true)
        assertEquals(listOf(true, true, false), (0..2).map(session.player.trackMix.value.of("Rock")::isHeard))
    }

    @Test
    fun `a style name retyped a character at a time keeps its mix`() = runTest(UnconfinedTestDispatcher()) {
        val session = fieldSession(opened = songOf("bass", "kick"))
        session.player.updateTrackMix { with("Rock") { withTrack(1) { copy(isMuted = true) } } }
        listOf("Roc", "Ro", "Rol", "Ro", "Roc", "Rock").forEach { name ->
            session.follow(songOf("bass", "kick", styleName = name), isHistoryMove = false)
        }
        assertEquals(listOf(true, false), (0..1).map(session.player.trackMix.value.of("Rock")::isHeard))
    }

    @Test
    fun `the volumes of the draft’s styles are kept with it and follow its edits while mutes and solos are not`() = runTest(UnconfinedTestDispatcher()) {
        var kept = emptyMap<String, List<Float>>()
        val session = fieldSession(opened = songOf("bass", "kick"), storedWrite = { kept = it.trackVolumes })
        session.updateTrackMix { with("Rock") { withTrack(0) { copy(isMuted = true) } } }
        assertEquals(emptyMap(), kept)
        session.updateTrackMix { with("Rock") { withTrack(1) { copy(volume = 0.25f) } }.with("Another song’s") { withTrack(0) { copy(volume = 0.5f) } } }
        assertEquals(mapOf("Rock" to listOf(1f, 0.25f)), kept)
        assertEquals(listOf(1f, 0.25f), (0..1).map(BackingTrackMixes.ofVolumes(kept).of("Rock")::levelOf))
        session.follow(songOf("bass", "guitar", "kick"), isHistoryMove = true)
        assertEquals(mapOf("Rock" to listOf(1f, 1f, 0.25f)), kept)
        session.follow(songOf("bass"), isHistoryMove = true)
        session.updateTrackMix { without("Rock") }
        assertEquals(emptyMap(), kept)
    }

    @Test
    fun `a style saved under another name keeps its volumes`() = runTest(UnconfinedTestDispatcher()) {
        var kept = emptyMap<String, List<Float>>()
        val session = fieldSession(opened = songOf("bass", "kick"), storedWrite = { kept = it.trackVolumes })
        session.updateTrackMix { with("Rock") { withTrack(1) { copy(volume = 0.25f) } } }
        session.draft.update { songOf("bass", "kick", styleName = "Mine") }
        session.renamed(from = "Rock", to = "Mine")
        assertEquals(mapOf("Mine" to listOf(1f, 0.25f)), kept)
    }

    @Test
    fun `only a text the draft did not write itself counts as a move`() = runTest(UnconfinedTestDispatcher()) {
        val session = fieldSession(opened = songOf("bass"))
        session.draft.update { songOf("bass", "kick") }
        // The field echoing what the draft wrote, as the editor follows its field after every edit of the pane's.
        session.follow(songOf("bass", "kick"), isHistoryMove = false)
        assertEquals(0, session.moves.value)
        session.follow(songOf("bass"), isHistoryMove = true)
        assertEquals(1, session.moves.value)
    }

    @Test
    fun `looping the style edited plays its plays alone until it is switched off or the style removed`() = runTest(UnconfinedTestDispatcher()) {
        val song = listOf(
            songOf("bass"),
            "{x_campfire_start_of_style: label=\"Pad\" time=\"4/4\"}",
            "{x_campfire_track: bass: R . . .}",
            "{start_of_grid: label=\"Chorus\"}",
            "{x_campfire_style: Pad}",
            "| F . . . | G . . . |",
            "{end_of_grid}",
        ).joinToString("\n")
        val session = fieldSession(opened = song)
        session.toggle()
        session.edit("Pad")
        assertEquals(3, session.player.loop.value?.accompaniment?.bars)
        session.loopEdited(true)
        assertEquals(2, session.player.loop.value?.accompaniment?.bars)
        session.edit(null)
        assertEquals(1, session.player.loop.value?.accompaniment?.bars)
        session.loopEdited(false)
        assertEquals(3, session.player.loop.value?.accompaniment?.bars)
        session.loopEdited(true)
        session.edit("Pad")
        session.remove("Pad")
        assertEquals(false, session.isEditedLooped.value)
        assertEquals(3, session.player.loop.value?.accompaniment?.bars)
    }

    @Test
    fun `the default style unchecked leaves the song with none and the style still edited`() = runTest(UnconfinedTestDispatcher()) {
        val session = fieldSession(opened = songOf("bass"))
        session.clearSongStyle()
        val reading = session.draft.readingOf(session.draft.current.orEmpty())
        assertEquals(null, reading.style)
        assertEquals("Rock", session.editedStyle()?.name)
        session.nameSongStyle("Rock")
        assertEquals("Rock", session.draft.readingOf(session.draft.current.orEmpty()).style?.name)
        assertEquals(null, session.editedStyleName.value)
    }

    @Test
    fun `a playing loop is heard with the tunes as they are read now and not as it started`() = runTest(UnconfinedTestDispatcher()) {
        val arranged = mutableListOf<BackingSource>()
        var tunes = mapOf(0 to tune(60, 62))
        val session = fieldSession(opened = songOf("bass"), tunesOf = { tunes }, arrange = { source, shapes, pitch ->
            arranged += source
            backingLoopOf(source, shapes, pitch)
        })
        session.toggle()
        tunes = mapOf(0 to tune(62, 64))
        session.follow(songOf("bass", "kick"), isHistoryMove = false)
        assertEquals(tunes, arranged.last().tunes)
        // Heard only after their text was, with no edit to follow.
        tunes = mapOf(0 to tune(64, 66))
        session.heard(session.draft.current.orEmpty())
        assertEquals(tunes, arranged.last().tunes)
        assertEquals(songOf("bass", "kick"), arranged.last().text)
    }

    @Test
    fun `a section played while a tab’s own loop is still being arranged plays the song from there`() = runTest(UnconfinedTestDispatcher()) {
        val arranged = mutableListOf<BackingSource>()
        val session = fieldSession(opened = songOf("bass"), tabsOf = { guitar }, arrange = { source, _, _ ->
            arranged += source
            awaitCancellation()
        })
        session.playTab(environment = 0)
        session.playFrom(startBar = 1)
        assertEquals(listOf(0, null), arranged.map { it.onlyTab })
    }

    @Test
    fun `looping the style edited over a tab’s own loop plays the style and an edit then keeps it`() = runTest(UnconfinedTestDispatcher()) {
        val tab = listOf("{start_of_tab}", "  C", "e|-0-0-0-0-0-0-0-0-|") + listOf("B", "G", "D", "A", "E").map { "$it|-----------------|" } + "{end_of_tab}"
        val session = fieldSession(opened = (listOf(songOf("bass"), "") + tab).joinToString("\n"), tabsOf = { guitar })
        session.playTab(environment = 0)
        assertEquals(0, session.player.loop.value?.onlyTab)
        session.draft.update { it.replace("Song", "Another song") }?.let(session::heard)
        assertEquals(0, session.player.loop.value?.onlyTab, "An edit ended the tab's loop.")
        session.loopEdited(true)
        assertEquals(null, session.player.loop.value?.onlyTab)
        assertEquals("Rock", session.player.source?.onlyStyle?.name)
        session.draft.update { it.replace("Another", "One more") }?.let(session::heard)
        assertEquals(null, session.player.loop.value?.onlyTab)
        assertEquals(true, session.player.isPlaying.value)
    }

    private val guitar = TabPlayer(
        selectors = listOf("guitar"),
        tuning = TabTuning("guitar", listOf(40, 45, 50, 55, 59, 64)),
        hidesTabs = false,
        assumedTuning = { _, _ -> null },
        stringName = { it.toString() },
        notation = ChordNotation.STANDARD,
    )

    private fun songOf(vararg instruments: String, styleName: String = "Rock") = (
        listOf("{title: Song}", "{x_campfire_style: $styleName}", "{x_campfire_start_of_style: label=\"$styleName\" time=\"4/4\"}") +
            instruments.map { "{x_campfire_track: $it: ${if (it == "kick") "x . x ." else "R . 5 ."}}" } +
            listOf("{start_of_grid}", "| C . . . |", "{end_of_grid}")
        ).joinToString("\n")

    private fun tune(vararg midiNotes: Int) = PlayableTune(
        environment = 0,
        time = "4/4",
        tempo = null,
        bars = listOf(GridPlayedBar(chords = listOf(GridPlayedChord("C", 4.0)), cells = 4, strokes = null, line = 0, bar = 0)),
        notes = midiNotes.mapIndexed { beat, note -> TuneNote(bar = 0, beat = beat.toDouble(), beats = 1.0, midiNote = note, offset = beat) },
    )

    private fun TestScope.fieldSession(
        opened: String,
        tabsOf: () -> TabPlayer? = { null },
        storedWrite: (StoredBackingDraft) -> Unit = {},
        tunesOf: () -> Map<Int, PlayableTune> = { emptyMap() },
        arrange: suspend (BackingSource, Map<String, String>, Int) -> BackingLoop? = ::backingLoopOf,
    ) = BackingSession(
        draft = BackingDraft(
            scope = backgroundScope,
            loadStored = { StoredBackingDraft(text = opened, origin = null) },
            storedWrite = storedWrite,
            readBuiltInStyle = { null },
            namesKey = false,
            field = { _, _ -> },
        ),
        player = BackingPlayer(
            scope = backgroundScope,
            metronome = metronome,
            clickDecisions = ClickDecisions(backgroundScope, metronome),
            userPreferences = MutableStateFlow(testPreferences()),
            mixer = MutableStateFlow(BackingMixer()),
            clickPattern = { MetronomePattern(bpm = 100) },
            isClickOfItsOwn = { true },
            beatLevelsOf = { it.defaultBeatLevels() },
            arrangingDispatcher = UnconfinedTestDispatcher(testScheduler),
            arrange = arrange,
            onNothingToPlay = {},
        ),
        tabsOf = tabsOf,
        tunesOf = tunesOf,
    )
}
