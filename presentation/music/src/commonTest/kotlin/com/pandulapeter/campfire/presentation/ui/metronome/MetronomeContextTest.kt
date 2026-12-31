/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.metronome

import com.pandulapeter.campfire.data.model.preferences.MetronomeSettings
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.BeatLevel
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MetronomeContextTest {

    private val songDetails = CampfireDestination.SongDetails(songFileNames = listOf("a.cho", "b.cho"), setlistFileName = "s.setlist.json", initialIndex = 0, id = "1")
    private val currentSong = { destination: CampfireDestination.SongDetails -> destination.songFileNames[destination.initialIndex] }

    @Test
    fun `the song on top is the context`() = assertEquals(
        MetronomeContext.Song("a.cho", "s.setlist.json"),
        metronomeContextOf(listOf(CampfireDestination.Songs, songDetails), currentSong),
    )

    /** A click is stopped with the screen it was started on, so a song under another screen plays for nothing. */
    @Test
    fun `a song under another screen is not the context`() = assertEquals(
        MetronomeContext.Standalone,
        metronomeContextOf(listOf(CampfireDestination.Songs, songDetails, CampfireDestination.SongEditor("a.cho")), currentSong),
    )

    @Test
    fun `a stack without a song is standalone`() =
        assertEquals(MetronomeContext.Standalone, metronomeContextOf(listOf(CampfireDestination.Songs, CampfireDestination.Metronome), currentSong))

    @Test
    fun `the page being headed for is the song`() =
        assertEquals(MetronomeContext.Song("b.cho", "s.setlist.json"), metronomeContextOf(listOf(songDetails), currentSongOf = { "b.cho" }))

    /** A song whose file the library does not hold yet has no tempo to play, so the tab's own pattern stands in. */
    @Test
    fun `a song with no file is standalone`() =
        assertEquals(MetronomeContext.Standalone, metronomeContextOf(listOf(songDetails), currentSongOf = { null }))

    @Test
    fun `the stretch the page is headed for is part of the context`() {
        val timing = SongTiming(index = 0, bpm = 90, timeSignature = TimeSignature(3, 4))
        assertEquals(
            MetronomeContext.Song("a.cho", "s.setlist.json", timing),
            metronomeContextOf(listOf(songDetails), currentSongOf = currentSong, currentTimingOf = { timing }),
        )
    }

    @Test
    fun `the same song staying on top keeps the click`() = assertFalse(isMetronomeScreenLeft(songDetails, songDetails.copy()))

    /** A rename rewrites the screen's file names in place, which is still the screen the click was started on. */
    @Test
    fun `the same song under new file names keeps the click`() =
        assertFalse(isMetronomeScreenLeft(songDetails, songDetails.copy(songFileNames = listOf("c.cho", "b.cho"))))

    @Test
    fun `the metronome tab staying on top keeps the click`() = assertFalse(isMetronomeScreenLeft(CampfireDestination.Metronome, CampfireDestination.Metronome))

    @Test
    fun `a song opened over the metronome tab stops the click`() = assertTrue(isMetronomeScreenLeft(CampfireDestination.Metronome, songDetails))

    @Test
    fun `a song opened over another song stops the click`() = assertTrue(isMetronomeScreenLeft(songDetails, songDetails.copy(id = "2")))

    @Test
    fun `a screen without a metronome stops the click`() {
        assertTrue(isMetronomeScreenLeft(songDetails, CampfireDestination.SongEditor("a.cho")))
        assertTrue(isMetronomeScreenLeft(songDetails, CampfireDestination.Songs))
    }

    @Test
    fun `the metronome tab selected from a song stops the click`() = assertTrue(isMetronomeScreenLeft(songDetails, CampfireDestination.Metronome))

    /** A rename is the same song under a new name, so the click goes on in its bar. */
    @Test
    fun `a renamed song is not moved`() = assertFalse(
        isMetronomeContextMoved(MetronomeContext.Song("a.cho", "s.setlist.json"), MetronomeContext.Song("b.cho", "s.setlist.json"), mapOf("a.cho" to "b.cho")),
    )

    @Test
    fun `another song is moved`() = assertTrue(
        isMetronomeContextMoved(MetronomeContext.Song("a.cho", "s.setlist.json"), MetronomeContext.Song("b.cho", "s.setlist.json"), emptyMap()),
    )

    /** A song opened from another setlist is another screen, which stops the click before this is asked. */
    @Test
    fun `a song whose setlist is renamed is not moved`() = assertFalse(
        isMetronomeContextMoved(MetronomeContext.Song("a.cho", "s.setlist.json"), MetronomeContext.Song("a.cho", "t.setlist.json"), emptyMap()),
    )

    @Test
    fun `a song after the tab is moved`() =
        assertTrue(isMetronomeContextMoved(MetronomeContext.Standalone, MetronomeContext.Song("a.cho", null), emptyMap()))

    @Test
    fun `another stretch of the song is moved`() {
        val opening = MetronomeContext.Song("a.cho", null)
        val bridge = MetronomeContext.Song("a.cho", null, SongTiming(index = 0, bpm = 90, timeSignature = TimeSignature(3, 4)))
        assertTrue(isMetronomeContextMoved(opening, bridge, emptyMap()))
        assertTrue(isMetronomeContextMoved(bridge, bridge.copy(timing = bridge.timing!!.copy(index = 1)), emptyMap()))
        assertTrue(isMetronomeContextMoved(bridge, opening, emptyMap()))
    }

    /** A stretch whose tempo scales with the opening one stepped is the same stretch, played on from the next beat. */
    @Test
    fun `the same stretch at another tempo is not moved`() {
        val bridge = MetronomeContext.Song("a.cho", null, SongTiming(index = 0, bpm = 90, timeSignature = TimeSignature(3, 4)))
        assertFalse(isMetronomeContextMoved(bridge, bridge.copy(timing = bridge.timing!!.copy(bpm = 95)), emptyMap()))
    }

    @Test
    fun `the same context is not moved`() =
        assertFalse(isMetronomeContextMoved(MetronomeContext.Song("a.cho", null), MetronomeContext.Song("a.cho", null), emptyMap()))

    @Test
    fun `only the metronome tab and a song can start a click and only with the feature on`() {
        val song = CampfireDestination.SongDetails(songFileNames = listOf("a.cho"), setlistFileName = null, initialIndex = 0)
        val startable = listOf(CampfireDestination.Metronome, song)
        val others = listOf(
            null,
            CampfireDestination.Songs,
            CampfireDestination.Setlists,
            CampfireDestination.Settings,
            CampfireDestination.ImportReport,
        )
        startable.forEach { assertTrue(isMetronomeStartable(it, testPreferences()), it.toString()) }
        startable.forEach { assertTrue(isMetronomeStartable(it, preferences = null), it.toString()) }
        others.forEach { assertFalse(isMetronomeStartable(it, testPreferences()), it.toString()) }
        val noSound = testPreferences().copy(isMetronomeEnabled = false, areBackingTracksEnabled = false)
        (startable + others).forEach { assertFalse(isMetronomeStartable(it, noSound), it.toString()) }
    }

    @Test
    fun `a song starts its backing with the backing tracks on whatever the metronome switches say`() {
        val song = CampfireDestination.SongDetails(songFileNames = listOf("a.cho"), setlistFileName = null, initialIndex = 0)
        assertTrue(isMetronomeStartable(song, testPreferences().copy(isMetronomeEnabled = false)))
        assertTrue(isMetronomeStartable(song, testPreferences().copy(isDockMetronomeEnabled = false)))
        assertFalse(isMetronomeStartable(CampfireDestination.Metronome, testPreferences().copy(isMetronomeEnabled = false)))
    }

    @Test
    fun `the backing screen and the song editor start a click with the backing tracks on whatever the metronome switch says`() {
        listOf(CampfireDestination.Backing, CampfireDestination.SongEditor(fileName = "a.cho")).forEach { top ->
            assertTrue(isMetronomeStartable(top, testPreferences().copy(isMetronomeEnabled = false)), top.toString())
            assertTrue(isMetronomeStartable(top, preferences = null), top.toString())
            assertFalse(isMetronomeStartable(top, testPreferences().copy(areBackingTracksEnabled = false)), top.toString())
        }
    }

    @Test
    fun `the backing screen keeps its click and leaving it stops the click`() {
        assertFalse(isMetronomeScreenLeft(CampfireDestination.Backing, CampfireDestination.Backing))
        assertTrue(isMetronomeScreenLeft(CampfireDestination.Backing, CampfireDestination.Metronome))
        assertTrue(isMetronomeScreenLeft(CampfireDestination.Backing, CampfireDestination.Songs))
        assertTrue(isMetronomeScreenLeft(CampfireDestination.Metronome, CampfireDestination.Backing))
    }

    @Test
    fun `a song whose toolbar metronome and backing tracks are off cannot start a click while the metronome tab still can`() {
        val preferences = testPreferences().copy(isDockMetronomeEnabled = false, areBackingTracksEnabled = false)
        val songDetails = CampfireDestination.SongDetails(songFileNames = listOf("a.cho"), setlistFileName = null, initialIndex = 0)
        assertFalse(isMetronomeStartable(songDetails, preferences))
        assertTrue(isMetronomeStartable(CampfireDestination.Metronome, preferences))
    }

    @Test
    fun `the bar the panel draws is the stretch’s then the song’s then the default and the tab’s own standalone`() {
        val song = Song(
            fileName = "a.cho",
            title = "A",
            artist = "",
            key = null,
            transpose = 0,
            tags = emptyList(),
            languages = emptyList(),
            coverArtUrl = null,
            hasChords = true,
            canUpdateFileName = false,
            lastModified = 0,
            size = 0,
            time = "6/8",
        )
        val settings = MetronomeSettings(timeSignature = "3/4")
        val songOf = { fileName: String -> song.takeIf { it.fileName == fileName } }
        assertEquals(TimeSignature(6, 8), metronomeTimeSignatureOf(MetronomeContext.Song("a.cho", null), settings, songOf))
        assertEquals(
            TimeSignature(2, 4),
            metronomeTimeSignatureOf(MetronomeContext.Song("a.cho", null, SongTiming(index = 1, bpm = null, timeSignature = TimeSignature(2, 4))), settings, songOf),
        )
        assertEquals(TimeSignature.COMMON_TIME, metronomeTimeSignatureOf(MetronomeContext.Song("gone.cho", null), settings, songOf))
        assertEquals(TimeSignature(3, 4), metronomeTimeSignatureOf(MetronomeContext.Standalone, settings, songOf))
    }

    @Test
    fun `the bar being left is only one of another signature`() {
        val a = MetronomePattern(bpm = 100, beatLevels = listOf(BeatLevel.ACCENT, BeatLevel.MUTED, BeatLevel.NORMAL, BeatLevel.MUTED))
        assertNull(MetronomePlayback.Stopped().barBeingLeft)
        assertNull(MetronomePlayback.Playing(a).barBeingLeft)
        assertNull(MetronomePlayback.Playing(a, pendingPattern = MetronomePattern(bpm = 90)).barBeingLeft)
        val barBeingLeft = assertNotNull(MetronomePlayback.Playing(a, pendingPattern = MetronomePattern(bpm = 90, timeSignature = TimeSignature(3, 4))).barBeingLeft)
        assertEquals(a, barBeingLeft)
        assertEquals(
            listOf(BeatLevel.ACCENT, BeatLevel.MUTED, BeatLevel.NORMAL, BeatLevel.MUTED),
            List(barBeingLeft.timeSignature.beats) { index -> barBeingLeft.beatLevel(index) },
        )
    }

    @Test
    fun `a song’s click is taken away with its toolbar’s metronome or the feature - never before the preferences are read`() {
        assertFalse(isSongClickRemoved(songDetails, testPreferences()))
        assertTrue(isSongClickRemoved(songDetails, testPreferences().copy(isDockMetronomeEnabled = false)))
        assertTrue(isSongClickRemoved(songDetails, testPreferences().copy(isMetronomeEnabled = false)))
        assertFalse(isSongClickRemoved(CampfireDestination.Metronome, testPreferences().copy(isDockMetronomeEnabled = false)))
        assertFalse(isSongClickRemoved(songDetails, preferences = null))
    }

    @Test
    fun `only a click playing for no song and under no backing of its own is the Metronome tab’s`() {
        val click = MetronomePattern(bpm = 100)
        val backing = click.copy(accompaniment = Accompaniment(tracks = emptyList(), bars = 1))
        val song = MetronomeContext.Song("a.cho", setlistFileName = null)
        val standalone = MetronomeContext.Standalone
        assertTrue(isMetronomeTabClickOf(MetronomePlayback.Playing(click), standalone, hasBackingJoinedClick = false))
        assertFalse(isMetronomeTabClickOf(MetronomePlayback.Stopped(), standalone, hasBackingJoinedClick = false))
        assertFalse(isMetronomeTabClickOf(MetronomePlayback.Playing(click), song, hasBackingJoinedClick = false))
        assertFalse(isMetronomeTabClickOf(MetronomePlayback.Playing(backing), standalone, hasBackingJoinedClick = false))
        // A backing joining the tab's click waits for the next bar, and its stop leaves the click playing on.
        assertTrue(isMetronomeTabClickOf(MetronomePlayback.Playing(click, pendingPattern = backing), standalone, hasBackingJoinedClick = true))
        assertTrue(isMetronomeTabClickOf(MetronomePlayback.Playing(backing), standalone, hasBackingJoinedClick = true))
    }
}
