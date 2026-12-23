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
import com.pandulapeter.campfire.presentation.ui.audience.AudienceMode
import com.pandulapeter.campfire.presentation.ui.audience.AudienceView
import com.pandulapeter.campfire.presentation.ui.rendering.SongRenderer
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.buildSongLyrics
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SongLyricsInputs

/** Makes [AudienceFrame]s of [AudienceSource]s, keeping the song with its chords for as long as its pages are asked for. */
internal class AudienceFrameSource(private val songRenderer: SongRenderer) {

    private var chorded: Pair<SongLyricsInputs, List<RenderSection>>? = null

    /**
     * The performer's page, or by any other view the whole song and the place it is at. Where that is not known it is the
     * page all the same, as nothing smaller than it is sure to have what is being sung.
     */
    fun frameOf(source: AudienceSource, mode: AudienceMode, look: AudienceLook): SourcedAudienceFrame {
        val withChords = if (mode == AudienceMode.LYRICS) null else source.inputs?.let { chordedSectionsOf(it.forTheBand()) }.orEmpty()
        val sections = withChords ?: source.sections
        val isSameLayout = withChords == null || source.sections.isLaidOutAs(withChords)
        val place = source.place?.let { if (isSameLayout) it else placeWithChords(source.sections, sections, it) }
        val song = if (place == null) emptyList() else audienceSectionsOf(sections, itemsOf(source.song, source.sections, sections, isSameLayout), mode, look.settings).joinedInParts()
        val placeInSong = place?.let(song::placeOf)
        val shown = if (placeInSong == null) audienceSectionsOf(sections, itemsOf(source.shown, source.sections, sections, isSameLayout), mode, look.settings) else song
        val frame = AudienceFrame(
            mode = mode,
            title = source.title,
            artist = source.artist,
            isFirstPage = (source.isFirstPage || placeInSong != null) && look.settings.isTitleShown,
            isRightToLeft = source.isRightToLeft,
            accentColor = look.accentColor,
            isLight = look.settings.isLight,
            view = when {
                placeInSong == null -> AudienceView.PAGE
                placeInSong.line == null -> AudienceView.SECTION
                else -> source.view
            },
            place = if (source.view == AudienceView.LINES) placeInSong else placeInSong?.copy(line = null),
            sections = shown.map { it.section },
        )
        return SourcedAudienceFrame(frame = frame, sources = shown.map { if (isSameLayout) it.source else sourceWithoutChords(source.sections, sections, it.source) })
    }

    private fun itemsOf(items: List<ShownItems>, bare: List<RenderSection>, sections: List<RenderSection>, isSameLayout: Boolean) =
        if (isSameLayout) items else shownWithChords(bare, sections, items)

    /** The section of [bare] that the one of index [section] of [chorded] is, or that comes after it. */
    private fun sourceWithoutChords(bare: List<RenderSection>, chorded: List<RenderSection>, section: Int) =
        (section..chorded.lastIndex).firstNotNullOfOrNull { index ->
            val foldKey = (chorded[index] as? RenderSection.Lines)?.foldKey
            bare.indexOfFirst { foldKey != null && (it as? RenderSection.Lines)?.foldKey == foldKey }.takeIf { it >= 0 }
        } ?: bare.lastIndex

    private fun chordedSectionsOf(inputs: SongLyricsInputs): List<RenderSection> {
        chorded?.takeIf { it.first == inputs }?.let { return it.second }
        return buildSongLyrics(songRenderer, inputs, searchesShapes = false).sections.also { chorded = inputs to it }
    }
}

/** A [frame] with the section of the performer's page that each of its sections is, by which one of them is picked. */
internal class SourcedAudienceFrame(val frame: AudienceFrame, val sources: List<Int>)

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
