/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.presentation.ui.notation.SongNotations
import com.pandulapeter.campfire.presentation.ui.songView.model.ScaleSuggestions
import com.pandulapeter.campfire.presentation.ui.songView.model.CardKey
import com.pandulapeter.campfire.presentation.ui.songView.model.ChordDiagrams
import com.pandulapeter.campfire.presentation.ui.songView.model.FoldedRuns
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SongUnits
import com.pandulapeter.campfire.presentation.ui.songView.model.UnitKey
import com.pandulapeter.campfire.presentation.ui.songInfo.SongInfoEditing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels

/**
 * The children of [SongLyrics]' [SongSectionsLayout], in the order its measure slices them by: the chunks of the
 * sections, then the cards behind them. The dividers between the pages are drawn by the layout itself.
 *
 * A composable of its own rather than the layout's content lambda, which captures what [SongLyrics] computes and so is
 * a new lambda on every composition: [SongLyrics] is composed again on every frame of an app bar collapsing, the
 * metronome panel moving or a navigation rail animating, and the whole song would be composed again with it. Every
 * parameter here is remembered by [SongLyrics] or its callers, so it keeps its identity over those frames and this
 * skips; a lambda or an object built in [SongLyrics]' body would make it compose again on every one of them.
 *
 * @param sentenceStyle The lyrics' style for the interface's own sentences, which take their direction from their text.
 * @param screenLayoutDirection The direction of the screen around the song, which its first section's controls keep.
 * @param placesAtOnce Whether what changes is placed rather than moved: a window being resized, or a tune's first
 * rendering arriving. No row travels and no chunk fades in then.
 */
@Composable
internal fun SongSectionChildren(
    sections: List<RenderSection>,
    units: SongUnits,
    unitKeys: List<UnitKey>,
    cardKeys: List<CardKey>,
    sectionGlides: SectionGlides?,
    sectionMotion: SectionMotion,
    placesAtOnce: Boolean,
    isTextScaling: Boolean,
    notation: ChordNotation,
    songInfoEditing: SongInfoEditing?,
    chordDiagrams: ChordDiagrams?,
    scaleSuggestions: ScaleSuggestions?,
    tuningVisibility: MutableTransitionState<Boolean>,
    chordLayouts: Map<RenderSection.Chords, ChordCellLayouts>,
    headerStyle: TextStyle,
    lyricsStyle: TextStyle,
    sentenceStyle: TextStyle,
    chordStyle: TextStyle,
    screenLayoutDirection: LayoutDirection,
    textMeasurements: SongTextMeasurements,
    notations: SongNotations,
    foldedRuns: FoldedRuns?,
    defaultLabels: DefaultSectionLabels,
    fontScale: Float,
) {
    val composition = remember { ChildrenComposition() }
    SideEffect { composition.isFirst = false }
    val change = LocalSongChange.current
    val leaving = change.leaving
    val backing = LocalGridBacking.current
    val playOrder = remember(sections, backing) { backing?.heardBars?.takeIf { it.isNotEmpty() }?.let { SongPlayOrder(sections, it) } }
    val follower = remember(backing) { backing?.let(::BackingFollower) }
    if (follower != null) {
        SideEffect { follower.order = playOrder }
        LaunchedEffect(follower) { follower.follow() }
    }
    units.itemRanges.forEachIndexed { unit, items ->
        val sectionIndex = units.unitSections[unit]
        val section = sections[sectionIndex]
        key(unitKeys[unit]) {
            // A chunk that comes with a staged change of how the song is shown arrives with it, once the rest has moved; one
            // that comes with any other single change (a fold, a line edited) fades in where it lands while the others glide
            // around it. Never on the page's first frame, nor while a change keeps coming, which composes chunks on every step.
            val isArrivingWithChange = remember { change.isUnderWay }
            val isFadingIn = remember { !isArrivingWithChange && !composition.isFirst && sectionMotion == SectionMotion.SPRING && !placesAtOnce }
            // Each chunk is read as a whole and in the order the song declares, whatever column it was put in: the reading
            // order is otherwise worked out from the geometry, line by line across the page, which with two columns reads
            // the first line of each, then the second line of each.
            val unitModifier = Modifier
                .semantics {
                    isTraversalGroup = true
                    traversalIndex = unit.toFloat()
                }
                .fadingIn(isFadingIn = isFadingIn, keepsLayer = true)
                .arrivingWith(change, isArrivingWithChange)
                .leavingWith(change, leaving != null && section.leavesWith(leaving, items))
            val plays = remember(playOrder, follower, sectionIndex) {
                if (playOrder == null || follower == null) null else SectionPlays(follower, playOrder, sectionIndex)
            }
            val dimming = remember(plays) { plays?.sectionDimming() }
            CompositionLocalProvider(LocalSectionPlays provides plays, LocalBackingFollower provides follower) {
                SongSectionItem(
                    modifier = if (dimming == null) unitModifier else unitModifier.dimmedBy(dimming),
                    section = section,
                    items = items,
                    notation = notation,
                    songInfoEditing = songInfoEditing,
                    animatesRows = !placesAtOnce && (sectionMotion == SectionMotion.SPRING || sectionMotion == SectionMotion.GLIDE && !isTextScaling),
                    chordDiagrams = chordDiagrams,
                    scaleSuggestions = scaleSuggestions,
                    tuningVisibility = tuningVisibility,
                    chordLayouts = chordLayouts,
                    headerStyle = headerStyle,
                    lyricsStyle = lyricsStyle,
                    sentenceStyle = sentenceStyle,
                    chordStyle = chordStyle,
                    screenLayoutDirection = screenLayoutDirection,
                    textMeasurements = textMeasurements,
                    notations = notations,
                    foldedRuns = foldedRuns,
                    defaultLabels = defaultLabels,
                    fontScale = fontScale,
                )
            }
        }
    }
    // The cards the pieces of the sections on a card are drawn on, as many as each could be cut into; the ones a layout
    // has no piece for stay unmeasured.
    SectionCards(cardKeys = cardKeys, sectionGlides = sectionGlides)
}

/** Whether [SongSectionChildren] is composing for the first time, read when each chunk is first composed. Not a state. */
private class ChildrenComposition(var isFirst: Boolean = true)
