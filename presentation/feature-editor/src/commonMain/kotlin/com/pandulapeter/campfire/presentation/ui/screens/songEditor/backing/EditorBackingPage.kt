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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.chordpro.grid.ChordProAddedBacking
import com.pandulapeter.campfire.data.model.preferences.ChordDistance
import com.pandulapeter.campfire.data.model.preferences.LineSpacing
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.EditorSongSheets
import com.pandulapeter.campfire.presentation.ui.state.isReadOnlyInEffect
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_everywhere
import com.pandulapeter.campfire.presentation.resources.backing_add_everywhere_suggestion
import com.pandulapeter.campfire.presentation.ui.chart.SuggestionCard
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.EditorImagePick
import com.pandulapeter.campfire.presentation.ui.components.only
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.players.LocalWritingFor
import com.pandulapeter.campfire.presentation.ui.players.WritingFor
import com.pandulapeter.campfire.presentation.ui.songBacking.LocalSongStyleOpener
import com.pandulapeter.campfire.presentation.ui.songLayout.rememberDefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.LocalBoldLyrics
import com.pandulapeter.campfire.presentation.ui.songView.LocalChordBackgrounds
import com.pandulapeter.campfire.presentation.ui.songView.LocalChordChangeLines
import com.pandulapeter.campfire.presentation.ui.songView.LocalChordDistance
import com.pandulapeter.campfire.presentation.ui.songView.LocalChordsInline
import com.pandulapeter.campfire.presentation.ui.visual.LocalTypingEndFocus
import com.pandulapeter.campfire.presentation.ui.visual.LocalVisualContentDrawing
import com.pandulapeter.campfire.presentation.ui.visual.LocalVisualLineSpacing
import com.pandulapeter.campfire.presentation.ui.visual.LocalVisualPagePlace
import com.pandulapeter.campfire.presentation.ui.visual.LocalVisualPicturePick
import com.pandulapeter.campfire.presentation.ui.visual.VisualPicturePick
import com.pandulapeter.campfire.presentation.ui.visual.rememberVisualContentDrawing
import com.pandulapeter.campfire.presentation.ui.workbench.BackingWorkbench
import com.pandulapeter.campfire.presentation.ui.workbench.SongValuesRow
import com.pandulapeter.campfire.presentation.ui.workbench.addedBackingLabelsOf
import com.pandulapeter.campfire.presentation.ui.workbench.addedBackingPartsOf
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first

/**
 * The editor's Visual pane: the Backing screen's Visual page (the styles and the chart, `ui/workbench`), on the
 * field's text, every edit written into the field as one step of its history ([EditorBackingField]) and handed
 * to the player from the next beat, and whatever else the field comes to hold (an undo from the bar) followed. It starts with the
 * song's title and artist, which scroll away with it ([EditorSongHeading]), and only the song's own values are pinned over it ([SongValuesRow]): each part's head plays the song from there, and the style sheet and the side panel keep a style
 * as a library style; the song itself is saved by the editor's Save. Its keys (M, Ctrl / Cmd + Shift + S) reach it
 * through the controller while it is shown, and the backing plays on in the other panes ([FollowFieldAndStopWithEditor]). A line typed into hands the focus
 * back to the editor's ([EditorBacking.typingEndFocus]) as its typing ends, so the editor's keys are heard again. An editor opened
 * on the line song details was reading, or Visual shown in Text's place, opens the page on the part holding the caret
 * ([EditorBacking.takeStartPart]), and the part at its top is where Text takes the caret in its place
 * ([EditorBacking.pagePlace]). Its tabs, tunes, and pictures are drawn for the reader ([LocalVisualContentDrawing]) and
 * typed as written, but for its pictures, which it adds and replaces through the editor's [imagePick]
 * ([visualPicturePickOf]). What it adds is written for whom the editor writes
 * for ([writingFor], the Text pane's too, shown and set at the song's end). Its lines are drawn with the reader's Line
 * spacing and Chord change lines, as song details draws them.
 *
 * With the Backing tracks switched off ([isBackingShown] false) the pane is the song alone: no style,
 * nothing of the chart's backing, no Add backing offered, and no keys handed to the controller, so
 * nothing can play; the song's own sections, chords, and lines are edited as ever.
 */
