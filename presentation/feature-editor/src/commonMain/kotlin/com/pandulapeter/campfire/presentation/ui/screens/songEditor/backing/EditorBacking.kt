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

import com.pandulapeter.campfire.presentation.ui.state.editor.EditorImagePlace
import androidx.compose.foundation.ScrollState
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.EditorField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.edit.ChordProImages
import com.pandulapeter.campfire.chordpro.grid.ChordProChartFromChords
import com.pandulapeter.campfire.data.model.style.StoredBackingDraft
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineOffsets
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.ui.components.panes.EditorPanes
import com.pandulapeter.campfire.presentation.ui.components.panes.isFieldShown
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.fieldLineOf
import com.pandulapeter.campfire.presentation.ui.visual.VisualPagePlace
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraft
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.BuiltInBackingStyles
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.backing.SongGridStyle
import com.pandulapeter.campfire.presentation.ui.backing.songGridBackingOf
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveCapo
import com.pandulapeter.campfire.presentation.ui.playing.EffectiveTempo
import com.pandulapeter.campfire.presentation.ui.playing.SongPlayback
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls
import com.pandulapeter.campfire.presentation.ui.songBacking.SongStyleOpener
import com.pandulapeter.campfire.presentation.ui.songBacking.SongStyleOpening
import com.pandulapeter.campfire.presentation.ui.songBacking.SongStylePick
import com.pandulapeter.campfire.presentation.ui.songBacking.pickOf
import com.pandulapeter.campfire.presentation.ui.songBacking.rememberPlayableTunes
import com.pandulapeter.campfire.presentation.ui.songView.BackingPlace
import com.pandulapeter.campfire.presentation.ui.workbench.withBackingAddedEverywhere

/**
 * The editor's Visual pane as the editor keeps it while its panes change places: the [session] editing and playing
 * the field's text through [field] (one draft, the field's, and one undo history, the field's), where the page was
 * scrolled to, and what takes the focus as a line of the pane stops being
 * typed into ([typingEndFocus], the editor's own target, so its keys are heard again). The sheets of the song's styles
 * are [songControls]'s, over the field ([styleWrites]), which the Visual pane's style pills open ([SongStyleOpener]).
 */
