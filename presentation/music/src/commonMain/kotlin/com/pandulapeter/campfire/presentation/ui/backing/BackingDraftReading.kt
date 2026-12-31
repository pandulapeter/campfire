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

import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockTimings
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProGrids
import com.pandulapeter.campfire.chordpro.grid.ChordProSectionTimings
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSuggestions
import com.pandulapeter.campfire.chordpro.grid.ChordProTextReading
import com.pandulapeter.campfire.chordpro.grid.GridSection
import com.pandulapeter.campfire.chordpro.grid.GridSectionTiming
import com.pandulapeter.campfire.chordpro.grid.LyricSection
import com.pandulapeter.campfire.chordpro.grid.SectionMatches
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.grid.SungSuggestion
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf
import com.pandulapeter.campfire.presentation.ui.rendering.inferredKeyOf

/**
 * One draft [text] read once ([song]), what [BackingDraftText]'s readers say of it worked out from that one parse, each
 * the first time it is asked, so that the Backing screen and its edits share one reading of a text instead of parsing it
 * for every reader ([BackingDraft.readingOf]).
 */
class BackingDraftReading(val text: String) {

    /** [text] as `:libs:chordpro` reads it, once for all it is asked below. */
    val textReading = ChordProTextReading(text)

    val song: ChordProSong get() = textReading.song

    /** The parts of [text] as it writes them, which the page and its panels each lay out. */
    val blocks: List<SongBlock> get() = textReading.blocks

    /** The tempo and time signature each of [blocks] plays in ([ChordProBlockTimings.timingsOf]). */
    val blockTimings: List<GridSectionTiming> by lazy { ChordProBlockTimings.timingsOf(textReading) }

    /** The grids of [text], in the order it writes them ([ChordProGridSections.sectionsOf]). */
    val gridSections: List<GridSection> by lazy { ChordProGridSections.sectionsOf(textReading) }

    private val firstGrid by lazy { ChordProGrids.gridsOf(song).firstOrNull() }

    /** The style [text] defines and names, normalized as it is read; null where it plays a built-in by id or none. */
    val style: BackingStyle? by lazy { ChordProBacking.styleNameOf(song)?.let { ChordProBacking.styleIn(text, it) } }

    /** The style each grid section names in its style line, by its environment; null for one playing the song's. */
    val sectionStyles: List<String?> by lazy { ChordProGridSections.stylesOf(textReading) }

    /** The style each lyric section sung over a grid names in its own style line, each once. */
    val sungStyles: List<String> by lazy { ChordProSungSections.stylesOf(textReading) }

    /**
     * The lyric sections of [text] in the order they are sung, each with the grid it is sung over
     * ([ChordProSungSections.sectionsOf]), matched to grids only as [sungSuggestions] needs ([SectionMatches.SUGGESTIONS]):
     * what a sheet offers a section is [matchedSectionOf]'s, worked out only when asked.
     */
    val lyricSections: List<LyricSection> by lazy { ChordProSungSections.sectionsOf(textReading, SectionMatches.SUGGESTIONS) }

    private val matchedSections: List<LyricSection> by lazy { ChordProSungSections.sectionsOf(textReading, SectionMatches.ALL) }

    /** [lyric], one of [lyricSections], with every grid and tab its chords match or come close to ([SectionMatches.ALL]). */
    fun matchedSectionOf(lyric: LyricSection): LyricSection = matchedSections.firstOrNull { it.block == lyric.block } ?: lyric

    /** The name each grid is found by, by its environment ([ChordProSungSections.gridNamesOf]). */
    val gridNames: Map<Int, String> by lazy { ChordProSungSections.gridNamesOf(textReading) }

    /** The label each tab is found by where no grid answers to it, by its environment ([ChordProSungSections.tabNamesOf]). */
    val tabNames: Map<Int, String> by lazy { ChordProSungSections.tabNamesOf(textReading) }

    /** The name each ABC tune is found by where neither a grid nor a tab answers to it ([ChordProSungSections.tuneNamesOf]). */
    val tuneNames: Map<Int, String> by lazy { ChordProSungSections.tuneNamesOf(textReading) }

    /** The grids some lyric sections with no backing match first ([ChordProSungSuggestions.suggestionsOf]). */
    val sungSuggestions: List<SungSuggestion> by lazy { ChordProSungSuggestions.suggestionsOf(lyricSections, gridNames) }

    /** Every style a section names, a grid's or a sung one's: the styles the sections play besides the song's. */
    val playedSectionStyles: Set<String> by lazy { sectionStyles.filterNotNull().toSet() + sungStyles }

    /**
     * Every style the text references anywhere ([ChordProBacking.styleReferencesIn]): the song's, the sections', and a
     * later version's directives'. A style none of them names is one nothing plays, which may be taken out.
     */
    val referencedStyles: Set<String> by lazy { ChordProBacking.styleReferencesIn(text) }

