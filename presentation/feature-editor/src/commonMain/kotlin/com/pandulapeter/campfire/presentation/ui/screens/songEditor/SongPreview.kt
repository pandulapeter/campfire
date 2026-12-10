/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import com.pandulapeter.campfire.presentation.ui.notation.NotationChordSpelling
import com.pandulapeter.campfire.presentation.mapper.toPreferFlats
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing.EditorPreviewTransport
import com.pandulapeter.campfire.presentation.ui.components.menu.NEW_ITEM_BUTTON_SIZE
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_TOP_INSET
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.presentation.ui.songView.model.ChordDiagrams
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.components.contentEdges
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorSession
import kotlinx.coroutines.flow.StateFlow
import com.pandulapeter.campfire.presentation.ui.components.fadingOverNavigationBar
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.songView.SectionMotion
import com.pandulapeter.campfire.presentation.ui.songView.SongLyrics
import com.pandulapeter.campfire.presentation.ui.songView.LocalGridBacking
import com.pandulapeter.campfire.presentation.ui.songBacking.LocalSongBackingControls
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing.EditorBacking
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing.EditorGrooveSheets
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.backing.rememberEditorGridBacking
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsInputs
import com.pandulapeter.campfire.presentation.ui.pictures.LocalSongImageLoader
import com.pandulapeter.campfire.presentation.ui.pictures.imageSizesOf
import com.pandulapeter.campfire.presentation.ui.pictures.loadSizesOf
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import com.pandulapeter.campfire.presentation.ui.songLayout.rememberDefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.tabs.abcTablature
import com.pandulapeter.campfire.presentation.ui.tabs.rememberTabReading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext

/**
 * The rendered song, kept a beat behind the text so that typing does not re-parse on every keystroke, and parsed away
 * from the main thread.
 *
 * @param scrollState Where the preview is scrolled to, hoisted so that it survives the pane being composed again.
 * @param backing The editor's backing, where the Backing tracks are on: the preview then plays the song from each section's
 *   heading and picks its grooves as song details does ([rememberEditorGridBacking]), the sheets of those grooves hosted
 *   here while the preview is the pane shown ([EditorGrooveSheets]), and it has the Visual pane's play and stop at the
 *   top end ([EditorPreviewTransport]).
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@Composable
internal fun SongPreview(
    modifier: Modifier = Modifier,
    userPreferencesFlow: StateFlow<UserPreferences?>,
    songRenderer: SongRenderer,
    editorSession: EditorSession,
    text: State<String>,
    scrollState: ScrollState,
    fontScale: Float,
    chordSpelling: UserPreferences.ChordSpelling,
    contentPadding: PaddingValues,
    onOpenSongInfo: () -> Unit,
    backing: EditorBacking?,
) {
    val userPreferences by userPreferencesFlow.collectAsStateWithLifecycle()
    val labels = rememberDefaultSectionLabels(shouldNumberSections = userPreferences?.shouldNumberSections == true)
    // The tabs are named for the reader, as everything is spelled for them, but moved for nobody and none of them left out.
    val tabs = rememberTabReading(userPreferences, isMoved = false)
    val latestChordSpelling by rememberUpdatedState(chordSpelling)
    val notation = editorSession.editorNotation
    // The pictures typed in are sized as they are read, arriving as data: a preview follows the typing anyway.
    val imageLoader = LocalSongImageLoader.current
    val imageSizes by imageLoader.sizes.collectAsStateWithLifecycle()
    // Lyrics only mode is about how a song is read, and this preview is here to show what is being written: chords
    // typed into the field opposite it have to appear, or the editor would answer an edit with nothing. The reader's
    // transposition is a way of reading it too, so the preview is in the key the field and the stepper name - the
    // file's own {transpose} still applies, being part of the text.
    fun inputsOf(text: String, spelling: UserPreferences.ChordSpelling) = SongLyricsInputs(
        text = text,
        transposition = 0,
        spelling = spelling,
        shouldShowChords = true,
        labels = labels,
        tabs = tabs,
        imageSizes = imageSizesOf(text, imageSizes),
    )
    fun prepare(inputs: SongLyricsInputs) = songRenderer.renderSong(inputs.text, inputs.transposition, inputs.spelling, writtenIn = notation, tabs = inputs.tabs).let { song ->
        // The chords are collected, in the standard notation, only for a song that asks for a diagram among its lines.
        val hasDiagrams = song.blocks.any { it is ChordProBlock.ChordDiagram }
        prepareSongLyrics(
            song = song,
            standardSong = if (hasDiagrams) {
                songRenderer.transposedSong(inputs.text, inputs.transposition, inputs.spelling, writtenIn = notation, tabs = inputs.tabs, readsKeyOfChords = false)
            } else {
                song
            },
            chordTuning = ChordTuning.GUITAR.takeIf { hasDiagrams },
            shouldShowChords = inputs.shouldShowChords,
            labels = inputs.labels,
            notation = inputs.spelling.notation.toChordNotation(),
            notationChords = NotationChordSpelling(
                semitones = song.metadata.transpose + inputs.transposition,
                preferFlats = inputs.spelling.accidentals.toPreferFlats(),
                notation = inputs.spelling.notation.toChordNotation(),
                tablature = inputs.tabs?.abcTablature(capo = 0),
            ),
            imageSizes = inputs.imageSizes,
        )
    }
    // The first rendering is built right here, so the preview never opens on an empty frame. Every later one is built
    // away from the main thread once the typing pauses, which is exactly when the next key is likely to come, and
    // the one before it stays on screen until it is ready.
    var preview by remember(text) { mutableStateOf(inputsOf(text.value, chordSpelling).let { it to prepare(it) }) }
    LaunchedEffect(text, labels, tabs) {
        snapshotFlow { inputsOf(text.value, latestChordSpelling) }
            .distinctUntilChanged()
            .debounce(PREVIEW_DELAY_MILLIS)
            .filter { it != preview.first }
            .mapLatest { inputs -> inputs to withContext(Dispatchers.Default) { prepare(inputs) } }
            .collect { preview = it }
    }
    LaunchedEffect(text, imageLoader) {
        snapshotFlow { text.value }.debounce(PREVIEW_DELAY_MILLIS).collectLatest { imageLoader.loadSizesOf(listOf(it)) }
    }
    // Under the play and stop pinned at the top end, where the Visual pane's transport has it.
    val topPadding = if (backing != null) NEW_ITEM_BUTTON_TOP_INSET + NEW_ITEM_BUTTON_SIZE else 8.dp
    // The keyboard only ever covers the lower part of the preview, which the scroll room below the last line lets the
    // user scroll past, so it decides that room and not the columns: the height the sections are laid out against is
    // the pane's less the resting inset, and the preview keeps its columns while the keyboard comes and goes.
    val restingBottomInset = WindowInsets.contentEdges.asPaddingValues().calculateBottomPadding()
    val restingBottomPadding = restingBottomInset + 32.dp
    val layoutDirection = LocalLayoutDirection.current
    // Read by both the padding and the width the song is handed, so the two can never drift apart.
    val startPadding = 16.dp + contentPadding.calculateStartPadding(layoutDirection)
    val endPadding = 16.dp + contentPadding.calculateEndPadding(layoutDirection)
    // Song details' backing controls, which the grid backing reads as the chips drawn under it do.
    CompositionLocalProvider(LocalSongBackingControls provides backing?.songControls) {
        val gridBacking = backing?.let { rememberEditorGridBacking(it, text, preview.second.song) }
        backing?.let { EditorGrooveSheets(it) }
        BoxWithConstraints(modifier = modifier) {
            CompositionLocalProvider(LocalGridBacking provides gridBacking) {
                SongLyrics(
                    modifier = Modifier
                        .fillMaxSize()
                        .fadingOverNavigationBar(scrollState, MaterialTheme.colorScheme.background, bottomInset = restingBottomInset)
                        .bounceVerticalScroll(scrollState)
                        .padding(start = startPadding, end = endPadding, top = topPadding)
                        .padding(contentPadding.only(bottom = true, extraBottom = 32.dp)),
                    model = preview.second,
                    availableWidth = maxWidth - startPadding - endPadding,
                    availableHeight = maxHeight - topPadding - restingBottomPadding,
                    fontScale = fontScale,
                    sectionMotion = SectionMotion.NONE,
                    onOpenSongInfo = onOpenSongInfo,
                    // Whatever the two switches and the instrument in Settings say: what is being written is what is shown.
                    chordDiagrams = remember { ChordDiagrams(tuning = ChordTuning.GUITAR, showsDefinitionsOnly = true, notation = notation.toChordNotation()) },
                )
            }
            backing?.let { EditorPreviewTransport(modifier = Modifier.align(Alignment.TopEnd), backing = it, contentPadding = contentPadding) }
        }
    }
}

private const val PREVIEW_DELAY_MILLIS = 150L
