/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import com.pandulapeter.campfire.chordpro.grid.ChordProAddedBacking
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.presentation.ui.notation.NotationChordSpelling
import com.pandulapeter.campfire.presentation.ui.pictures.withPictureSizes
import com.pandulapeter.campfire.presentation.ui.songView.SongLyrics
import com.pandulapeter.campfire.presentation.ui.songView.rememberSongLyricsModel
import androidx.compose.runtime.getValue
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.chordpro.language.textDirection
import com.pandulapeter.campfire.chordpro.scales.SongKeys
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.backing.SongBackingPlays
import com.pandulapeter.campfire.presentation.ui.backing.songBackingPlaysOf
import com.pandulapeter.campfire.presentation.ui.chords.model.SongChord
import com.pandulapeter.campfire.presentation.ui.chords.model.hasSongChords
import com.pandulapeter.campfire.presentation.ui.chords.model.songChordsOf
import com.pandulapeter.campfire.presentation.ui.chords.model.groupedByKey
import com.pandulapeter.campfire.presentation.ui.chords.model.namedAsShapes
import com.pandulapeter.campfire.presentation.ui.chords.model.withDegrees
import com.pandulapeter.campfire.presentation.ui.chords.model.withSearchedShapes
import com.pandulapeter.campfire.presentation.ui.pictures.SongImageSize
import com.pandulapeter.campfire.presentation.ui.pictures.imageSizesOf
import com.pandulapeter.campfire.presentation.ui.playing.ShapeNames
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.tabs.TabReading
import com.pandulapeter.campfire.presentation.ui.rendering.MAX_CUT_SECTION_COUNT

/**
 * A song ready to be laid out: what [SongLyrics] draws, which can be built on any thread (see [prepareSongLyrics]).
 *
 * @param isCut Whether [sections] stop short of the end of [song], see [LayoutBudget].
 * @param shouldShowChords False for lyrics-only mode, see [prepareSongLyrics].
 * @param notation The notation [song] is written in, which decides what is a chord in the brackets of a comment.
 * @param chordTuning The tuning [chords] were collected for, which their pending shapes are looked for in.
 * @param hasChords Whether the song has a chord the Chords section could draw on some instrument, which [chords] does not
 * say where there was no tuning to collect them for (an instrument without shapes): song details' dock still offers the
 * instrument then, since it is what brings the diagrams back.
 * @param notationChords How the chords over the lyrics are named, which an engraved ABC tune's chord symbols follow.
 * @param capoNaming How the dock's key chip names the song under a capo, see [CapoNaming].
 * @param joinedTimings The changes of tempo and time signature [sections] were laid out without, see [JoinedTiming].
 * @param backingPlays What [song]'s backing plays, for a page that plays it ([songBackingPlaysOf]); null where none was
 * asked for, or no grid of the song has a chord.
 */
