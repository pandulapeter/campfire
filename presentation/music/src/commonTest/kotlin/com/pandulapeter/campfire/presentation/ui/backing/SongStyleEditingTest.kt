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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.metronome.ClickDecisions
import com.pandulapeter.campfire.presentation.ui.metronome.RecordingMetronome
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SongStyleEditingTest {

    private val metronome = RecordingMetronome()
    private val writer = SilentWriter()

    private val text = listOf(
        "{title: Invented}",
        "{x_campfire_style: Kick}",
        "{x_campfire_start_of_style: label=\"Kick\"}",
        "{x_campfire_track: kick: x . x .}",
        "{x_campfire_end_of_style}",
        "{x_campfire_start_of_style: label=\"Pad\"}",
        "{x_campfire_track: pad: ~}",
        "{x_campfire_end_of_style}",
        "{start_of_grid: Verse}",
        "| C . . . | G . . . |",
        "{end_of_grid}",
        "{start_of_grid: label=\"Chorus\"}", "{x_campfire_style: Pad}",
        "| F . . . |",
        "{end_of_grid}",
    ).joinToString("\n")

    @Test
    fun `the sheet loops only the plays of the style it opened on at the song’s tempo on this device`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(styleName = "Pad")
        editing.session.toggle()
        val started = metronome.starts.single()
        assertEquals(1, started.accompaniment?.bars)
        assertEquals(140, started.bpm)
    }

    @Test
    fun `another style picked for editing moves the loop to its plays from the next beat`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(styleName = "Pad")
        editing.session.toggle()
        editing.session.edit(null)
        val (pattern, fromNextBar) = metronome.updates.single()
        assertEquals(false, fromNextBar)
        assertEquals(2, pattern.accompaniment?.bars)
        assertEquals(140, pattern.bpm)
    }

    @Test
    fun `the song’s style named for editing is edited as the song’s`() = runTest(UnconfinedTestDispatcher()) {
        assertEquals(null, editing(styleName = "Kick").session.editedStyleName.value)
    }

    @Test
    fun `a new style from a starting point the song holds is a numbered copy given to the section and undone in one step`() = runTest(UnconfinedTestDispatcher()) {
        val preset = ChordProBacking.styleIn(text, "Pad")!!
        val editing = editing(styleName = null, start = StyleStart.StartingPoint(StyleChoice(preset, origin = null, description = null), StylePickerTab.FROM_SONGS))
        val created = editing.session.draft.current!!
        assertEquals(listOf(null, "Pad 2"), ChordProGridSections.stylesOf(created))
        assertEquals("Pad 2", editing.session.editedStyleName.value)
        assertEquals(true, editing.session.undo())
        assertEquals(listOf(null, "Pad"), ChordProGridSections.stylesOf(editing.session.draft.current!!))
        assertEquals(null, editing.session.editedStyleName.value)
        assertEquals(true, editing.session.redo())
        assertEquals("Pad 2", editing.session.editedStyleName.value)
    }

    @Test
    fun `a new style of a song playing the automatic style becomes the song’s`() = runTest(UnconfinedTestDispatcher()) {
        val plain = listOf("{title: Plain}", "{start_of_grid: Verse}", "| C . . . |", "{end_of_grid}").joinToString("\n")
        val editing = editing(styleName = null, text = plain, start = StyleStart.Blank, isAutomatic = true)
        val reading = BackingDraftReading(editing.session.draft.current!!)
        assertEquals("Main style", reading.style?.name)
        assertEquals(listOf(null), ChordProGridSections.stylesOf(reading.text))
    }

    @Test
    fun `a new blank style made for a song that has one is an extra style held by it and played nowhere`() = runTest(UnconfinedTestDispatcher()) {
        val song = SongStyleTarget(environments = emptyList(), sung = null, timeSignature = TimeSignature.COMMON_TIME, isAutomatic = false)
        val editing = editing(styleName = null, start = StyleStart.Blank, target = song)
        val reading = BackingDraftReading(editing.session.draft.current!!)
        assertEquals(setOf("Kick", "Pad", "Extra style"), reading.heldStyles.map { it.name }.toSet())
        assertEquals("Kick", reading.style?.name)
        assertEquals(listOf(null, "Pad"), ChordProGridSections.stylesOf(reading.text))
        assertEquals("Extra style", editing.session.editedStyleName.value)
        assertEquals(true, editing.session.undo())
        assertEquals(text, editing.session.draft.current)
    }

    @Test
    fun `a starting point poured into the style edited keeps its name`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(styleName = "Pad")
        val kick = ChordProBacking.styleIn(text, "Kick")!!
        editing.session.pour(StyleStart.StartingPoint(StyleChoice(kick, origin = null, description = null), StylePickerTab.BUILT_IN), mainName = "Main style")
        val reading = BackingDraftReading(editing.session.draft.current!!)
        assertEquals(listOf(null, "Pad"), ChordProGridSections.stylesOf(reading.text))
        assertEquals(kick.tracks, reading.styleNamed("Pad")?.tracks)
    }

    @Test
    fun `From scratch poured into the style edited empties it and keeps its name`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(styleName = "Pad")
        editing.session.pour(StyleStart.Blank, mainName = "Main style")
        val reading = BackingDraftReading(editing.session.draft.current!!)
        assertEquals(listOf(null, "Pad"), ChordProGridSections.stylesOf(reading.text))
        assertEquals(emptyList(), reading.styleNamed("Pad")?.tracks)
        assertEquals("Pad", editing.session.editedStyleName.value)
    }

    @Test
    fun `a style renamed stays the one edited and is named back by one undo`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(styleName = "Pad")
        assertEquals(false, editing.canRename("Pad", "Kick"))
        editing.rename(from = "Pad", name = "Strings")
        assertEquals("Strings", editing.session.editedStyleName.value)
        assertEquals(listOf(null, "Strings"), ChordProGridSections.stylesOf(editing.session.draft.current!!))
        assertEquals(true, editing.session.undo())
        assertEquals(listOf(null, "Pad"), ChordProGridSections.stylesOf(editing.session.draft.current!!))
        assertEquals("Pad", editing.session.editedStyleName.value)
        assertEquals(true, editing.session.redo())
        assertEquals("Strings", editing.session.editedStyleName.value)
    }

    @Test
    fun `a renamed style’s mix follows it back and forth through the history`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(styleName = "Pad")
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
        val editing = editing(styleName = "Pad", player = player)
        assertEquals(BackingTrackMixes(), player.trackMix.value)
        player.updateTrackMix { with("Kick") { MUTED } }
        editing.close(writer)
        assertEquals(held, player.trackMix.value)
    }

    @Test
    fun `a new style for a sung section is written into its directive`() = runTest(UnconfinedTestDispatcher()) {
        val sung = text + "\n\n{x_campfire_over: Verse}\n[C]Words\n"
        val preset = ChordProBacking.styleIn(text, "Pad")!!
        val editing = editing(
            styleName = null,
            text = sung,
            start = StyleStart.StartingPoint(StyleChoice(preset, origin = null, description = null), StylePickerTab.FROM_SONGS),
            target = SongStyleTarget(environments = emptyList(), sung = 0, timeSignature = TimeSignature.COMMON_TIME, isAutomatic = false),
        )
        assertEquals(listOf("Pad 2"), ChordProSungSections.stylesOf(editing.session.draft.current!!))
        assertEquals("Pad 2", editing.session.editedStyleName.value)
    }

    @Test
    fun `a new style for an ABC tune is written as the style line of its block`() = runTest(UnconfinedTestDispatcher()) {
        val tuned = text + "\n\n{start_of_abc}\nX:1\nM:4/4\nK:C\nCDEF|\n{end_of_abc}\n"
        val preset = ChordProBacking.styleIn(text, "Pad")!!
        val editing = editing(
            styleName = null,
            text = tuned,
            start = StyleStart.StartingPoint(StyleChoice(preset, origin = null, description = null), StylePickerTab.FROM_SONGS),
            target = SongStyleTarget(environments = emptyList(), sung = null, timeSignature = TimeSignature.COMMON_TIME, isAutomatic = false, tune = 0),
        )
        assertEquals(listOf("Pad 2"), ChordProTunes.stylesOf(editing.session.draft.current!!))
        assertEquals("Pad 2", editing.session.editedStyleName.value)
    }

    @Test
    fun `a new style for a tab is written as the style line of its block and never becomes the song’s`() = runTest(UnconfinedTestDispatcher()) {
        val plain = listOf("{title: Plain}", "{start_of_tab: Riff}", "e|-0-|", "{end_of_tab}").joinToString("\n")
        val editing = editing(
            styleName = null,
            text = plain,
            start = StyleStart.Blank,
            target = SongStyleTarget(environments = emptyList(), sung = null, timeSignature = TimeSignature.COMMON_TIME, isAutomatic = true, tabs = listOf(0)),
            sectionStyleName = "Riff style",
        )
        val written = editing.session.draft.current!!
        val tab = ChordProParser.parse(written).blocks.flatMap { (it as? ChordProBlock.Section)?.lines.orEmpty() }.filterIsInstance<ChordProLine.Tab>().first()
        assertEquals("Riff style", tab.style)
        assertNull(BackingDraftReading(written).style)
        assertEquals("Riff style", editing.session.editedStyleName.value)
    }

    @Test
    fun `a starting point poured into a song on the automatic style becomes the song’s main style`() = runTest(UnconfinedTestDispatcher()) {
        val plain = listOf("{title: Plain}", "{start_of_grid: Verse}", "| C . . . |", "{end_of_grid}").joinToString("\n")
        val pad = ChordProBacking.styleIn(text, "Pad")!!
        val editing = editing(styleName = null, text = plain)
        editing.session.pour(StyleStart.StartingPoint(StyleChoice(pad, origin = null, description = null), StylePickerTab.BUILT_IN), mainName = "Main style")
        val reading = BackingDraftReading(editing.session.draft.current!!)
        assertEquals("Main style", reading.style?.name)
        assertEquals(pad.tracks, reading.style?.tracks)
    }

    @Test
    fun `a new style given to the section keeps the style it played in the song`() = runTest(UnconfinedTestDispatcher()) {
        val pad = ChordProBacking.styleIn(text, "Pad")!!
        val editing = editing(styleName = "Pad", start = StyleStart.StartingPoint(StyleChoice(pad, origin = null, description = null), StylePickerTab.FROM_SONGS))
        val created = editing.session.draft.current!!
        assertEquals(listOf(null, "Pad 2"), ChordProGridSections.stylesOf(created))
        assertEquals(pad.normalized(), BackingDraftReading(created).styleNamed("Pad"))
    }

    @Test
    fun `a style removed in the sheet is one undo step`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(styleName = "Pad")
        editing.session.remove("Pad")
        val removed = editing.session.draft.current!!
        assertEquals(null, ChordProBacking.styleIn(removed, "Pad"))
        assertEquals(listOf(null, null), ChordProGridSections.stylesOf(removed))
        assertEquals(null, editing.session.editedStyleName.value)
        assertEquals(true, editing.session.undo())
        assertEquals(text, editing.session.draft.current)
        assertEquals("Pad", editing.session.editedStyleName.value)
    }

    @Test
    fun `a new style is named for its section and its first name is one undo step with it`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(styleName = null, start = StyleStart.Blank, sectionStyleName = "Chorus style")
        assertEquals("Chorus style", editing.naming.value)
        assertEquals(listOf(null, "Chorus style"), ChordProGridSections.stylesOf(editing.session.draft.current!!))
        editing.named("Big chorus")
        assertEquals(null, editing.naming.value)
        assertEquals(listOf(null, "Big chorus"), ChordProGridSections.stylesOf(editing.session.draft.current!!))
        assertEquals("Big chorus", editing.session.editedStyleName.value)
        assertEquals(true, editing.session.undo())
        assertEquals(text, editing.session.draft.current)
    }

    @Test
    fun `a new style kept under its offered name keeps it and one that becomes the song’s is its main style`() = runTest(UnconfinedTestDispatcher()) {
        val kept = editing(styleName = null, start = StyleStart.Blank, sectionStyleName = "Chorus style")
        kept.named(null)
        assertEquals(listOf(null, "Chorus style"), ChordProGridSections.stylesOf(kept.session.draft.current!!))
        val plain = listOf("{title: Plain}", "{start_of_grid: Verse}", "| C . . . |", "{end_of_grid}").joinToString("\n")
        val songs = editing(styleName = null, text = plain, start = StyleStart.Blank, isAutomatic = true, sectionStyleName = "Verse style")
        assertEquals("Main style", BackingDraftReading(songs.session.draft.current!!).style?.name)
        assertEquals("Main style", songs.naming.value)
    }

    @Test
    fun `a starting point that becomes the song’s style is named its main style`() = runTest(UnconfinedTestDispatcher()) {
        val plain = listOf("{title: Plain}", "{start_of_grid: Verse}", "| C . . . |", "{end_of_grid}").joinToString("\n")
        val pad = ChordProBacking.styleIn(text, "Pad")!!
        val editing = editing(styleName = null, text = plain, start = StyleStart.StartingPoint(StyleChoice(pad, origin = null, description = null), StylePickerTab.FROM_SONGS), isAutomatic = true)
        assertEquals("Main style", BackingDraftReading(editing.session.draft.current!!).style?.name)
    }

    @Test
    fun `a style duplicated is a numbered copy in full that nothing plays and is edited next`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(styleName = "Pad")
        editing.duplicate("Pad")
        val reading = BackingDraftReading(editing.session.draft.current!!)
        assertEquals(listOf("Kick", "Pad", "Pad 2"), ChordProBacking.stylesIn(reading.text).map { it.name })
        assertEquals(reading.styleNamed("Pad")?.tracks, reading.styleNamed("Pad 2")?.tracks)
        assertEquals(listOf(null, "Pad"), ChordProGridSections.stylesOf(reading.text))
        assertEquals("Kick", reading.style?.name)
        assertEquals("Pad 2", editing.session.editedStyleName.value)
        assertEquals("Pad 2", editing.naming.value)
        // The copy is defined at the top with the other styles, before the first section.
        val lines = reading.text.lines()
        assertTrue(lines.indexOf("{x_campfire_start_of_style: label=\"Pad 2\"}") < lines.indexOf("{start_of_grid: Verse}"))
    }

    @Test
    fun `a style duplicated and named is undone in one step and redone with its name`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(styleName = "Pad")
        editing.duplicate("Pad")
        editing.named("Soft pad")
        assertEquals("Soft pad", editing.session.editedStyleName.value)
        assertNull(editing.naming.value)
        assertEquals(true, editing.session.undo())
        assertEquals(text, editing.session.draft.current)
        assertEquals("Pad", editing.session.editedStyleName.value)
        assertEquals(true, editing.session.redo())
        assertEquals(listOf("Kick", "Pad", "Soft pad"), ChordProBacking.stylesIn(editing.session.draft.current!!).map { it.name })
    }

    @Test
    fun `the copies of one style count on rather than stacking numbers`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(styleName = "Pad")
        editing.duplicate("Pad")
        editing.named(null)
        editing.duplicate("Pad")
        editing.named(null)
        editing.duplicate("Pad 2")
        editing.named(null)
        assertEquals(listOf("Kick", "Pad", "Pad 2", "Pad 3", "Pad 4"), ChordProBacking.stylesIn(editing.session.draft.current!!).map { it.name })
    }

    @Test
    fun `the song’s own style duplicated leaves the song playing the original`() = runTest(UnconfinedTestDispatcher()) {
        val editing = editing(styleName = null)
        editing.duplicate("Kick")
        val reading = BackingDraftReading(editing.session.draft.current!!)
        assertEquals("Kick", reading.style?.name)
        assertEquals(reading.styleNamed("Kick")?.tracks, reading.styleNamed("Kick 2")?.tracks)
        assertEquals("Kick 2", editing.session.editedStyleName.value)
    }

    @Test
    fun `a style duplicated keeps the tracks put aside in its block`() = runTest(UnconfinedTestDispatcher()) {
        val aside = text.replace("{x_campfire_track: pad: ~}", "{x_campfire_track: pad: ~}\n# {x_campfire_track: bass: R . 5 .}")
        val editing = editing(styleName = "Pad", text = aside)
        editing.duplicate("Pad")
        val copy = ChordProBacking.styleIn(editing.session.draft.current!!, "Pad 2")!!
        assertEquals(listOf("# {x_campfire_track: bass: R . 5 .}"), copy.otherLines)
        assertEquals(ChordProBacking.styleIn(aside, "Pad"), ChordProBacking.styleIn(editing.session.draft.current!!, "Pad"))
    }

    private fun TestScope.editing(styleName: String?, text: String = this@SongStyleEditingTest.text, start: StyleStart? = null, isAutomatic: Boolean = false, target: SongStyleTarget? = null, player: BackingPlayer? = null, sectionStyleName: String? = null) = SongStyleEditing(
        scope = backgroundScope,
        fileName = "song.cho",
        fileText = text,
        playback = songPlayback,
        builtIns = emptyList(),
        player = player ?: player(),
        styleName = styleName,
        target = target ?: SongStyleTarget(environments = listOf(1), sung = null, timeSignature = TimeSignature.COMMON_TIME, isAutomatic = isAutomatic),
        startingPoint = start,
        names = NewStyleNames(main = "Main style", section = sectionStyleName, extra = "Extra style"),
        tabs = null,
        tunes = emptyMap(),
    ).also {
        writer.scope = backgroundScope
        it.start()
    }

    private val songPlayback = SongPlayback(
        transposition = 0,
        capo = EffectiveCapo(fret = 0, songFret = 0),
        tempo = EffectiveTempo(bpm = 140, source = EffectiveTempo.Source.LIBRARY_OVERRIDE, songBpm = 90),
    )

    private fun TestScope.player() = BackingPlayer(
        scope = backgroundScope,
        metronome = metronome,
        clickDecisions = ClickDecisions(backgroundScope, metronome),
        userPreferences = MutableStateFlow(testPreferences()),
        mixer = MutableStateFlow(BackingMixer()),
        clickPattern = { MetronomePattern(bpm = 100) },
        isClickOfItsOwn = { true },
        beatLevelsOf = { it.defaultBeatLevels() },
        arrangingDispatcher = UnconfinedTestDispatcher(testScheduler),
        arrange = ::backingLoopOf,
        onNothingToPlay = {},
    )

    /** Writes nothing. */
    private class SilentWriter : SongStyleWriter {
        lateinit var scope: CoroutineScope

        override suspend fun writeEdited(edit: SongStyleEdit): String? = null

        override fun launch(write: suspend () -> Unit) {
            scope.launch { write() }
        }
    }

    private companion object {
        val MUTED = BackingTrackMix(listOf(BackingTrackLevel(isMuted = true)))
    }
}
