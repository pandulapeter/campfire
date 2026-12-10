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

import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.metronome.RecordingMetronome
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SongGrooveEditingTest {

    private val metronome = RecordingMetronome()
    private val text = listOf(
        "{title: Invented}",
        "{x_campfire_backing: Kick}",
        "{x_campfire_groove: name=\"Kick\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_groove: name=\"Pad\"}",
        "{x_campfire_track: pad: ~}",
        "{start_of_grid: Verse}",
        "| C . . . | G . . . |",
        "{end_of_grid}",
        "{start_of_grid: label=\"Chorus\" x_campfire_backing=\"Pad\"}",
        "| F . . . |",
        "{end_of_grid}",
    ).joinToString("\n")

    @Test
    fun `the sheet loops only the plays of the groove it opened on at the song’s tempo on this device`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(groove = "Pad")
        editing.session.toggle()
        val started = metronome.starts.single()
        assertEquals(1, started.accompaniment?.bars)
        assertEquals(140, started.bpm)
    }

    @Test
    fun `another groove picked for editing moves the loop to its plays from the next beat`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(groove = "Pad")
        editing.session.toggle()
        editing.session.edit(null)
        val (pattern, fromNextBar) = metronome.updates.single()
        assertEquals(false, fromNextBar)
        assertEquals(2, pattern.accompaniment?.bars)
        assertEquals(140, pattern.bpm)
    }

    @Test
    fun `the song’s groove named for editing is edited as the song’s`() = runTest(UnconfinedTestDispatcher()) {
        assertEquals(null, editing(groove = "Kick").session.editedGroove.value)
    }

    @Test
    fun `a new groove from a preset the song holds is a numbered copy given to the section and undone in one step`() = runTest(UnconfinedTestDispatcher()) {
        val preset = ChordProBacking.styleIn(text, "Pad")!!
        val editing = editing(groove = null, start = GrooveStart.Preset(GrooveChoice(preset, origin = null, description = null), GroovePickerTab.FROM_SONGS))
        val created = editing.session.draft.current!!
        assertEquals(listOf(null, "Pad 2"), ChordProGridSections.groovesOf(created))
        assertEquals("Pad 2", editing.session.editedGroove.value)
        assertEquals(true, editing.session.undo())
        assertEquals(listOf(null, "Pad"), ChordProGridSections.groovesOf(editing.session.draft.current!!))
    }

    @Test
    fun `a new groove of a song playing the automatic style becomes the song’s`() = runTest(UnconfinedTestDispatcher()) {
        val plain = listOf("{title: Plain}", "{start_of_grid: Verse}", "| C . . . |", "{end_of_grid}").joinToString("\n")
        val editing = editing(groove = null, text = plain, start = GrooveStart.Blank("New groove"), isAutomatic = true)
        val reading = BackingDraftReading(editing.session.draft.current!!)
        assertEquals("New groove", reading.style?.name)
        assertEquals(listOf(null), ChordProGridSections.groovesOf(reading.text))
    }

    @Test
    fun `a preset poured into the groove edited keeps its name`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(groove = "Pad")
        val kick = ChordProBacking.styleIn(text, "Kick")!!
        editing.pour(GrooveStart.Preset(GrooveChoice(kick, origin = null, description = null), GroovePickerTab.BUILT_IN))
        val reading = BackingDraftReading(editing.session.draft.current!!)
        assertEquals(listOf(null, "Pad"), ChordProGridSections.groovesOf(reading.text))
        assertEquals(kick.tracks, reading.grooveNamed("Pad")?.tracks)
    }

    @Test
    fun `From scratch poured into the groove edited empties it and keeps its name`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(groove = "Pad")
        editing.pour(GrooveStart.Blank("New groove"))
        val reading = BackingDraftReading(editing.session.draft.current!!)
        assertEquals(listOf(null, "Pad"), ChordProGridSections.groovesOf(reading.text))
        assertEquals(emptyList(), reading.grooveNamed("Pad")?.tracks)
        assertEquals("Pad", editing.session.editedGroove.value)
    }

    @Test
    fun `a groove renamed stays the one edited and is named back by one undo`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(groove = "Pad")
        assertEquals(false, editing.canRename("Pad", "Kick"))
        editing.rename(from = "Pad", name = "Strings")
        assertEquals("Strings", editing.session.editedGroove.value)
        assertEquals(listOf(null, "Strings"), ChordProGridSections.groovesOf(editing.session.draft.current!!))
        assertEquals(true, editing.session.undo())
        assertEquals(listOf(null, "Pad"), ChordProGridSections.groovesOf(editing.session.draft.current!!))
    }

    private fun TestScope.editing(groove: String?, text: String = this@SongGrooveEditingTest.text, start: GrooveStart? = null, isAutomatic: Boolean = false) = SongGrooveEditing(
        scope = backgroundScope,
        fileName = "song.cho",
        fileText = text,
        playback = SongPlayback(
            transposition = 0,
            capo = EffectiveCapo(fret = 0, songFret = 0),
            tempo = EffectiveTempo(bpm = 140, source = EffectiveTempo.Source.LIBRARY_OVERRIDE, songBpm = 90),
        ),
        builtIns = emptyList(),
        player = BackingPlayer(
            scope = backgroundScope,
            metronome = metronome,
            userPreferences = MutableStateFlow(testPreferences()),
            mixer = MutableStateFlow(BackingMixer()),
            clickPattern = { MetronomePattern(bpm = 100) },
            isClickOfItsOwn = { true },
            beatLevelsOf = { it.defaultBeatLevels() },
            arrangingDispatcher = UnconfinedTestDispatcher(testScheduler),
            arrange = ::backingLoopOf,
        ),
        groove = groove,
        target = SongGrooveTarget(environments = listOf(1), sung = null, timeSignature = TimeSignature.COMMON_TIME, isAutomatic = isAutomatic),
        start = start,
    )
}