class SongLyricsModel(
    val song: ChordProSong,
    val sections: List<RenderSection>,
    val isCut: Boolean,
    val shouldShowChords: Boolean,
    val notation: ChordNotation = ChordNotation.STANDARD,
    val chords: List<SongChord> = emptyList(),
    val chordTuning: ChordTuning? = null,
    val hasChords: Boolean = chords.isNotEmpty(),
    val scaleGroups: List<SongScaleGroup> = emptyList(),
    val notationChords: NotationChordSpelling = NotationChordSpelling.AS_WRITTEN,
    val capoNaming: CapoNaming = CapoNaming(),
    val joinedTimings: List<JoinedTiming> = emptyList(),
    val backingPlays: SongBackingPlays? = null,
) {

    /**
     * The one direction the song's body is laid out in, whatever the interface's (see `ChordProSong.textDirection`): a walk
     * over its lyrics, so made with the model, off the main thread, rather than per frame.
     */
    val textDirection: WritingDirection = song.textDirection

    /** Whether some chord's shape is still to be looked for, see [withSearchedShapes]. */
    val hasPendingShapes get() = chords.any { it.isShapePending }

    /**
     * This model with its pending shapes found: the very same song and sections, so that only the Chords section is
     * measured again, at the size it already had.
     */
    fun withSearchedShapes() = with(chords = chordTuning?.let { chords.withSearchedShapes(it) } ?: chords)

    /**
     * This model with no section headed, for a piece of a song drawn under a name of its own (the editor's Visual pane's
     * tabs and tunes): a section nothing but tablature or notation is then headed by nothing, as no fold toggle is offered.
     */
    fun withoutHeaders() = with(sections = sections.map { if (it is RenderSection.Lines) it.copy(header = null) else it })

    /**
     * This model with its backing's plays read again of the song's [text] and [tabs] once its ABC [tunes] are heard
     * ([songBackingPlaysOf]): the very same song and sections, so that a tune arriving after its page builds no song
     * again and lays nothing out but the play buttons it brings, and the card offering a backing where a tune is the
     * first thing the song plays, which the card then says ([RenderSection.BackingOffer.isPartial]).
     */
    fun withBackingTunes(text: String, tabs: TabPlayer?, tunes: Map<Int, PlayableTune>): SongLyricsModel {
        val plays = songBackingPlaysOf(song, text, tabs, tunes)
        val offer = sections.firstOrNull() as? RenderSection.BackingOffer
        val isPartial = plays?.heard?.isNotEmpty() == true
        return with(sections = if (offer == null || offer.isPartial == isPartial) sections else listOf(offer.copy(isPartial = isPartial)) + sections.drop(1), backingPlays = plays)
    }

    private fun with(
        sections: List<RenderSection> = this.sections,
        chords: List<SongChord> = this.chords,
        backingPlays: SongBackingPlays? = this.backingPlays,
    ) = SongLyricsModel(
        song = song,
        sections = sections,
        isCut = isCut,
        shouldShowChords = shouldShowChords,
        notation = notation,
        chords = chords,
        chordTuning = chordTuning,
        hasChords = hasChords,
        scaleGroups = scaleGroups,
        notationChords = notationChords,
        capoNaming = capoNaming,
        joinedTimings = joinedTimings,
        backingPlays = backingPlays,
    )
}

/**
 * Builds the sections of [song] the way [SongLyrics] lays them out. It touches nothing but its arguments, so it is
 * run away from the main thread: it is a pass over the whole song that would otherwise land on the frame being waited
 * for, after a transposition or a pause in typing.
 *
 * @param shouldShowChords False for lyrics-only mode, which drops the chords, the sections that are nothing else and
 * the key, capo, tempo and time of the metadata section.
 * @param showsTiming Whether a change of tempo or time signature further down the song is a line of its own that starts
 * a page ([RenderSection.Timing]): false with the metronome switched off, which lays the song out as if it had none.
 * @param chordTuning The tuning the song's chords are collected for its Chords section in (see [songChordsOf]),
 * which is the slow part of that section and so belongs here; null where the song has no such section.
 * @param notation The notation [song] is written in.
 * @param standardSong [song] before it was written in [notation], which its chords are read from, and before an override
 * of its capo: the scales read the file's own, which says how its `{key}` is meant ([SongKeys]).
 * @param inferredKey The key [standardSong]'s chords suggest where its file names none, in the standard notation and in
 * the frame of its chords: what a numbering counts them from (`ChordProNotation.toNotation`'s `fallbackKey`), so that the
 * Chords and Scales sections name a chord as the page does.
 * @param shapeCapo The fret the Chords section's shapes are fingered above, see [songChordsOf]'s `capo`.
 * @param namedSong [standardSong] as the page names its chords where that is [nameCapo] semitones below what sounds (the
 * shapes fingered above the capo, `SongPlayback.nameCapoFor`), which the Chords section's names are then read from
 * ([namedAsShapes]), as are the chords the Scales section names; everything else of a chord, its notes, its shape, and
 * its degree, and the scales themselves stay the sounding song's.
 * @param namedInferredKey [inferredKey] in the frame of [namedSong].
 * @param shapesKey The key of the shapes the page names, which the dock's key chip names, see
 * [CapoNaming.shapesKey].
 * @param isCapoShown See [CapoNaming.isCapoShown].
 * @param searchesShapes False to leave the shapes only the search finds for [SongLyricsModel.withSearchedShapes], for a
 * model built on the main thread.
 * @param suggestsScales Whether the scales the song is played over are worked out ([songScaleGroupsOf]), for its Scales
 * section: a walk over every chord, so done here, with the chords on only, and never for a songbook (over
 * [MAX_CUT_SECTION_COUNT] sections) or a song playing over `SongScaleGroups.MAX_PLAYED_CHORDS` chords (the
 * `:libs:chordpro` side's gate), where it grows past what the main thread can spare.
 * @param showsDegrees Whether each chord of the Chords section is labelled with the step of the key it stands on
 * ([withDegrees]), counted against [chordKeysOf]'s keys, the home the same walk finds first.
 * @param imageSizes What each picture the song names was read as, see [RenderSection.Image].
 * @param backingText The file [song] was read from, where the page plays its backing: what the backing plays of it is
 * worked out here too ([SongLyricsModel.backingPlays]), matching its sung sections to their bars being a pass of its own.
 * @param backingTabs The reader its tabs are read for there (`TabReading.player`), as the backing's loop reads them.
 * @param backingTunes Its ABC tunes as the backing's loop hears them (`BackingSource.tunes`).
 * @param offersBacking Whether the song is headed by the card offering a backing made from its chords
 * ([RenderSection.BackingOffer]) where it has a section waiting for one ([backingOfferOf]): the screen's own say, false
 * wherever nothing can be added (the PDF, the editor, read only mode).
 */
