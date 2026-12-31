/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.audience

import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.notation.NotationChordSpelling
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.buildSongLyrics
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsInputs
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsModel

/** Makes [AudienceFrame]s of [AudienceSource]s, keeping the song with its chords for as long as its pages are asked for. */
internal class AudienceFrameSource(private val songRenderer: SongRenderer) {

    private var chorded: Pair<SongLyricsInputs, SongLyricsModel>? = null

    fun frameOf(source: AudienceSource, look: AudienceLook): AudienceFrame {
        val model = if (look.settings.areChordsShown) source.inputs?.let { chordedModelOf(it.forTheBand()) } else null
        val withChords = if (look.settings.areChordsShown) model?.sections.orEmpty() else null
        // The last of the page's sections, so that every other keeps its place without it.
        val written = source.sections.filterNot { it is RenderSection.Comment && it.isCutNotice }
        val sections = withChords ?: written
        val isSameLayout = withChords == null || written.isLaidOutAs(withChords)
        val shown = if (isSameLayout) source.shown else shownWithChords(written, sections, source.shown)
        val placed = audienceSectionsOf(
            sections = sections,
            shown = shown,
            settings = look.settings,
            runChords = AudienceRunChords(spelling = model?.notationChords ?: NotationChordSpelling.AS_WRITTEN, source = source),
        )
        val played = source.playedSection?.let { if (isSameLayout) it else sectionWithChords(written, sections, it) }
        return AudienceFrame(
            title = source.title,
            artist = source.artist,
            isFirstPage = source.isFirstPage && look.settings.isTitleShown,
            areChordsShown = look.settings.areChordsShown,
            isRightToLeft = source.isRightToLeft,
            accentColor = look.accentColor,
            isLight = look.settings.isLight,
            sections = placed.map { it.section },
            playedSections = if (played == null) emptyList() else placed.indices.filter { placed[it].source == played },
        )
    }

    private fun chordedModelOf(inputs: SongLyricsInputs): SongLyricsModel {
        chorded?.takeIf { it.first == inputs }?.let { return it.second }
        return buildSongLyrics(songRenderer, inputs, searchesShapes = false).also { chorded = inputs to it }
    }
}

/**
 * The song as a band reads it over a stage, whatever the performer has on their own page: with its chords, and those named
 * by what sounds rather than by the shapes above the performer's capo, which nobody else plays. The dock's parts of it are
 * left out, being the slow ones and the performer's alone, but for the chords its diagrams are of: a diagram the
 * performer's page draws cuts its section in two there, and only a song cut in the same places has the lines after it
 * where that page's are looked for.
 */
private fun SongLyricsInputs.forTheBand() = copy(
    shouldShowChords = true,
    shapeNames = null,
    chordTuning = chordTuning.takeIf { shouldShowChords },
    suggestsScales = false,
    showsDegrees = false,
    tunes = emptyMap(),
)

/** Whether a place in these sections is the same place in [other]: the performer's page has the chords as well. */
private fun List<RenderSection>.isLaidOutAs(other: List<RenderSection>) = size == other.size && indices.all { index ->
    val section = this[index] as? RenderSection.Lines
    val otherSection = other[index] as? RenderSection.Lines
    section?.foldKey == otherSection?.foldKey && section?.itemKinds == otherSection?.itemKinds
}
