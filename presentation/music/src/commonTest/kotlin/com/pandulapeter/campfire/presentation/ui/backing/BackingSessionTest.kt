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

import com.pandulapeter.campfire.data.model.groove.StoredBackingDraft
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.presentation.ui.metronome.RecordingMetronome
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class BackingSessionTest {

    @Test
    fun `a text the field comes to hold keeps the mix on the tracks it was set for`() = runTest(UnconfinedTestDispatcher()) {
        val session = fieldSession(opened = songOf("bass", "kick"))
        // The kick muted after the guitar's removal, which the editor's undo then puts back.
        session.player.updateTrackMix { with("Rock") { withTrack(1) { copy(isMuted = true) } } }
        session.follow(songOf("bass", "guitar", "kick"), isHistoryMove = true)
        assertEquals(listOf(true, true, false), (0..2).map(session.player.trackMix.value.of("Rock")::isHeard))
    }

    @Test
    fun `a groove name retyped a character at a time keeps its mix`() = runTest(UnconfinedTestDispatcher()) {
        val session = fieldSession(opened = songOf("bass", "kick"))
        session.player.updateTrackMix { with("Rock") { withTrack(1) { copy(isMuted = true) } } }
        listOf("Roc", "Ro", "Rol", "Ro", "Roc", "Rock").forEach { name ->
            session.follow(songOf("bass", "kick", groove = name), isHistoryMove = false)
        }
        assertEquals(listOf(true, false), (0..1).map(session.player.trackMix.value.of("Rock")::isHeard))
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

    private fun songOf(vararg instruments: String, groove: String = "Rock") = (
        listOf("{title: Song}", "{x_campfire_groove: $groove}", "{x_campfire_start_of_groove: label=\"$groove\" time=\"4/4\"}") +
            instruments.map { "{x_campfire_track: $it: ${if (it == "kick") "x . x ." else "R . 5 ."}}" } +
            listOf("{start_of_grid}", "| C . . . |", "{end_of_grid}")
        ).joinToString("\n")

    private fun TestScope.fieldSession(opened: String) = BackingSession(
        draft = BackingDraft(
            scope = backgroundScope,
            loadStored = { StoredBackingDraft(text = opened, origin = null) },
            storedWrite = {},
            readBuiltInStyle = { null },
            namesKey = false,
            field = { _, _ -> },
        ),
        player = BackingPlayer(
            scope = backgroundScope,
            metronome = RecordingMetronome(),
            userPreferences = MutableStateFlow(testPreferences()),
            mixer = MutableStateFlow(BackingMixer()),
            clickPattern = { MetronomePattern(bpm = 100) },
            isClickOfItsOwn = { true },
            beatLevelsOf = { it.defaultBeatLevels() },
            arrangingDispatcher = UnconfinedTestDispatcher(testScheduler),
            arrange = ::backingLoopOf,
            onNothingToPlay = {},
        ),
    )
}