fun prepareSongLyrics(
    song: ChordProSong,
    shouldShowChords: Boolean,
    labels: DefaultSectionLabels,
    showsTiming: Boolean = true,
    chordTuning: ChordTuning? = null,
    notation: ChordNotation = ChordNotation.STANDARD,
    standardSong: ChordProSong = song,
    inferredKey: String? = null,
    searchesShapes: Boolean = true,
    suggestsScales: Boolean = false,
    showsDegrees: Boolean = false,
    shapeCapo: Int = 0,
    namedSong: ChordProSong = standardSong,
    nameCapo: Int = 0,
    namedInferredKey: String? = inferredKey,
    shapesKey: String? = null,
    notationChords: NotationChordSpelling = NotationChordSpelling.AS_WRITTEN,
    isCapoShown: Boolean = true,
    imageSizes: Map<String, SongImageSize> = emptyMap(),
    backingText: String? = null,
    backingTabs: TabPlayer? = null,
    backingTunes: Map<Int, PlayableTune> = emptyMap(),
    offersBacking: Boolean = false,
): SongLyricsModel {
    val collected = if (shouldShowChords && chordTuning != null) {
        songChordsOf(standardSong, notation, chordTuning, searchesShapes = searchesShapes, capo = shapeCapo, inferredKey = inferredKey)
    } else {
        emptyList()
    }
    val isSongbook = standardSong.blocks.count { it is ChordProBlock.Section } > MAX_CUT_SECTION_COUNT
    val degreesShown = showsDegrees && collected.isNotEmpty() && !notation.isNumbering
    // One walk answers the Scales section, the keys the chords are grouped by, and the degrees, so that a page pays for it
    // once; the grouping needs it whether or not degrees are shown, since a song naming no key has no home without it.
    val analysis = if (shouldShowChords && !isSongbook && (suggestsScales || collected.isNotEmpty())) songScaleAnalysisOf(standardSong, labels) else null
    val keys = if (collected.isNotEmpty()) chordKeysOf(standardSong, analysis, isSongbook) else null
    val grouped = collected.groupedByKey(keys, notation, nameCapo)
    val chords = (if (degreesShown) grouped.withDegrees(keys, notation) else grouped).namedAsShapes(namedSong, notation, nameCapo, namedInferredKey)
    val sectionBlocks = mutableListOf<IntRange>()
    val (fitted, isCut) = LayoutBudget.fit(song.withPictureSizes(imageSizes).toRenderSections(shouldShowChords, labels, showsTiming, imageSizes, placedChordsOf(standardSong, chords), sectionBlocks))
    val shown = fitted.withoutEmptyTimings()
    val openingIndex = if (showsTiming) shown.openingTimingIndex() else -1
    val timed = if (openingIndex < 0) shown else shown.toMutableList().apply { add(openingIndex, song.openingTiming()) }
    val backingPlays = backingText?.let { songBackingPlaysOf(song, it, backingTabs, backingTunes) }
    val backingOffer = if (offersBacking && shouldShowChords && !isSongbook && backingText != null) backingOfferOf(backingText, backingPlays) else null
    // The card is one section more above every other, which each list counted by the sections is moved down by.
    val offered = if (backingOffer == null) 0 else 1
    val sections = if (backingOffer == null) timed else listOf(backingOffer) + timed
    return SongLyricsModel(
        song = song,
        sections = sections,
        isCut = isCut,
        shouldShowChords = shouldShowChords,
        notation = notation,
        chords = chords,
        chordTuning = chordTuning,
        // The chords collected answer it where there are any, which spares the first model of a page, built in the frame
        // being waited for, a second walk over the song's chords; none collected is not an answer, since there may have
        // been no tuning to collect them for, or more chords than a section draws.
        hasChords = shouldShowChords && (chords.isNotEmpty() || hasSongChords(standardSong, notation, inferredKey)),
        scaleGroups = if (analysis != null && suggestsScales) songScaleGroupsOf(
            song = standardSong,
            labels = labels,
            notation = notation,
            analysis = analysis,
            inferredKey = inferredKey,
            namedSong = namedSong,
            nameCapo = nameCapo,
            namedInferredKey = namedInferredKey,
            // The sections are the shown song's and the groups the standard one's, the same blocks written another way.
            sectionBlocks = if (song.blocks.size == standardSong.blocks.size) {
                shownSectionBlocks(fitted, shown, sectionBlocks)
                    .let { if (openingIndex < 0) it else it.toMutableList().apply { add(openingIndex, IntRange.EMPTY) } }
                    .let { if (backingOffer == null) it else listOf(IntRange.EMPTY) + it }
            } else {
                emptyList()
            },
        ) else emptyList(),
        notationChords = notationChords,
        capoNaming = CapoNaming(shapesKey = shapesKey, isCapoShown = isCapoShown),
        // The budget only ever cuts the song's end off, so the sections left are still counted as the ranges are.
        joinedTimings = if (showsTiming) {
            emptyList()
        } else {
            joinedTimingsOf(song.blocks, sectionBlocks).filter { it.section < timed.size }.map { if (offered == 0) it else JoinedTiming(it.section + offered, it.timing) }
        },
        backingPlays = backingPlays,
    )
}