@Stable
internal class EditorBacking(
    private val editorField: EditorField,
    val field: EditorBackingField,
    val session: BackingSession,
    private val builtIns: List<Pair<String, BackingStyle>>,
    val typingEndFocus: FocusRequester,
    private val addBackingAsked: MutableState<Boolean>,
    val songControls: SongBackingControls,
    val styleWrites: EditorStyleWrites,
    val fileName: String,
    val styles: BackingStyles,
    val controller: MetronomeController,
    private val text: State<String>,
) : SongStyleOpener {
    val scrollState = ScrollState(0)

    /** Where the pane stands, which Text shown in its place opens at ([keepPlace]). */
    val pagePlace = VisualPagePlace()

    /**
     * Whether the song held a backing as the Visual pane was last shown on it, which gives its styles the side panel: one
     * made since gets it as the pane is shown next, since the panel takes half the page from under the player's hand.
     */
    var hasBackingAsOpened by mutableStateOf(field.draftTextOf(text.value).let(::BackingDraftReading).holdsBacking || addBackingAsked.value)

    private var isAddBackingOffered = false

    private var historyMovesFollowed = editorField.historyMoves

    /** Whether the field got its text by its Undo or Redo ([EditorField.historyMoves]) since the draft last followed it. */
    val isHistoryMovePending get() = editorField.historyMoves != historyMovesFollowed

    /**
     * Makes the draft what the field holds now, heard from the next beat where it changed, the session's mix kept in step
     * with the tracks where the field got there by its Undo or Redo ([EditorField.historyMoves]), never by typing.
     */
    fun follow(text: String) {
        val isHistoryMove = editorField.historyMoves != historyMovesFollowed
        historyMovesFollowed = editorField.historyMoves
        session.follow(field.draftTextOf(text), isHistoryMove)
    }

    /** [follow]s what the field holds now, without waiting for typing to rest ([FollowFieldAndStopWithEditor]). */
    fun followField() = follow(text.value)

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

    override fun openStyles(place: BackingPlace) {
        val text = styleWrites.fileText()
        val pick = songGridBackingOf(BackingDraftReading(text).song, text, builtIns, session.tabs, session.tunes)?.pickOf(fileName, text, place, playbackOf(text)) ?: return
        // Edited in place, the section's style is the one shown as its styles open.
        if (songControls.inPlace != null) session.edit(pick.style.name.takeUnless { it == session.draft.current?.let(session.draft::readingOf)?.style?.name })
        songControls.pick = pick
    }

    override fun editStylesInPlace(editor: ((SongStyleOpening) -> Unit)?) {
        songControls.inPlace = editor
    }

    override fun openSongStyle(styleName: String?) {
        songControls.openStyleSheet(SongStyleOpening(songPick(), styleName = styleName, start = null))
    }

    override fun startSongStyle() {
        songControls.startFrom = songPick()
    }

    /** The song itself as the sheets' section: a style made for it is the song's, or held by the song alone. */
    private fun songPick(): SongStylePick {
        val text = styleWrites.fileText()
        // The song's style as the pane names it: a built-in the file names by its id alone is a copy in the draft.
        val style = session.draft.current?.let(session.draft::readingOf)?.style
        return SongStylePick(
            fileName = fileName,
            text = text,
            place = BackingPlace.Grids(emptyList()),
            style = SongGridStyle(name = style?.name, isOwn = false, style = style, origin = null),
            timeSignature = BackingDraftReading(text).timeSignature,
            playback = playbackOf(text),
            gridStyle = null,
        )
    }

    /** Notes the first time this editor offers Add backing to every section, so that the offer is counted once, not per pane shown. */
    fun noteAddBackingOffered() {
        if (isAddBackingOffered) return
        isAddBackingOffered = true
        println("Visual backing offered for every section")
    }

    /** Whether the editor was opened to add backing to the song, which it has not done yet ([takeAddBackingRequest]). */
    val isAddBackingAsked get() = addBackingAsked.value

    /**
     * Whether the editor was opened to add backing to the song (song details' offer), true once: the request is taken
     * back as it is read, and held across a rotation or a process restore, so that it is never carried out twice.
     */
    fun takeAddBackingRequest() = addBackingAsked.value.also { addBackingAsked.value = false }

    /**
     * The part of the song ([ChordProSongBlocks.blocksOf]) holding the caret, for the pane to take its page to as it is
     * shown on the field opened there or in Text's place ([EditorField.takeCaretPart]); null otherwise, and for a caret
     * in the header.
     */
    fun takeStartPart(): Int? {
        if (!editorField.takeCaretPart()) return null
        val line = ChordProLineOffsets.lineOf(text.value, editorField.textFieldState.selection.min)
        return ChordProSongBlocks.blocksOf(text.value).indexOfLast { it.leadLine <= line }.takeIf { it >= 0 }
    }

    /**
     * Keeps the place as the panes change [from] one [to] another: Text shown in Visual's place opens with the caret on
     * the first line of the part at the pane's top ([pagePlace], the text's start where the pane stands above every part,
     * where it was where the pane drew no song), scrolled into view but not typed into, a selection alone and so no step of the history; Visual shown in Text's place
     * takes its page to the part holding the caret ([takeStartPart]).
     */
    fun keepPlace(from: EditorPanes, to: EditorPanes) {
        if (from.isFieldShown == to.isFieldShown) return
        if (!to.isFieldShown) return editorField.showCaretPartWhenShown()
        val draft = session.draft.current ?: return
        val field = editorField.textFieldState
        if (pagePlace.isShown) {
            val line = pagePlace.topBlock()?.let { ChordProSongBlocks.blocksOf(draft).getOrNull(it)?.startLine }
            val offset = line?.let { ChordProLineOffsets.lineStartOf(field.text, fieldLineOf(draft = draft, field = field.text, line = it)) } ?: 0
            field.edit { selection = TextRange(offset) }
        }
        editorField.revealCaretWhenShown()
    }

    /**
     * [place], named by the Visual pane's draft's lines, named by the field's ([fieldLineOf]), where the pictures the pane
     * asks for are written, with what the field's line holds now, which it is found again by once the picture arrives
     * (`insertImageLines`); the text's end (`Int.MAX_VALUE`) stays its end.
     */
    fun fieldPlaceOf(place: EditorImagePlace): EditorImagePlace {
        val draft = session.draft.current
        val field = editorField.textFieldState.text
        fun lineOf(line: Int) = if (draft == null || line == Int.MAX_VALUE) line else fieldLineOf(draft = draft, field = field, line = line)
        fun textOf(line: Int) = ChordProLineOffsets.lineStartOf(field, line).let { field.substring(it, ChordProLineOffsets.lineEndOf(field, it)) }
        return when (place) {
            EditorImagePlace.Caret -> place
            // Above the first line, which only a draft with no header has a part on: the field's first line too.
            is EditorImagePlace.After -> if (place.line < 0) {
                place
            } else {
                lineOf(place.line).let { line -> EditorImagePlace.After(line, anchor = if (line == Int.MAX_VALUE) null else textOf(line)) }
            }
            is EditorImagePlace.Replacing -> lineOf(place.line).let { line -> EditorImagePlace.Replacing(line, src = ChordProImages.attributesOn(textOf(line))?.get("src")) }
        }
    }

    /**
     * Add backing to every section: every lyric section holding chords that plays nothing given backing, each grid
     * written labelled by [labels] (by the section's place among those that are no recall), one undo step of the field.
     * Whether any was added.
     */
    fun addBackingEverywhere(labels: List<String>): Boolean {
        val written = session.draft.update { text -> withBackingAddedEverywhere(text, labels) } ?: return false
        session.heard(written)
        return true
    }
}