@Composable
internal fun EditorBackingPage(
    modifier: Modifier = Modifier,
    backing: EditorBacking,
    songSheets: EditorSongSheets,
    imagePick: EditorImagePick?,
    userPreferences: StateFlow<UserPreferences?>,
    contentPadding: PaddingValues,
    isBackingShown: Boolean,
    writingFor: WritingFor,
) {
    val styles = backing.styles
    val controller = backing.controller
    val session = backing.session
    // Followed while composing, not after, so that the page's first frame draws what was typed on the Text page, typing
    // that has not rested yet included; the editor follows the field from then on (FollowFieldAndStopWithEditor).
    remember(backing) { backing.followField() }
    if (isBackingShown) BackingHosts(backing = backing, controller = controller)
    val offer = if (isBackingShown) rememberAddBackingOffer(backing) else null
    val hasBacking = rememberHasBackingAsOpened(backing)
    val preferences by userPreferences.collectAsStateWithLifecycle()
    CompositionLocalProvider(
        LocalTypingEndFocus provides backing.typingEndFocus,
        LocalVisualPagePlace provides backing.pagePlace,
        LocalVisualContentDrawing provides rememberVisualContentDrawing(backing.field.songRenderer, preferences),
        LocalSongStyleOpener provides backing.takeIf { isBackingShown },
        LocalWritingFor provides writingFor,
        LocalVisualLineSpacing provides LineSpacing.scaleOf(preferences?.lineSpacing ?: 0),
        LocalChordDistance provides ChordDistance.emsOf(preferences?.chordDistance ?: 0),
        LocalBoldLyrics provides (preferences?.areLyricsBold == true),
        // The pane draws chords even while the reader's are off. The switches of how they look are hidden then, and the
        // change lines' switch with inline chords, so what a hidden switch says is not followed.
        LocalChordsInline provides (preferences?.areChordsEnabled != false && preferences?.areChordsShownInline == true),
        LocalChordChangeLines provides (preferences?.areChordsEnabled != false && preferences?.areChordsShownInline != true && preferences?.areChordChangeLinesShown == true),
        LocalChordBackgrounds provides (preferences?.areChordsEnabled != false && preferences?.areChordBackgroundsShown == true),
        LocalVisualPicturePick provides remember(imagePick, backing) { imagePick?.let { visualPicturePickOf(it, backing) } },
    ) {
        Column(modifier = modifier) {
            SongValuesRow(
                session = session,
                isTimingShown = preferences?.isMetronomeEnabled != false,
                isCapoShown = preferences?.areChordsEnabled != false,
                contentPadding = contentPadding.only(start = true, end = true),
                onOpenSongDefaults = songSheets::openDefaults,
            )
            BackingWorkbench(
                modifier = Modifier.weight(1f),
                session = session,
                styles = styles,
                controller = controller,
                userPreferences = userPreferences,
                scrollState = backing.scrollState,
                isSong = true,
                isBackingShown = isBackingShown,
                tempo = null,
                contentPadding = contentPadding,
                pageLead = { padding -> EditorSongHeading(session = session, onEdit = if (preferences.isReadOnlyInEffect) null else songSheets::openDetails, contentPadding = padding) },
                chartLead = { offer?.let { AddBackingCard(backing = backing, offer = it, isAtHead = true) } },
                chartTail = { offer?.let { AddBackingCard(backing = backing, offer = it, isAtHead = false) } },
                hasBacking = hasBacking,
                takeStartPart = backing::takeStartPart,
            )
        }
    }
}

/** [EditorBacking.hasBackingAsOpened], decided as the draft has its first text on this pane, backing asked for as the editor opened counted. */
@Composable
private fun rememberHasBackingAsOpened(backing: EditorBacking): Boolean {
    val draft = backing.session.draft
    val read by draft.text.collectAsStateWithLifecycle()
    val hasBacking = remember(backing, read == null) { read?.let { draft.readingOf(it).holdsBacking || backing.isAddBackingAsked } ?: backing.hasBackingAsOpened }
    SideEffect { backing.hasBackingAsOpened = hasBacking }
    return hasBacking
}

/** [pick] for the Visual pane, each place it names by the draft's lines written at the field's ([EditorBacking.fieldPlaceOf]). */
private fun visualPicturePickOf(pick: EditorImagePick, backing: EditorBacking) = VisualPicturePick(
    canPickPhotos = pick.canPickPhotos,
    onPick = { source, place -> pick.onPick(source, backing.fieldPlaceOf(place)) },
    onLink = { place -> pick.onLink(backing.fieldPlaceOf(place)) },
    onDownload = { url, place -> pick.onDownload(url, backing.fieldPlaceOf(place)) },
)