/**
 * The card heading the song of the file [text], whose backing plays [plays]: one where a lyric section holding chords
 * waits for a backing (`ChordProAddedBacking.isAnySectionWaiting`, what the editor's Add backing to every section
 * writes one for), partial where the song already plays something; null for a song with nothing to add.
 */
internal fun backingOfferOf(text: String, plays: SongBackingPlays?): RenderSection.BackingOffer? =
    if (ChordProAddedBacking.isAnySectionWaiting(text)) RenderSection.BackingOffer(isPartial = plays?.heard?.isNotEmpty() == true) else null

/**
 * The [ranges] of blocks each of [shown] was made from, [shown] being [sections] (whose [ranges] they are, one each) with
 * some left out ([withoutEmptyTimings]).
 */
private fun shownSectionBlocks(sections: List<RenderSection>, shown: List<RenderSection>, ranges: List<IntRange>): List<IntRange> {
    var next = 0
    return sections.indices.mapNotNull { index -> ranges[index].takeIf { shown.getOrNull(next) === sections[index] }?.also { next++ } }
}

/**
 * [this] without the changes of tempo or time signature that no line of the song follows before the next one or the
 * end: one after the last line, one whose stretch lyrics-only mode emptied, or one [LayoutBudget] cut off from what it
 * was written above. Each changes nothing that is played.
 */
