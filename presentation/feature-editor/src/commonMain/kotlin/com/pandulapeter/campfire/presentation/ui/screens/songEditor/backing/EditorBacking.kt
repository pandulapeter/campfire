/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing

import androidx.compose.foundation.ScrollState
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.EditorField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.ChordProSummaryCache
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.grid.ChordProChartFromChords
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.NewGridSection
import com.pandulapeter.campfire.chordpro.grid.SungSection
import com.pandulapeter.campfire.data.model.groove.StoredBackingDraft
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraft
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.BuiltInBackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingText
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.backing.SongGridGroove
import com.pandulapeter.campfire.presentation.ui.backing.songGridBackingOf
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGrooveOpener
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGrooveOpening
import com.pandulapeter.campfire.presentation.ui.songBacking.SongGroovePick
import com.pandulapeter.campfire.presentation.ui.songBacking.pickOf
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace

/**
 * The editor's Visual pane as the editor keeps it while its panes change places: the [session] editing and playing
 * the field's text through [field] (one draft, the field's, and one undo history, the field's), where the page was
 * scrolled to, Chart from chords' sheet while it is open, and what takes the focus as a line of the pane stops being
 * typed into ([typingEndFocus], the editor's own target, so its keys are heard again). The song's backing as song details
 * plays it and the sheets of its grooves are [songControls]'s, over the field ([grooveWrites]): the Preview's section chips
 * and the Visual pane's groove pills open the same sheets ([SongGrooveOpener]).
 */
@Stable
internal class EditorBacking(
    private val editorField: EditorField,
    val field: EditorBackingField,
    val session: BackingSession,
    private val builtIns: List<Pair<String, BackingStyle>>,
    val typingEndFocus: FocusRequester,
    private val chartFromChordsAsked: MutableState<Boolean>,
    val songControls: SongBackingControls,
    val grooveWrites: EditorGrooveWrites,
    val fileName: String,
    val grooves: BackingGrooves,
    val controller: MetronomeController,
) : SongGrooveOpener {
    val scrollState = ScrollState(0)

    private var isChartFromChordsOffered = false

    /** The sections Chart from chords' sheet charts while it is open ([openChartFromChords]), null while it is not. */
    var chartFromChords by mutableStateOf<List<SungSection>?>(null)
        private set

    private var historyMovesFollowed = editorField.historyMoves

    /**
     * Makes the draft what the field holds now, heard from the next beat where it changed, the session's mix kept in step
     * with the tracks where the field got there by its Undo or Redo ([EditorField.historyMoves]), never by typing.
     */
    fun follow(text: String) {
        val isHistoryMove = editorField.historyMoves != historyMovesFollowed
        historyMovesFollowed = editorField.historyMoves
        session.follow(field.draftTextOf(text), isHistoryMove)
    }

    /** The song as the field holds it, played as written: no transposition, its own capo, its own tempo. */
    fun playbackOf(text: String): SongPlayback {
        val reading = BackingDraftReading(text)
        val capo = reading.song.metadata.capo ?: 0
        return SongPlayback(
            transposition = 0,
            capo = EffectiveCapo(fret = capo, songFret = capo),
            tempo = EffectiveTempo(bpm = reading.tempo, source = EffectiveTempo.Source.FILE, songBpm = reading.tempo),
        )
    }

    override fun openGrooves(place: BackingPlace) {
        val text = grooveWrites.fileText()
        val pick = songGridBackingOf(BackingDraftReading(text).song, text, builtIns)?.pickOf(fileName, text, place, playbackOf(text)) ?: return
        // Edited in place, the section's groove is the one shown as its grooves open.
        if (songControls.inPlace != null) session.edit(pick.groove.name.takeUnless { it == session.draft.current?.let(session.draft::readingOf)?.style?.name })
        songControls.pick = pick
    }

    override fun editGroovesInPlace(editor: ((SongGrooveOpening) -> Unit)?) {
        songControls.inPlace = editor
    }

    override fun openSongGroove(groove: String?) {
        songControls.openGrooveSheet(SongGrooveOpening(songPick(), groove = groove, start = null))
    }

    override fun startSongGroove() {
        songControls.startFrom = songPick()
    }

    /** The song itself as the sheets' section: a groove made for it is the song's, or held by the song alone. */
    private fun songPick(): SongGroovePick {
        val text = grooveWrites.fileText()
        // The song's groove as the pane names it: a built-in the file names by its id alone is a copy in the draft.
        val style = session.draft.current?.let(session.draft::readingOf)?.style
        return SongGroovePick(
            fileName = fileName,
            text = text,
            place = BackingPlace.Grids(emptyList()),
            groove = SongGridGroove(name = style?.name, isOwn = false, style = style, origin = null),
            timeSignature = BackingDraftReading(text).timeSignature,
            playback = playbackOf(text),
            gridGroove = null,
        )
    }

    /** Notes the first time this editor offers Chart from chords, so that the offer is counted once, not per pane shown. */
    fun noteChartFromChordsOffered() {
        if (isChartFromChordsOffered) return
        isChartFromChordsOffered = true
        println("Chart from chords offered")
    }

    /**
     * Whether the editor was opened to make a chart of the song's chords (the Tempo sheet's offer), true once: the request
     * is taken back as it is read, and held across a rotation or a process restore, so the sheet is never opened again.
     */
    fun takeChartFromChordsRequest() = chartFromChordsAsked.value.also { chartFromChordsAsked.value = false }

    /** Opens Chart from chords' sheet on [sections], the song's sung ones ([chartFromChordsSectionsOf]). */
    fun openChartFromChords(sections: List<SungSection>) {
        println("Chart from chords opened")
        chartFromChords = sections
    }

    /**
     * Chart from chords' Create: [chart] above the song's first section, or, where [sungBy] names the sections (by their
     * index among the sheet's) each grid is sung over, the grids hidden, each before the first of its sections. One undo
     * step of the field. [beatsPerChord] only names the sheet's choice in the breadcrumb.
     */
    fun createChart(chart: List<NewGridSection>, sungBy: List<List<Int>>?, beatsPerChord: Int) {
        val sections = chartFromChords ?: return
        chartFromChords = null
        if (chart.isEmpty()) return
        println(
            if (sungBy == null) {
                "Chart from chords created shown: ${chart.size} sections, $beatsPerChord beats per chord"
            } else {
                "Chart from chords created hidden: ${chart.size} grids, ${sungBy.sumOf { it.size }} sections, $beatsPerChord beats per chord"
            },
        )
        session.draft.update { text ->
            sungBy?.let { SongBackingText.openedTextWithHiddenChart(text, builtIns, sections, chart, it) }
                ?: SongBackingText.openedTextOf(text, builtIns, chart)
        }?.let(session::heard)
    }

    /** Chart from chords put away without Create: the song keeps no grid, and the offer stays over its chart. */
    fun skipChart() {
        if (chartFromChords == null) return
        println("Chart from chords skipped")
        chartFromChords = null
    }
}