/**
 * Whether the draft [reading] is offered Add backing to every section: it holds chords and no grid yet. Each part
 * playing nothing is offered Add backing on its own head too, with or without a grid.
 */
internal fun isAddBackingOfferedFor(reading: BackingDraftReading): Boolean =
    reading.gridSections.isEmpty() && ChordProChartFromChords.sungSectionsOf(reading.song).isNotEmpty()

/**
 * The editor's Visual pane over [editorField], whose [text] it follows, null until the built-in styles have been
 * read, which the draft opens a built-in named by its id alone as a copy of; backing added to every section once where
 * [addsBacking] ([EditorBacking.takeAddBackingRequest]). The song's backing and styles are named by its
 * [fileName], as song details names them. The draft follows the field in every pane, typing once it rests on Text
 * ([isFieldShown]), and what it plays stops only as the editor closes or the backing is switched off ([isBackingShown],
 * [FollowFieldAndStopWithEditor]). Its tabs are heard as [tabPlayer] reads them, the reader the editor draws them for
 * (`TabReading.player`), followed as it changes, and its ABC tunes as song details hears them (`rememberPlayableTunes`).
 */
@Composable
internal fun rememberEditorBacking(
    editorField: EditorField,
    text: State<String>,
    songRenderer: SongRenderer,
    notation: UserPreferences.Notation,
    styles: BackingStyles,
    controller: MetronomeController,
    typingEndFocus: FocusRequester,
    addsBacking: Boolean,
    fileName: String,
    isFieldShown: Boolean,
    isBackingShown: Boolean,
    tabPlayer: TabPlayer?,
): EditorBacking? {
    val builtIns by styles.builtIns.collectAsStateWithLifecycle()
    val tabs = rememberUpdatedState(tabPlayer)
    val tunes = remember { mutableStateOf<Map<Int, PlayableTune>>(emptyMap()) }
    val scope = rememberCoroutineScope()
    val addBackingAsked = rememberSaveable { mutableStateOf(addsBacking) }
    val read = builtIns ?: return null
    return remember(editorField, read, notation) {
        val field = EditorBackingField(editorField.textFieldState, songRenderer, notation, read)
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
        val session = BackingSession(draft = draft, player = controller.backingPlayer, keepsStyles = true, isClickHeard = false, tabsOf = { tabs.value }, tunesOf = { tunes.value })
        // The draft is the song's whole text at its own tempo, as Save will write it.
        EditorBacking(
            editorField = editorField,
            field = field,
            session = session,
            builtIns = read,
            typingEndFocus = typingEndFocus,
            addBackingAsked = addBackingAsked,
            songControls = SongBackingControls(
                playback = controller.songBackingPlayback,
                player = controller.backingPlayer,
                builtIns = styles.builtIns,
                holdsPause = false,
                stopSound = controller::stopSound,
            ),
            styleWrites = EditorStyleWrites(
                textFieldState = editorField.textFieldState,
                session = session,
                field = field,
                songRenderer = songRenderer,
                notation = notation,
                scope = scope,
                isHeard = { controller.editorBackingSession == session },
            ),
            fileName = fileName,
            styles = styles,
            controller = controller,
            text = text,
        )
    }.also { backing ->
        FollowFieldAndStopWithEditor(backing = backing, text = text, isFieldShown = isFieldShown, isBackingShown = isBackingShown)
        // Heard from the draft as it settles, never per key typed: a tune is performed again only once its text rests.
        val text by backing.session.draft.text.collectAsStateWithLifecycle()
        val heardTunes = rememberPlayableTunes(text.orEmpty()).tunes
        tunes.value = heardTunes
        // Heard after the text naming them was handed to the player, so a playing loop is handed the text with them again.
        LaunchedEffect(backing, tabPlayer, heardTunes) { backing.session.draft.text.value?.let(backing.session::heard) }
    }
}