internal fun List<RenderSection>.withoutEmptyTimings(): List<RenderSection> {
    if (none { it is RenderSection.Timing }) return this
    var isFollowedByLines = false
    return asReversed().filter { section ->
        when (section) {
            is RenderSection.Timing -> isFollowedByLines.also { isFollowedByLines = false }
            is RenderSection.Lines -> true.also { isFollowedByLines = true }
            else -> true
        }
    }.asReversed()
}

/**
 * Where [this] takes the line of the song's opening tempo and time signature: in front of its first lines, where a later
 * change has a line of its own and nothing written before the first line already is that line; -1 elsewhere.
 */
internal fun List<RenderSection>.openingTimingIndex(): Int {
    val first = indexOfFirst { it is RenderSection.Lines }
    if (first < 0 || take(first).any { it is RenderSection.Timing }) return -1
    return if (drop(first).any { it is RenderSection.Timing }) first else -1
}

/** The line of this song's opening tempo and time signature, as its header names them and the click reads them. */
private fun ChordProSong.openingTiming() = ChordProBlock.Timing(tempo = metadata.tempo, time = metadata.time).toRenderSection().copy(isOpening = true)

/**
 * The section each change of tempo or time signature in [sections] is in force from, one per [RenderSection.Timing] in
 * order: its own section, or 0 for a change written before the song's first line - inside an opening
 * `{start_of_verse}`, or under a comment above it - which stands in place above the first line, as it does in the PDF,
 * and is played from the song's start. The opening's own line ([RenderSection.Timing.isOpening]) is no change.
 */
internal fun timingSectionsOf(sections: List<RenderSection>): List<Int> {
    val timingSections = mutableListOf<Int>()
    var hasSeenLines = false
    sections.forEachIndexed { index, section ->
        when (section) {
            is RenderSection.Lines -> hasSeenLines = true
            is RenderSection.Timing -> if (!section.isOpening) timingSections += if (hasSeenLines) index else 0
            else -> Unit
        }
    }
    return timingSections
}

/** Everything a [SongLyricsModel] is built from, see [rememberSongLyricsModel]. */
data class SongLyricsInputs(
    val text: String,
    val transposition: Int,
    val spelling: UserPreferences.ChordSpelling,
    val shouldShowChords: Boolean,
    val labels: DefaultSectionLabels,
    val tabCapo: Int = 0,
    val tempoOverride: Int? = null,
    val capoOverride: Int? = null,
    val isCapoShown: Boolean = true,
    val shapeCapo: Int = 0,
    val shapeNames: ShapeNames? = null,
    val inferredChordsKey: String? = null,
    val inferredKey: String? = null,
    val showsTiming: Boolean = true,
    val chordTuning: ChordTuning? = null,
    val tabs: TabReading? = null,
    val suggestsScales: Boolean = false,
    val showsDegrees: Boolean = false,
    /** What each picture [text] names was read as ([imageSizesOf]), only those, so that a picture read for another song builds nothing again. */
    val imageSizes: Map<String, SongImageSize> = emptyMap(),
    /** The song's ABC tunes as heard (`rememberPlayableTunes`), which its backing plays: what its plays are read with. */
    val tunes: Map<Int, PlayableTune> = emptyMap(),
    /** Whether the song may open with the card offering a backing (`prepareSongLyrics`' `offersBacking`). */
    val offersBacking: Boolean = false,
)

/**
 * Whether a page's first model is built in place, so that it never shows an empty frame: the page is on screen or
 * headed for, or it is the one before the target page, which a step back from the top of a song scrolls to its end
 * at the moment of the press - a page with no model yet has no end to scroll to.
 */
fun buildsModelInPlace(page: Int, currentPage: Int, targetPage: Int, isVisible: Boolean) =
    page == currentPage || page == targetPage || page == targetPage - 1 || isVisible