/**
 * The sections Chart from chords would chart of the draft [reading]: its sung sections where it has chords and no grid
 * yet, else null, and the pane offers nothing.
 */
internal fun chartFromChordsSectionsOf(reading: BackingDraftReading): List<SungSection>? =
    if (ChordProGridSections.sectionsOf(reading.text).isNotEmpty()) {
        null
    } else {
        ChordProChartFromChords.sungSectionsOf(reading.song).takeIf { it.isNotEmpty() }
    }

/**
 * The editor's Visual pane over [editorField], whose [text] it follows, null until the built-in grooves have been
 * read, which the draft opens a built-in named by its id alone as a copy of; Chart from chords opened once where
 * [opensChartFromChords] ([EditorBacking.takeChartFromChordsRequest]). The song's backing and grooves are named by its
 * [fileName], as song details names them.
 */
@Composable
internal fun rememberEditorBacking(
    editorField: EditorField,
    text: State<String>,
    summaryCache: ChordProSummaryCache,
    songRenderer: SongRenderer,
    notation: UserPreferences.Notation,
    grooves: BackingGrooves,
    controller: MetronomeController,
    typingEndFocus: FocusRequester,
    opensChartFromChords: Boolean,
    fileName: String,
): EditorBacking? {
    val builtIns by grooves.builtIns.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val chartFromChordsAsked = rememberSaveable { mutableStateOf(opensChartFromChords) }
    val read = builtIns ?: return null
    return remember(editorField, read, notation) {
        val field = EditorBackingField(editorField.textFieldState, summaryCache, songRenderer, notation, read)
        val opened = field.draftTextOf(text.value)
        val draft = BackingDraft(
            scope = scope,
            loadStored = { StoredBackingDraft(text = opened, origin = null) },
            // The field is what is kept: the editor's draft, written as the editor writes it.
            storedWrite = {},
            readBuiltInStyle = BuiltInBackingStyles::read,
            namesKey = false,
            field = field,
        )
        val session = BackingSession(draft = draft, player = controller.backingPlayer, keepsGrooves = true)
        // The draft is the song's whole text at its own tempo, as Save will write it.
        EditorBacking(
            editorField = editorField,
            field = field,
            session = session,
            builtIns = read,
            typingEndFocus = typingEndFocus,
            chartFromChordsAsked = chartFromChordsAsked,
            songControls = SongBackingControls(
                playback = controller.songBackingPlayback,
                player = controller.backingPlayer,
                builtIns = grooves.builtIns,
                canPickGrooves = true,
                stopSound = controller::stopSound,
            ),
            grooveWrites = EditorGrooveWrites(
                textFieldState = editorField.textFieldState,
                session = session,
                field = field,
                songRenderer = songRenderer,
                notation = notation,
                scope = scope,
                isHeard = { controller.editorBackingSession == session },
            ),
            fileName = fileName,
            grooves = grooves,
            controller = controller,
        )
    }
}