/**
 * What only the backing needs: the controller's keys while the pane is shown, and the sheets of the
 * song's styles and of saving one ([EditorStyleSheets]).
 */
@Composable
private fun BackingHosts(
    backing: EditorBacking,
    controller: MetronomeController,
) {
    val session = backing.session
    DisposableEffect(session) {
        controller.editorBackingSession = session
        onDispose {
            if (controller.editorBackingSession == session) controller.editorBackingSession = null
        }
    }
    EditorStyleSheets(backing = backing)
}

/**
 * Add backing to every section, never done by itself: whether it is offered ([isOffered], while the song has chords and no
 * grid, [isAddBackingOfferedFor], read from the draft), what the grids it makes are named ([labels]), and where the offer
 * stands ([isAtHead]): over the chart in a song opened with it, until the song has no chord left, else at the chart's end,
 * since one coming with the first chord added would push the line it was added to away from under the player's hand.
 */
private class AddBackingOffer(val isOffered: Boolean, val labels: List<String>, val isAtHead: Boolean)

/**
 * The [AddBackingOffer] of the draft of [backing], null while it is still loading. The editor opened to add
 * backing (song details' offer, the player's own request) does it once the draft has its first text, where that text
 * has a section waiting for one, a grid in the song or not (song details offers the rest of a backing too): the draft
 * is unsaved, which a message says, since the player wrote nothing yet, and Undo takes it back.
 */
@Composable
private fun rememberAddBackingOffer(backing: EditorBacking): AddBackingOffer? {
    val draft = backing.session.draft
    val read by draft.text.collectAsStateWithLifecycle()
    val names = rememberDefaultSectionLabels()
    // Whether it is offered, whether the song has a grid, and what it labels read every section of the song, which a letter
    // typed into a lyric line changes nothing of, so they are kept across such letters.
    val offers = remember(draft, names) {
        KeptAcrossLyricEdits { text ->
            val reading = draft.readingOf(text)
            Triple(isAddBackingOfferedFor(reading), reading.gridSections.isNotEmpty(), addedBackingPartsOf(reading, names))
        }
    }
    val (isOffered, hasGrid, parts) = read?.let(offers::of) ?: Triple(false, false, emptyList())
    val labels = addedBackingLabelsOf(parts)
    val currentLabels by rememberUpdatedState(labels)
    LaunchedEffect(backing) {
        // Null while the draft is still loading, which says nothing yet about the song's chords.
        val opened = draft.text.filterNotNull().first()
        if (!backing.takeAddBackingRequest()) return@LaunchedEffect
        if (ChordProAddedBacking.isAnySectionWaiting(opened)) {
            println("Visual backing requested from song details")
            // The labels are those of the text drawn, which is the one opened by the time this runs a frame later.
            withFrameNanos { }
            if (backing.addBackingEverywhere(currentLabels)) backing.styles.onOfferedBackingMade()
        } else {
            println("Visual backing not added from song details: nothing to back")
        }
    }
    if (read == null) return null
    var isAtHead by remember(backing) { mutableStateOf(isOffered) }
    // With a grid it is gone because its backing was made, and an Undo brings it back where it stood.
    if (!isOffered && !hasGrid) isAtHead = false
    return AddBackingOffer(isOffered = isOffered, labels = labels, isAtHead = isAtHead)
}

/**
 * The card of [offer] at one of the two places it can stand ([isAtHead]), shown at the one it does: a line saying backing can
 * be made of the song's chords and a button doing it, one undo step. Composed at both, so that it folds away where it stood.
 */
@Composable
private fun AddBackingCard(
    backing: EditorBacking,
    offer: AddBackingOffer,
    isAtHead: Boolean,
) = AnimatedVisibility(
    visible = offer.isOffered && offer.isAtHead == isAtHead,
    enter = fadeIn() + expandVertically(),
    exit = fadeOut() + shrinkVertically(),
) {
    LaunchedEffect(Unit) { backing.noteAddBackingOffered() }
    SuggestionCard(
        text = stringResource(Res.string.backing_add_everywhere_suggestion),
        action = stringResource(Res.string.backing_add_everywhere),
        onAction = { backing.addBackingEverywhere(offer.labels) },
    )
}