    /**
     * Every style of the chart a step grid can edit, each a style [text] defines, by name: the song's ([style]) first,
     * then the sections' own in the order the chart first names them. A section naming a built-in by its id alone, or
     * nothing [text] defines, has none here, and plays as `backingLoopOf` resolves it.
     */
    val styles: List<BackingStyle> by lazy {
        val own = playedSectionStyles.mapNotNull { ChordProBacking.styleIn(text, it)?.normalized() }
        (listOfNotNull(style) + own).distinctBy { it.name }
    }

    /**
     * Every style [text] defines, played or not: [styles], then the blocks nothing plays, which a song's file keeps until
     * one is removed, in the order they are written.
     */
    val heldStyles: List<BackingStyle> by lazy {
        (styles + ChordProBacking.stylesIn(text).map { it.normalized() }).distinctBy { it.name }
    }

    /** Whether [text] holds anything a backing is made of: a style, or a part played as it is written (a grid, a tab, or notation). */
    val holdsBacking: Boolean by lazy {
        gridSections.isNotEmpty() || heldStyles.isNotEmpty() ||
            blocks.any { block -> block.contents.any { it is SongBlockContent.Other && (it.kind == SongBlockContent.Kind.TAB || it.kind == SongBlockContent.Kind.SHEET_MUSIC) } }
    }

    /** The style named [name] ([heldStyles]), or the song's where [name] is null or names none of them. */
    fun styleNamed(name: String?): BackingStyle? = name?.let { heldStyles.firstOrNull { held -> held.name == it } } ?: style

    /**
     * The tempo the grid plays at, as `backingLoopOf` reads it, the header's in a song with no grid yet (what a grid
     * added will play at): 120 where it names none.
     */
    val tempo: Int by lazy {
        val written = if (firstGrid == null) song.metadata.tempo else firstGrid?.tempo
        MetronomePattern.coerceBpm(written?.let(ChordProTempo::parse) ?: MetronomePattern.DEFAULT_BPM)
    }

    /**
     * The time signature the grid plays in, as `backingLoopOf` reads it, the header's in a song with no grid yet: 4/4
     * where it names none.
     */
    val timeSignature: TimeSignature by lazy {
        timeSignatureOf(if (firstGrid == null) song.metadata.time else firstGrid?.time) ?: TimeSignature.COMMON_TIME
    }

    /**
     * The song's own tempo: the header's, whatever a change before the first grid has it play at ([tempo]), so that what
     * writes the header starts from what it says. A header with no line of it takes the body's first, as the parser and
     * `ChordProMetadataFields.set` do; 120 where the song names none.
     */
    val songTempo: Int by lazy {
        MetronomePattern.coerceBpm(song.metadata.tempo?.let(ChordProTempo::parse) ?: MetronomePattern.DEFAULT_BPM)
    }

    /** The song's own time signature: the header's, whatever a grid plays in ([timeSignature]), read as [songTempo] is: 4/4 where none. */
    val songTimeSignature: TimeSignature by lazy { timeSignatureOf(song.metadata.time) ?: TimeSignature.COMMON_TIME }

    /** The tempo and time signature each grid plays in, by its environment ([ChordProSectionTimings.timingsOf]). */
    val sectionTimings: List<GridSectionTiming> by lazy { ChordProSectionTimings.timingsOf(textReading) }

    /** The tempo the grid [environment] plays at, as `backingLoopOf` reads it: [tempo] where it names none of its own. */
    fun tempoOf(environment: Int?): Int =
        environment?.let(sectionTimings::getOrNull)?.tempo?.let(ChordProTempo::parse)?.let(MetronomePattern::coerceBpm) ?: tempo

    /** The time signature the grid [environment] plays in, as `backingLoopOf` reads it: [timeSignature] where it names none. */
    fun timeSignatureOf(environment: Int?): TimeSignature =
        timeSignatureOf(environment?.let(sectionTimings::getOrNull)?.time) ?: timeSignature

    /** The `{key}` [text] names, or null where it names none. */
    val namedKey: String? by lazy { song.metadata.key?.trim()?.takeIf { it.isNotEmpty() } }

    /**
     * The key [text] is in: [namedKey], else the one its chords are heard in, as a song naming none is read everywhere
     * else (song details, the editor, the Scales section): its home. Null only where neither tells one.
     */
    val key: String? by lazy { namedKey ?: inferredKeyOf(song) }

    /** The key the chords of [text] are heard in whatever it names ([key]), null where they tell none. */
    val chordsKey: String? by lazy {
        if (namedKey == null) key else inferredKeyOf(BackingDraftReading(ChordProMetadataFields.set(text, mapOf(ChordProMetadataFields.Field.KEY to null))).song)
    }
}
