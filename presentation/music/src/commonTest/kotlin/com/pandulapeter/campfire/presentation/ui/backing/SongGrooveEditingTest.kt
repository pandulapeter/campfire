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
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.metronome.RecordingMetronome
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SongGrooveEditingTest {

    private val metronome = RecordingMetronome()
    private val writer = RecordingWriter()

    private val text = listOf(
        "{title: Invented}",
        "{x_campfire_groove: Kick}",
        "{x_campfire_start_of_groove: label=\"Kick\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_end_of_groove}",
        "{x_campfire_start_of_groove: label=\"Pad\"}",
        "{x_campfire_track: pad: ~}",
        "{x_campfire_end_of_groove}",
        "{start_of_grid: Verse}",
        "| C . . . | G . . . |",
        "{end_of_grid}",
        "{start_of_grid: label=\"Chorus\"}", "{x_campfire_groove: Pad}",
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
    fun `a new groove from a starting point the song holds is a numbered copy given to the section and undone in one step`() = runTest(UnconfinedTestDispatcher()) {
        val preset = ChordProBacking.styleIn(text, "Pad")!!
        val editing = editing(groove = null, start = GrooveStart.StartingPoint(GrooveChoice(preset, origin = null, description = null), GroovePickerTab.FROM_SONGS))
        val created = editing.session.draft.current!!
        assertEquals(listOf(null, "Pad 2"), ChordProGridSections.groovesOf(created))
        assertEquals("Pad 2", editing.session.editedGroove.value)
        assertEquals(true, editing.session.undo())
        assertEquals(listOf(null, "Pad"), ChordProGridSections.groovesOf(editing.session.draft.current!!))
        assertEquals(null, editing.session.editedGroove.value)
        assertEquals(true, editing.session.redo())
        assertEquals("Pad 2", editing.session.editedGroove.value)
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
    fun `a starting point poured into the groove edited keeps its name`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(groove = "Pad")
        val kick = ChordProBacking.styleIn(text, "Kick")!!
        editing.session.pour(GrooveStart.StartingPoint(GrooveChoice(kick, origin = null, description = null), GroovePickerTab.BUILT_IN))
        val reading = BackingDraftReading(editing.session.draft.current!!)
        assertEquals(listOf(null, "Pad"), ChordProGridSections.groovesOf(reading.text))
        assertEquals(kick.tracks, reading.grooveNamed("Pad")?.tracks)
    }

    @Test
    fun `From scratch poured into the groove edited empties it and keeps its name`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(groove = "Pad")
        editing.session.pour(GrooveStart.Blank("New groove"))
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
        assertEquals("Pad", editing.session.editedGroove.value)
        assertEquals(true, editing.session.redo())
        assertEquals("Strings", editing.session.editedGroove.value)
    }

    @Test
    fun `a renamed groove’s mix follows it back and forth through the history`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(groove = "Pad")
        val player = editing.session.player
        player.updateTrackMix { with("Pad") { MUTED } }
        editing.rename(from = "Pad", name = "Strings")
        assertEquals(MUTED, player.trackMix.value.of("Strings"))
        editing.session.undo()
        assertEquals(MUTED, player.trackMix.value.of("Pad"))
        editing.session.redo()
        assertEquals(MUTED, player.trackMix.value.of("Strings"))
    }

    @Test
    fun `the sheet hears a mix of its own and puts the player’s back as it closes`() = runTest(UnconfinedTestDispatcher()) {
        val player = player()
        player.updateTrackMix { with("Pad") { MUTED } }
        val held = player.trackMix.value
        val editing = editing(groove = "Pad", player = player)
        assertEquals(BackingTrackMixes(), player.trackMix.value)
        player.updateTrackMix { with("Kick") { MUTED } }
        editing.close(writer)
        assertEquals(held, player.trackMix.value)
    }

    @Test
    fun `a write on the app’s pause is what the close then compares with`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(groove = "Pad")
        editing.rename(from = "Pad", name = "Strings")
        writer.flush()
        val paused = writer.edits.single()
        assertEquals(text, paused.fileText)
        editing.close(writer)
        val closed = writer.edits.last()
        assertEquals(paused.write(paused.fileText).let { (it as SongGrooveWrite.Write).text }, closed.fileText)
        assertEquals(SongGrooveWrite.Unchanged, closed.write(closed.fileText))
    }

    @Test
    fun `a close during the pause’s write waits for it and writes only what changed since`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(groove = "Pad")
        editing.rename(from = "Pad", name = "Strings")
        val gate = CompletableDeferred<Unit>().also { writer.gate = it }
        launch { writer.flush() }
        editing.rename(from = "Strings", name = "Keys")
        editing.close(writer)
        gate.complete(Unit)
        advanceUntilIdle()
        val (paused, closed) = writer.edits
        assertEquals((paused.write(paused.fileText) as SongGrooveWrite.Write).text, closed.fileText)
        val written = closed.write(closed.fileText) as SongGrooveWrite.Write
        assertEquals(listOf(null, "Keys"), ChordProGridSections.groovesOf(written.text))
    }

    @Test
    fun `a close during the pause’s write with nothing edited since writes nothing more`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(groove = "Pad")
        editing.rename(from = "Pad", name = "Strings")
        val gate = CompletableDeferred<Unit>().also { writer.gate = it }
        launch { writer.flush() }
        editing.close(writer)
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(SongGrooveWrite.Unchanged, writer.outcomes.last())
        assertEquals(2, writer.edits.size)
    }

    @Test
    fun `the flush stays registered until the close’s write has run`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(groove = "Pad")
        editing.rename(from = "Pad", name = "Strings")
        val gate = CompletableDeferred<Unit>().also { writer.gate = it }
        editing.close(writer)
        // Launched, not called: the flush waits for the close's write, which waits for the gate.
        launch { writer.flush() }
        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(2, writer.edits.size)
        assertEquals(1, writer.outcomes.count { it is SongGrooveWrite.Write })
        assertEquals(1, writer.outcomes.count { it == SongGrooveWrite.Unchanged })
    }

    @Test
    fun `a new groove for a sung section is written into its directive`() = runTest(UnconfinedTestDispatcher()) {
        val sung = text + "\n\n{x_campfire_over: Verse}\n[C]Words\n"
        val preset = ChordProBacking.styleIn(text, "Pad")!!
        val editing = editing(
            groove = null,
            text = sung,
            start = GrooveStart.StartingPoint(GrooveChoice(preset, origin = null, description = null), GroovePickerTab.FROM_SONGS),
            target = SongGrooveTarget(environments = emptyList(), sung = 0, timeSignature = TimeSignature.COMMON_TIME, isAutomatic = false),
        )
        assertEquals(listOf("Pad 2"), ChordProSungSections.groovesOf(editing.session.draft.current!!))
        assertEquals("Pad 2", editing.session.editedGroove.value)
    }

    @Test
    fun `a starting point poured into a song on the automatic style becomes the song’s groove`() = runTest(UnconfinedTestDispatcher()) {
        val plain = listOf("{title: Plain}", "{start_of_grid: Verse}", "| C . . . |", "{end_of_grid}").joinToString("\n")
        val pad = ChordProBacking.styleIn(text, "Pad")!!
        val editing = editing(groove = null, text = plain)
        editing.session.pour(GrooveStart.StartingPoint(GrooveChoice(pad, origin = null, description = null), GroovePickerTab.BUILT_IN))
        assertEquals("Pad", BackingDraftReading(editing.session.draft.current!!).style?.name)
    }

    @Test
    fun `a new groove given to the section keeps the groove it played in the song`() = runTest(UnconfinedTestDispatcher()) {
        val pad = ChordProBacking.styleIn(text, "Pad")!!
        val editing = editing(groove = "Pad", start = GrooveStart.StartingPoint(GrooveChoice(pad, origin = null, description = null), GroovePickerTab.FROM_SONGS))
        val created = editing.session.draft.current!!
        assertEquals(listOf(null, "Pad 2"), ChordProGridSections.groovesOf(created))
        assertEquals(pad.normalized(), BackingDraftReading(created).grooveNamed("Pad"))
    }

    @Test
    fun `a groove removed in the sheet is one undo step`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(groove = "Pad")
        editing.session.remove("Pad")
        val removed = editing.session.draft.current!!
        assertEquals(null, ChordProBacking.styleIn(removed, "Pad"))
        assertEquals(listOf(null, null), ChordProGridSections.groovesOf(removed))
        assertEquals(null, editing.session.editedGroove.value)
        assertEquals(true, editing.session.undo())
        assertEquals(text, editing.session.draft.current)
        assertEquals("Pad", editing.session.editedGroove.value)
    }

    @Test
    fun `a new groove is named for its section and its first name is one undo step with it`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(groove = null, start = GrooveStart.Blank("New groove"), sectionGrooveName = "Chorus groove")
        assertEquals("Chorus groove", editing.naming.value)
        assertEquals(listOf(null, "Chorus groove"), ChordProGridSections.groovesOf(editing.session.draft.current!!))
        editing.named("Big chorus")
        assertEquals(null, editing.naming.value)
        assertEquals(listOf(null, "Big chorus"), ChordProGridSections.groovesOf(editing.session.draft.current!!))
        assertEquals("Big chorus", editing.session.editedGroove.value)
        assertEquals(true, editing.session.undo())
        assertEquals(text, editing.session.draft.current)
    }

    @Test
    fun `a new groove kept under its offered name and one that becomes the song’s take the starting point’s name`() = runTest(UnconfinedTestDispatcher()) {
        val kept = editing(groove = null, start = GrooveStart.Blank("New groove"), sectionGrooveName = "Chorus groove")
        kept.named(null)
        assertEquals(listOf(null, "Chorus groove"), ChordProGridSections.groovesOf(kept.session.draft.current!!))
        val plain = listOf("{title: Plain}", "{start_of_grid: Verse}", "| C . . . |", "{end_of_grid}").joinToString("\n")
        val songs = editing(groove = null, text = plain, start = GrooveStart.Blank("New groove"), isAutomatic = true, sectionGrooveName = "Verse groove")
        assertEquals("New groove", BackingDraftReading(songs.session.draft.current!!).style?.name)
        assertEquals("New groove", songs.naming.value)
    }

    @Test
    fun `a sheet opened over the song’s backing playing takes it over from the next bar line`() = runTest(UnconfinedTestDispatcher()) {
        val player = songPlayingFromItsChorus(text)
        editing(groove = "Pad", player = player)
        assertEquals(1, metronome.starts.size)
        // The sheet's loop comes in at the next bar line; a request of the same text after it is an update of the loop
        // the engine is already waiting to play, which leaves the wait as it is.
        assertEquals(1, metronome.updates.count { (_, fromNextBar) -> fromNextBar })
        val taken = metronome.updates.last().first
        assertEquals(1, taken.accompaniment?.bars)
        assertEquals(false, taken.accompaniment?.isPlayedOnce)
        assertEquals(true, player.isPlaying.value)
    }

    @Test
    fun `a new groove started over the automatic song’s backing playing goes on in the new groove`() = runTest(UnconfinedTestDispatcher()) {
        val plain = listOf("{title: Plain}", "{start_of_grid: Verse}", "| C . . . |", "{end_of_grid}").joinToString("\n")
        val player = songPlayingFromItsChorus(plain)
        val pad = ChordProBacking.styleIn(text, "Pad")!!
        val start = GrooveStart.StartingPoint(GrooveChoice(pad, origin = null, description = null), GroovePickerTab.BUILT_IN)
        editing(groove = null, text = plain, start = start, isAutomatic = true, player = player)
        assertEquals(1, metronome.starts.size)
        assertEquals(true, player.isPlaying.value)
        assertEquals(1, metronome.updates.last().first.accompaniment?.tracks?.size, "The loop handed over is not the new groove's, a pad alone.")
    }

    /** A player playing the song [text] once from a later bar, as its page plays it, then handed over ([BackingPlayer.takeOver]). */
    private fun TestScope.songPlayingFromItsChorus(text: String) = player().also { player ->
        player.start(SongBackingPlayback.sourceOf(text, songPlayback), startBar = 0, isPlayedOnce = true, isTrackMixed = false)
        player.takeOver()
    }

    private fun TestScope.editing(groove: String?, text: String = this@SongGrooveEditingTest.text, start: GrooveStart? = null, isAutomatic: Boolean = false, target: SongGrooveTarget? = null, player: BackingPlayer? = null, sectionGrooveName: String? = null) = SongGrooveEditing(
        scope = backgroundScope,
        fileName = "song.cho",
        fileText = text,
        playback = songPlayback,
        builtIns = emptyList(),
        player = player ?: player(),
        groove = groove,
        target = target ?: SongGrooveTarget(environments = listOf(1), sung = null, timeSignature = TimeSignature.COMMON_TIME, isAutomatic = isAutomatic),
        startingPoint = start,
        sectionGrooveName = sectionGrooveName,
    ).also {
        writer.scope = backgroundScope
        it.start(writer)
    }

    private val songPlayback = SongPlayback(
        transposition = 0,
        capo = EffectiveCapo(fret = 0, songFret = 0),
        tempo = EffectiveTempo(bpm = 140, source = EffectiveTempo.Source.LIBRARY_OVERRIDE, songBpm = 90),
    )

    private fun TestScope.player() = BackingPlayer(
        scope = backgroundScope,
        metronome = metronome,
        userPreferences = MutableStateFlow(testPreferences()),
        mixer = MutableStateFlow(BackingMixer()),
        clickPattern = { MetronomePattern(bpm = 100) },
        isClickOfItsOwn = { true },
        beatLevelsOf = { it.defaultBeatLevels() },
        arrangingDispatcher = UnconfinedTestDispatcher(testScheduler),
        arrange = ::backingLoopOf,
        onNothingToPlay = {},
    )

    /**
     * Writes nothing, keeping each edit it is handed and the flush the sheet registered for the app's pause; where [gate] is
     * set, each write waits for it before answering, as a write of the file takes its time.
     */
    private class RecordingWriter : SongGrooveWriter {
        val edits = mutableListOf<SongGrooveEdit>()
        lateinit var scope: CoroutineScope
        var gate: CompletableDeferred<Unit>? = null
        private val flushes = mutableListOf<suspend () -> Unit>()

        val outcomes get() = edits.map { it.write(it.fileText) }

        override suspend fun writeEdited(edit: SongGrooveEdit): String? {
            edits += edit
            gate?.await()
            return (edit.write(edit.fileText) as? SongGrooveWrite.Write)?.text
        }

        override fun launch(write: suspend () -> Unit) {
            scope.launch { write() }
        }

        override fun whileOpen(flush: suspend () -> Unit): () -> Unit {
            flushes += flush
            return { flushes -= flush }
        }

        suspend fun flush() = flushes.toList().forEach { it() }
    }

    private companion object {
        val MUTED = BackingTrackMix(listOf(BackingTrackLevel(isMuted = true)))
    }
}
