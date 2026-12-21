/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs

import com.pandulapeter.campfire.presentation.ui.dialogs.about.openSourceComponents
import com.pandulapeter.campfire.presentation.ui.dialogs.lookup.filledForm
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.chordpro.model.Chord
import com.pandulapeter.campfire.presentation.ui.chords.model.SongChord
import kotlin.test.Test
import kotlin.test.assertEquals

class DialogStackTest {

    @Test
    fun `a dialog stacks over the one it is opened from`() {
        assertEquals(listOf(info, cover), nextUnderlyingDialogs(openDialogs = listOf(info, cover), next = remove))
        assertEquals(listOf(info, form), nextUnderlyingDialogs(openDialogs = listOf(info, form), next = lookup))
        val attachments = DialogType.SongAttachments(song = song, attachments = emptyList(), target = file)
        assertEquals(listOf(info), nextUnderlyingDialogs(openDialogs = listOf(info), next = attachments))
    }

    @Test
    fun `a dialog in the place of an open one goes back to it - closing everything above it`() {
        val filledForm = form.copy(draft = emptyMap())

        assertEquals(listOf(info), nextUnderlyingDialogs(openDialogs = listOf(info, form, lookup), next = filledForm))
        assertEquals(emptyList(), nextUnderlyingDialogs(openDialogs = listOf(info, form, lookup), next = info))
    }

    @Test
    fun `an editor of the song info sheet replaces another one rather than stacking over it`() {
        assertEquals(listOf(info), nextUnderlyingDialogs(openDialogs = listOf(info, form), next = DialogType.SongTags(song = song, target = file)))
    }

    @Test
    fun `a dialog about another text or about nothing that is open or replaces the stack`() {
        val draftLookup = lookup.copy(target = SongEditTarget.EditorDraft(song.fileName, editorKey = "editor"))

        assertEquals(emptyList(), nextUnderlyingDialogs(openDialogs = listOf(info, form), next = draftLookup))
        assertEquals(emptyList(), nextUnderlyingDialogs(openDialogs = listOf(info, form), next = DialogType.ConfirmExit))
        assertEquals(emptyList(), nextUnderlyingDialogs(openDialogs = listOf(info, form), next = null))
    }

    @Test
    fun `a scale stacks over the chord sheet it is suggested in and a chord over the scale sheet it is in`() {
        val chordReference = DialogType.ChordReference(SongChord(name = "C", chord = Chord(root = 0, intervals = listOf(0, 4, 7))))
        val chordShape = DialogType.ChordShape(song = song, setlistFileName = null, chordName = "C")
        val scale = DialogType.Scale(scaleId = "mixolydian", rootName = "C")

        assertEquals(listOf(chordShape), nextUnderlyingDialogs(openDialogs = listOf(chordShape), next = scale))
        assertEquals(listOf(chordReference), nextUnderlyingDialogs(openDialogs = listOf(chordReference), next = scale))
        assertEquals(listOf(chordShape, scale), nextUnderlyingDialogs(openDialogs = listOf(chordShape, scale), next = chordReference))
        assertEquals(emptyList(), nextUnderlyingDialogs(openDialogs = listOf(scale, chordReference), next = scale.copy(scaleId = "dorian")))
        assertEquals(emptyList(), nextUnderlyingDialogs(openDialogs = listOf(info), next = scale))
    }

    @Test
    fun `the choices the Preferences sheet’s chips open stack over it and replace anything else`() {
        val preferences = DialogType.Preferences(PreferencesContext.SONG_DETAILS, PreferencesPage.SONG)
        listOf(DialogType.Notation, DialogType.AppLanguage, DialogType.Instrument, DialogType.Tuning).forEach { choice ->
            assertEquals(listOf(preferences), nextUnderlyingDialogs(openDialogs = listOf(preferences), next = choice))
            assertEquals(emptyList(), nextUnderlyingDialogs(openDialogs = listOf(info), next = choice))
        }
    }

    @Test
    fun `the tuner stacks over a song’s Playing and Tempo sheets and the instrument’s choices over the tuner alone`() {
        val playing = DialogType.Playing(song = song, setlistFileName = null)
        val tempo = DialogType.Tempo(song = song, setlistFileName = null)
        assertEquals(listOf(playing), nextUnderlyingDialogs(openDialogs = listOf(playing), next = DialogType.Tuner))
        assertEquals(listOf(tempo), nextUnderlyingDialogs(openDialogs = listOf(tempo), next = DialogType.Tuner))
        listOf(DialogType.Instrument, DialogType.Tuning, DialogType.Notation).forEach { choice ->
            assertEquals(emptyList(), nextUnderlyingDialogs(openDialogs = listOf(playing), next = choice))
        }
        listOf(DialogType.Instrument, DialogType.Tuning).forEach { choice ->
            assertEquals(listOf(playing, DialogType.Tuner), nextUnderlyingDialogs(openDialogs = listOf(playing, DialogType.Tuner), next = choice))
        }
        assertEquals(emptyList(), nextUnderlyingDialogs(openDialogs = listOf(DialogType.Tuner), next = DialogType.Notation))
        assertEquals(emptyList(), nextUnderlyingDialogs(openDialogs = listOf(info), next = DialogType.Tuner))
    }

    @Test
    fun `the instrument’s choices stack over a scale and take each other’s place there`() {
        val scale = DialogType.Scale(scaleId = "mixolydian", rootName = "C", hasInstrumentPill = true)
        listOf(DialogType.Instrument, DialogType.Tuning).forEach { choice ->
            assertEquals(listOf(scale), nextUnderlyingDialogs(openDialogs = listOf(scale), next = choice))
        }
        assertEquals(listOf(scale), nextUnderlyingDialogs(openDialogs = listOf(scale, DialogType.Instrument), next = DialogType.Tuning))
    }

    @Test
    fun `an open-source license stacks over the list of them`() {
        val license = DialogType.OpenSourceLicense(componentName = openSourceComponents.first().name, texts = null)

        assertEquals(listOf(DialogType.OpenSourceLicenses), nextUnderlyingDialogs(openDialogs = listOf(DialogType.OpenSourceLicenses), next = license))
        assertEquals(emptyList(), nextUnderlyingDialogs(openDialogs = listOf(DialogType.WhatsNew), next = license))
    }

    @Test
    fun `a dialog’s place hashes the same in every process`() {
        assertEquals("NewSong".hashCode(), DialogType.NewSong.slotKey.hashCode())
        assertEquals(("SongMetadata" to file).hashCode(), form.slotKey.hashCode())
    }

    private val song = Song(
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
    )
    private val file = SongEditTarget.File(song.fileName)
    private val info = DialogType.SongInfo(song = song, target = file)
    private val form = DialogType.SongMetadata(song = song, values = emptyMap(), target = file)
    private val lookup = DialogType.SongDetailsLookup(song = song, target = file, values = emptyMap(), draft = emptyMap(), formFillCount = 0)
    private val cover = DialogType.CoverArtSearch(song = song, target = file)
    private val remove = DialogType.RemoveSongCoverArt(song = song, target = file)
}
