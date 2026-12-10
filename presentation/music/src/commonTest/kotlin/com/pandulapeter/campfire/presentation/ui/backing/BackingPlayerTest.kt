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

import com.pandulapeter.campfire.data.model.preferences.BackingChannel
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomeBeat
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.MetronomeStopReason
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.metronome.RecordingMetronome
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BackingPlayerTest {

    private val metronome = RecordingMetronome()
    private val mixer = MutableStateFlow(BackingMixer())
    private val click = MetronomePattern(bpm = 100)
    private var nothingToPlay = 0

    /** A style of the text's own, so that nothing is read from the resources and every step is on virtual time. */
    private fun draft(vararg bars: String, time: String = "4/4", tempo: Int = 90) = listOf(
        "{tempo: $tempo}",
        "{time: $time}",
        "{x_campfire_groove: Test}",
        "{x_campfire_start_of_groove: label=\"Test\" time=\"$time\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_track: bass: R . 5 .}",
        "{x_campfire_end_of_groove}",
        "{start_of_grid}",
        bars.joinToString(" | ", prefix = "| ", postfix = " |"),
        "{end_of_grid}",
    ).joinToString("\n")

    @Test
    fun `a backing from silence starts the engine with one bar counted in and the clicks silent`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start(draft("C . . .", "G . . ."))
        val started = metronome.starts.single()
        assertEquals(1, started.accompaniment?.countInBars)
        assertFalse(started.isClickSounding)
        assertEquals(90, started.bpm)
        assertTrue(player.isPlaying.value)
        assertFalse(player.isClickSounding.value)
    }

    @Test
    fun `a backing from silence counts in as many bars as the device asks for and none where it says off`() = runTest(UnconfinedTestDispatcher()) {
        player(testPreferences().copy(backingCountInBars = 2)).start(draft("C . . ."))
        assertEquals(2, metronome.starts.last().accompaniment?.countInBars)
        metronome.stop()
        player(testPreferences().copy(backingCountInBars = 0)).start(draft("C . . ."))
        val started = metronome.starts.last()
        assertEquals(0, started.accompaniment?.countInBars)
        assertFalse(started.isClickSounding)
    }

    @Test
    fun `a backing started over a playing click comes in from its next bar with no count-in whatever the device asks for`() =
        runTest(UnconfinedTestDispatcher()) {
            val player = player(testPreferences().copy(backingCountInBars = 2))
            metronome.start(click)
            player.start(draft("C . . ."))
            val (pattern, fromNextBar) = metronome.updates.single()
            assertTrue(fromNextBar)
            assertEquals(0, pattern.accompaniment?.countInBars)
            assertTrue(pattern.isClickSounding)
            assertEquals(1, metronome.starts.size)
        }

    @Test
    fun `the click started under a backing only sounds its clicks on the running clock`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start(draft("C . . ."))
        player.toggleClick()
        val (pattern, fromNextBar) = metronome.updates.single()
        assertFalse(fromNextBar)
        assertTrue(pattern.isClickSounding)
        assertNotNull(pattern.accompaniment)
        assertEquals(1, metronome.starts.size)
        assertEquals(0, metronome.stops)
    }

    @Test
    fun `the click chosen while nothing plays sounds under the next backing from silence and stays chosen after it`() =
        runTest(UnconfinedTestDispatcher()) {
            val player = player()
            player.toggleClick()
            assertTrue(player.isClickSounding.value)
            assertTrue(metronome.updates.isEmpty())
            assertTrue(metronome.starts.isEmpty())
            player.start(draft("C . . ."))
            val started = metronome.starts.single()
            assertTrue(started.isClickSounding)
            assertEquals(1, started.accompaniment?.countInBars)
            player.stop()
            assertTrue(player.isClickSounding.value)
            player.toggleClick()
            player.start(draft("C . . ."))
            assertFalse(metronome.starts.last().isClickSounding)
        }

    @Test
    fun `the click silenced while a backing plays stays silenced for the next one`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.toggleClick()
        player.start(draft("C . . ."))
        player.toggleClick()
        player.stop()
        assertFalse(player.isClickSounding.value)
        player.start(draft("C . . ."))
        assertFalse(metronome.starts.last().isClickSounding)
    }

    @Test
    fun `the click chosen while the start is being arranged sounds from the start`() = runTest(UnconfinedTestDispatcher()) {
        val player = player(arrangingDispatcher = StandardTestDispatcher(testScheduler))
        player.start(draft("C . . ."))
        player.toggleClick()
        assertTrue(player.isClickSounding.value)
        assertTrue(metronome.updates.isEmpty() && metronome.starts.isEmpty())
        runCurrent()
        assertTrue(metronome.starts.single().isClickSounding)
    }

    @Test
    fun `the click silenced while the start is being arranged stays silent from the start and after it`() = runTest(UnconfinedTestDispatcher()) {
        val player = player(arrangingDispatcher = StandardTestDispatcher(testScheduler))
        player.toggleClick()
        player.start(draft("C . . ."))
        player.toggleClick()
        runCurrent()
        assertFalse(metronome.starts.single().isClickSounding)
        player.stop()
        assertFalse(player.isClickSounding.value)
    }

    @Test
    fun `stopping a backing that joined a click whose clicks were then silenced stops the engine`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        metronome.start(click)
        player.start(draft("C . . ."))
        player.toggleClick()
        player.stop()
        assertEquals(1, metronome.stops)
        assertFalse(player.isPlaying.value)
    }

    @Test
    fun `stopping the backing under a playing click takes the backing away and the click plays on`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        metronome.start(click)
        player.start(draft("C . . ."))
        player.stop()
        val (pattern, fromNextBar) = metronome.updates.last()
        assertFalse(fromNextBar)
        assertNull(pattern.accompaniment)
        assertTrue(pattern.isClickSounding)
        assertEquals(0, metronome.stops)
        assertFalse(player.isPlaying.value)
    }

    @Test
    fun `stopping a backing started from silence stops the engine even with its clicks sounding`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start(draft("C . . ."))
        player.toggleClick()
        val updatesAfterToggle = metronome.updates.size
        player.stop()
        assertEquals(1, metronome.stops)
        assertTrue(metronome.updates.drop(updatesAfterToggle).all { (pattern, _) -> pattern.accompaniment != null })
        assertFalse(player.isPlaying.value)
    }

    @Test
    fun `stopping a song’s backing started from silence leaves its sounding clicks playing as the song’s click`() = runTest(UnconfinedTestDispatcher()) {
        val player = player(isClickOfItsOwn = true)
        player.start(BackingSource(text = draft("C . . .")), isPlayedOnce = true, isTrackMixed = false)
        player.toggleClick()
        player.stop()
        val (pattern, fromNextBar) = metronome.updates.last()
        assertFalse(fromNextBar)
        assertNull(pattern.accompaniment)
        assertEquals(0, metronome.stops)
        assertFalse(player.isPlaying.value)
    }

    @Test
    fun `stopping a groove edited over a song stops the engine even with its clicks sounding`() = runTest(UnconfinedTestDispatcher()) {
        val player = player(isClickOfItsOwn = true)
        player.start(draft("C . . ."))
        player.toggleClick()
        player.stop()
        assertEquals(1, metronome.stops)
        assertFalse(player.isPlaying.value)
    }

    @Test
    fun `stopping a song’s backing with its clicks silent stops the engine`() = runTest(UnconfinedTestDispatcher()) {
        val player = player(isClickOfItsOwn = true)
        player.start(draft("C . . ."))
        player.stop()
        assertEquals(1, metronome.stops)
    }

    @Test
    fun `stopping the last layer stops the engine`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start(draft("C . . ."))
        player.toggleClick()
        player.toggleClick()
        player.stop()
        assertEquals(1, metronome.stops)
        assertFalse(player.isPlaying.value)
        assertNull(player.loop.value)
    }

    @Test
    fun `the engine stopped from outside stops the backing too`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start(draft("C . . ."))
        player.toggleClick()
        metronome.playback.value = MetronomePlayback.Stopped(reason = null)
        assertFalse(player.isPlaying.value)
        assertNull(player.loop.value)
        player.start(draft("C . . ."))
        assertEquals(2, metronome.starts.size)
        metronome.playback.value = MetronomePlayback.Stopped(MetronomeStopReason.AUDIO_INTERRUPTED)
        assertFalse(player.isPlaying.value)
    }

    @Test
    fun `an edit while playing reaches the engine from the next beat`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start(draft("C . . ."))
        val before = metronome.starts.single().accompaniment
        player.update(draft("C . . .", "F . . ."))
        val (pattern, fromNextBar) = metronome.updates.single()
        assertFalse(fromNextBar)
        assertNotEquals(before?.bars, pattern.accompaniment?.bars)
        assertEquals(1, metronome.starts.size)
    }

    @Test
    fun `an edit of the text keeps the tempo and the groove the playing source was given`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start(BackingSource(text = draft("C . . ."), tempo = 150, onlyGroove = OnlyGroove("Test")))
        assertEquals(150, metronome.starts.single().bpm)
        player.update(draft("C . . .", "F . . ."))
        val (pattern, _) = metronome.updates.single()
        assertEquals(150, pattern.bpm)
        assertEquals(2, pattern.accompaniment?.bars)
    }

    @Test
    fun `an edit adding a bar to a chart under a longer pattern makes the loop the chart’s length`() = runTest(UnconfinedTestDispatcher()) {
        fun chart(vararg verse: String) = listOf(
            "{x_campfire_groove: Test}",
            "{x_campfire_start_of_groove: label=\"Test\"}",
            "{x_campfire_track: kick: x . . . | . x . . | . . x . | . . . x | x . . . | . x . . | . . x . | . . . x}",
            "{x_campfire_end_of_groove}",
            "{start_of_grid}",
            "| C . . . | G . . . |",
            "{end_of_grid}",
            "{start_of_grid}",
            verse.joinToString(" | ", prefix = "| ", postfix = " |"),
            "{end_of_grid}",
        ).joinToString("\n")
        val player = player()
        player.start(chart("F . . .", "C . . .", "G . . ."))
        assertEquals(5, metronome.starts.single().accompaniment?.bars)
        player.update(chart("F . . .", "C . . .", "G . . .", "C . . ."))
        assertEquals(6, metronome.updates.single().first.accompaniment?.bars)
    }

    @Test
    fun `an edit while nothing plays plays nothing`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.update(draft("C . . ."))
        assertTrue(metronome.starts.isEmpty() && metronome.updates.isEmpty())
        assertFalse(player.isPlaying.value)
    }

    @Test
    fun `a text with no grid starts nothing and ends a playing backing`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start("{title: Nothing}")
        assertTrue(metronome.starts.isEmpty())
        assertFalse(player.isPlaying.value)
        player.start(draft("C . . ."))
        player.update("{title: Nothing}")
        assertEquals(1, metronome.stops)
        assertFalse(player.isPlaying.value)
    }

    @Test
    fun `a start with no chord to play says so once and plays nothing`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start("{title: Nothing}")
        assertEquals(1, nothingToPlay)
        assertFalse(player.isPlaying.value)
    }

    @Test
    fun `a playing loop whose edit leaves no chord stops without saying so`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start(draft("C . . ."))
        player.update("{title: Nothing}")
        assertEquals(0, nothingToPlay)
        assertFalse(player.isPlaying.value)
    }

    @Test
    fun `the mixer’s levels and mutes reach the tracks and a change reaches them from the next beat`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        mixer.value = BackingMixer(channels = mapOf("drums" to BackingChannel(volume = 0.5f)))
        player.start(draft("C . . ."))
        assertEquals(listOf(0.5f, 1f), metronome.starts.single().accompaniment?.tracks?.map { it.level })
        mixer.value = BackingMixer(channels = mapOf("drums" to BackingChannel(volume = 0.5f), "bass" to BackingChannel(isMuted = true)))
        val (pattern, fromNextBar) = metronome.updates.single()
        assertFalse(fromNextBar)
        assertEquals(listOf(0.5f, 0f), pattern.accompaniment?.tracks?.map { it.level })
    }

    @Test
    fun `the groovebox’s mute solo and volume reach the tracks and a change reaches them from the next beat`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.updateTrackMix { with("Test") { withTrack(1) { copy(volume = 0.5f) } } }
        player.start(draft("C . . ."))
        assertEquals(listOf(1f, 0.5f), metronome.starts.single().accompaniment?.tracks?.map { it.level })
        player.updateTrackMix { with("Test") { withTrack(1) { copy(isSoloed = true) } } }
        assertEquals(listOf(0f, 0.5f), metronome.updates.last().first.accompaniment?.tracks?.map { it.level })
        player.updateTrackMix { with("Test") { withTrack(1) { copy(isMuted = true) } } }
        val (pattern, fromNextBar) = metronome.updates.last()
        assertFalse(fromNextBar)
        assertEquals(listOf(0f, 0f), pattern.accompaniment?.tracks?.map { it.level })
    }

    @Test
    fun `a grid in another time signature brings its own accents`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start(draft("C . .", time = "3/4"))
        val started = metronome.starts.single()
        assertEquals(TimeSignature(3, 4), started.timeSignature)
        assertEquals(TimeSignature(3, 4).defaultBeatLevels(), started.beatLevels)
    }

    @Test
    fun `the beats heard while a backing plays are the playhead’s and none is left once it stops`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start(draft("C . . ."))
        val beat = MetronomeBeat(beatIndex = 1, barIndex = 2, level = BeatLevel.NORMAL, isSubdivision = false, accompanimentBar = 0)
        metronome.beats.emit(beat)
        metronome.beats.emit(beat.copy(isSubdivision = true))
        assertEquals(beat, player.heardBeat.value)
        player.stop()
        assertNull(player.heardBeat.value)
    }

    @Test
    fun `a backing still being arranged when its screen is left never starts`() = runTest(UnconfinedTestDispatcher()) {
        val player = player(arrangingDispatcher = StandardTestDispatcher(testScheduler))
        player.start(draft("C . . ."))
        player.cancelPendingStart()
        runCurrent()
        assertTrue(metronome.starts.isEmpty())
        assertFalse(player.isPlaying.value)
    }

    @Test
    fun `a backing that cannot be arranged ends and the next one still plays`() = runTest(UnconfinedTestDispatcher()) {
        var isFailing = true
        val player = player(
            arrangingDispatcher = StandardTestDispatcher(testScheduler),
            arrange = { source, storedShapes, referencePitch ->
                if (isFailing) {
                    isFailing = false
                    throw IllegalStateException()
                }
                backingLoopOf(source, storedShapes, referencePitch)
            },
        )
        player.start(draft("C . . ."))
        runCurrent()
        assertTrue(metronome.starts.isEmpty())
        assertFalse(player.isPlaying.value)
        player.start(draft("C . . ."))
        runCurrent()
        assertEquals(1, metronome.starts.size)
        assertTrue(player.isPlaying.value)
    }

    @Test
    fun `a player built while the engine plays another player’s backing stops the engine`() = runTest(UnconfinedTestDispatcher()) {
        player().start(draft("C . . ."))
        player()
        assertEquals(1, metronome.stops)
        assertTrue(metronome.playback.value is MetronomePlayback.Stopped)
    }

    @Test
    fun `a player built while a plain click plays leaves it playing`() = runTest(UnconfinedTestDispatcher()) {
        metronome.start(click)
        player()
        assertEquals(0, metronome.stops)
        assertTrue(metronome.playback.value is MetronomePlayback.Playing)
    }

    @Test
    fun `a backing started from a later bar starts the engine there after its count-in`() = runTest(UnconfinedTestDispatcher()) {
        player().start(BackingSource(text = draft("C . . .", "G . . .", "D . . .")), startBar = 2)
        val accompaniment = metronome.starts.single().accompaniment!!
        assertEquals(2, accompaniment.startBar)
        assertEquals(1, accompaniment.countInBars)
    }

    @Test
    fun `a playing backing moved to another bar goes there at the next bar line with no count-in and keeps it through later updates`() =
        runTest(UnconfinedTestDispatcher()) {
            val player = player()
            player.start(draft("C . . .", "G . . .", "D . . ."))
            player.moveTo(2)
            val (moved, fromNextBar) = metronome.updates.single()
            assertTrue(fromNextBar)
            assertEquals(2, moved.accompaniment?.startBar)
            assertEquals(0, moved.accompaniment?.countInBars)
            player.update(draft("C . . .", "G . . .", "E . . ."))
            assertEquals(2, metronome.updates.last().first.accompaniment?.startBar)
            player.stop()
            player.start(draft("C . . ."))
            assertEquals(0, metronome.starts.last().accompaniment?.startBar)
        }

    @Test
    fun `a backing taken over plays its next source looped from the next bar line at its first bar`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start(BackingSource(text = draft("C . . .", "G . . .", "F . . .")), startBar = 2, isPlayedOnce = true, isTrackMixed = false)
        player.takeOver()
        player.update(BackingSource(text = draft("Am . . .")))
        val (taken, fromNextBar) = metronome.updates.last()
        assertTrue(fromNextBar)
        assertEquals(0, taken.accompaniment?.startBar)
        assertEquals(false, taken.accompaniment?.isPlayedOnce)
        assertEquals(1, metronome.starts.size)
        player.update(BackingSource(text = draft("Dm . . .")))
        assertFalse(metronome.updates.last().second)
    }

    @Test
    fun `a take over with nothing on the engine does nothing`() = runTest(UnconfinedTestDispatcher()) {
        val idle = player()
        idle.takeOver()
        assertTrue(metronome.updates.isEmpty())
        val player = player(arrangingDispatcher = StandardTestDispatcher(testScheduler))
        player.start(draft("C . . ."))
        player.takeOver()
        runCurrent()
        assertEquals(1, metronome.starts.size)
        player.update(draft("G . . ."))
        runCurrent()
        assertFalse(metronome.updates.last().second)
    }

    @Test
    fun `a taken over backing’s heard beat waits for its own loop`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start(draft("C . . ."))
        val beat = MetronomeBeat(beatIndex = 1, barIndex = 2, level = BeatLevel.NORMAL, isSubdivision = false, accompanimentBar = 0)
        metronome.beats.emit(beat)
        assertEquals(beat, player.heardBeat.value)
        player.takeOver()
        assertNull(player.heardBeat.value)
        metronome.beats.emit(beat)
        assertNull(player.heardBeat.value, "A beat of the loop taken over was heard as the new one's.")
        player.update(draft("G . . ."))
        val handed = metronome.updates.last().first
        metronome.playback.value = MetronomePlayback.Playing(pattern = click, pendingPattern = handed)
        metronome.beats.emit(beat)
        assertNull(player.heardBeat.value, "A beat before the bar line the new loop waits for was heard.")
        metronome.playback.value = MetronomePlayback.Playing(handed)
        metronome.beats.emit(beat)
        assertEquals(beat, player.heardBeat.value)
    }

    @Test
    fun `a taken over backing that joined a click stops the engine with its stop`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        metronome.start(click)
        player.start(draft("C . . ."))
        player.takeOver()
        player.update(draft("G . . ."))
        val updates = metronome.updates.size
        player.stop()
        assertEquals(1, metronome.stops)
        assertEquals(updates, metronome.updates.size, "The stop handed the engine the click's pattern back.")
    }

    @Test
    fun `a backing moved while it is still being arranged starts at the bar moved to`() = runTest(UnconfinedTestDispatcher()) {
        val player = player(arrangingDispatcher = StandardTestDispatcher(testScheduler))
        player.start(draft("C . . .", "G . . ."))
        player.moveTo(1)
        assertTrue(metronome.updates.isEmpty())
        runCurrent()
        assertEquals(1, metronome.starts.single().accompaniment?.startBar)
    }

    @Test
    fun `a backing played once stays played once through updates and moves and the next one started loops`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.start(BackingSource(text = draft("C . . .", "G . . .")), isPlayedOnce = true)
        player.update(draft("C . . .", "D . . ."))
        player.moveTo(1)
        assertTrue((metronome.starts + metronome.updates.map { it.first }).all { it.accompaniment?.isPlayedOnce == true })
        metronome.endAccompaniment(isClickSounding = false)
        assertFalse(player.isPlaying.value)
        assertNull(player.heardBeat.value)
        player.start(draft("C . . ."))
        assertEquals(false, metronome.starts.last().accompaniment?.isPlayedOnce)
    }

    @Test
    fun `the bar line a backing played once ends at is never the playhead’s`() = runTest(UnconfinedTestDispatcher()) {
        val player = player(isClickOfItsOwn = true)
        metronome.start(click)
        player.start(BackingSource(text = draft("C . . .")), isPlayedOnce = true)
        metronome.beats.emit(MetronomeBeat(beatIndex = 0, barIndex = 0, level = BeatLevel.ACCENT, isSubdivision = false, accompanimentBar = 0))
        metronome.endAccompaniment(isClickSounding = true)
        metronome.beats.emit(MetronomeBeat(beatIndex = 0, barIndex = 1, level = BeatLevel.ACCENT, isSubdivision = false))
        assertNull(player.heardBeat.value)
        assertFalse(player.isPlaying.value)
        assertEquals(click, metronome.pattern)
    }

    @Test
    fun `moving a backing that does not play does nothing`() = runTest(UnconfinedTestDispatcher()) {
        player().moveTo(3)
        assertTrue(metronome.updates.isEmpty() && metronome.starts.isEmpty())
    }

    private fun TestScope.player(
        preferences: UserPreferences = testPreferences(),
        arrangingDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(testScheduler),
        arrange: suspend (BackingSource, Map<String, String>, Int) -> BackingLoop? = ::backingLoopOf,
        isClickOfItsOwn: Boolean = false,
    ) = BackingPlayer(
        scope = backgroundScope,
        metronome = metronome,
        userPreferences = MutableStateFlow(preferences),
        mixer = mixer,
        clickPattern = { click },
        isClickOfItsOwn = { isClickOfItsOwn },
        beatLevelsOf = { it.defaultBeatLevels() },
        arrangingDispatcher = arrangingDispatcher,
        arrange = arrange,
        onNothingToPlay = { nothingToPlay++ },
    )
}
