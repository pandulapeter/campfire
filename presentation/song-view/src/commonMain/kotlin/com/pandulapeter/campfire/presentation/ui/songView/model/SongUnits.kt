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

import com.pandulapeter.campfire.presentation.ui.songView.SongLyrics
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import com.pandulapeter.campfire.presentation.ui.songView.grid.SectionSizesPool
import androidx.compose.foundation.layout.size

/** The key a section is emitted under in [SongLyrics]: its content's hash, and which of the sections equal to it it is. */
internal data class SectionKey(
    val hash: Int,
    val occurrence: Int,
)

/** The key of a chunk of a section ([SongUnits]): its section's, and the first of the section's items it holds. */
internal data class UnitKey(
    val section: SectionKey,
    val firstItem: Int,
)

/** The key of the card a piece of a section is drawn on: its section's, and which of its pieces it is. */
internal data class CardKey(
    val section: SectionKey,
    val piece: Int,
)

/**
 * What a chunk of a section holds, which is what its measurements are reused by (see [SectionSizesPool]): the section
 * ([SharedSections]) and its items from [firstItem] to [lastItem], the folds of the section, which are part of what it holds since they
 * change its height, and what its tune slots draw ([unitContentsOf]).
 */
internal data class UnitContent(
    val section: SharedSection,
    val firstItem: Int,
    val lastItem: Int,
    /** The keys of [foldedSections][FoldedRuns] that fold this section or a run inside it, see [foldedKeysOf]. */
    val foldedKeys: Set<String>,
    /** What each ABC tune slot among the items draws, null for one drawn as its text; null for a chunk holding no tune. */
    val notation: List<NotationMeasureToken?>? = null,
)

/**
 * The chunks the sections of a song are composed and laid out as: every line of a section that may be cut, and every
 * other section whole. The chunks of section `s` are [sectionStarts]`[s]` to [sectionStarts]`[s + 1]`, each of them the
 * section's items in [itemRanges] and each belonging to the section in [unitSections], and the section may only be cut
 * in front of the ones [isCuttableBefore] says so of (see [sectionChunkStarts]). Every line is a chunk of its own, rather
 * than every stretch between two places a cut may fall, so that the layout knows where every line starts, which is
 * where a step through a section taller than the screen brings the next page to (see [SongRows.lineTops]).
 *
 * What a layout is judged by is in the chunks too. [lineCount] is how many lines of lyrics a chunk is, with or without
 * their chords: a line of a [RenderSection.Lines] is one, and an empty line, a comment, a key change, a piece of a run
 * of tablature or grid lines (which [RenderSection.Lines.itemKinds] tells apart as [SectionItemKind.RUN]), a row of
 * chord diagrams, the song's metadata and everything else between two sections are none, since a piece of a section
 * left with only one of those is no stranded line of the song. A section that is not cut is one chunk of all of its
 * lines. [playedLineCount] is how many lines a chunk is that take a moment to play, a piece of a run of tablature or
 * grid lines among them (an engraved staff system as its bars, two a line, a tune's title none), which is what a song that scrolls by itself spends its time on: none in a section folded away. [isStanzaBreakBefore] says of a chunk whether a cut in front of it falls where the song's writer already
 * marked a boundary - after an empty line, or in front of a comment - which is never true of a section's first chunk,
 * since that is no cut of the section at all.
 *
 * A section on a card is drawn on as many cards as it has chunks, since no more pieces of it can ever be placed than
 * that: its first is [cardStarts]`[s]` of the [cardCount] the layout is handed, -1 for a section drawn without a card.
 *
 * [timingSections] are the sections each change of tempo or time signature is in force from, and [isTimingSection] says
 * of every section whether it is one (see [timingSectionsOf]). A change is a line where it stands, laid out as any other
 * section is: the click follows what most of the screen is played in, not the page.
 */
internal class SongUnits(
    val sectionStarts: IntArray,
    val unitSections: IntArray,
    val itemRanges: List<IntRange>,
    val isCuttableBefore: BooleanArray,
    val lineCount: IntArray,
    val playedLineCount: IntArray = lineCount,
    val isStanzaBreakBefore: BooleanArray,
    val cardStarts: IntArray,
    val cardCount: Int,
    val timingSections: List<Int> = emptyList(),
    val isTimingSection: BooleanArray = BooleanArray(0),
    private val startsWithBackingOffer: Boolean = false,
) {

    /** About how many rows of text each section has folded away, see [hiddenRowsOf]; set by [of] alone, and none where empty. */
    private var hiddenRows = IntArray(0)

    /** About how many rows of text the section at [section] has folded away, a chorded line being two. */
    fun hiddenRowsAt(section: Int) = hiddenRows.getOrElse(section) { 0 }

    /** Which sections are pictures, see [isKeptWhole]; set by [of] alone, and only for a song that holds one. */
    private var isKeptWholeSection = BooleanArray(0)

    /**
     * Whether the section at [section] is a picture, which is fitted to one page and so never runs a page on past the
     * screen with what comes before it: cut across two pages, it would never be seen whole.
     */
    fun isKeptWhole(section: Int) = isKeptWholeSection.getOrElse(section) { false }

    /** Which sections are drawn, see [isDrawn]; set as the units are made, and none where empty. */
    internal var isDrawnSection = BooleanArray(0)

    /** Whether the section at [section] holds a picture or a tune, which a narrower column draws smaller or in more systems. */
    fun isDrawn(section: Int) = isDrawnSection.getOrElse(section) { false }

    /** Whether the last section is the notice of a song cut short ([RenderSection.Comment.isCutNotice]); set as the units are made. */
    internal var endsInCutNotice = false

    /** How many of the sections are the song's own. */
    val writtenSectionCount get() = sectionStarts.size - 1 - if (endsInCutNotice) 1 else 0

    /**
     * Whether the section at [section] is a change of tempo or time signature, which never shares a row: it says how
     * what is under it is played.
     */
    fun isTiming(section: Int) = isTimingSection.getOrElse(section) { false }

    /**
     * Whether the section at [section] belongs with the one after it: a change of tempo or time signature, and the card
     * offering a backing, which alone would leave the song's first page without the song.
     */
    fun isKeptWithNext(section: Int) = isTiming(section) || startsWithBackingOffer && section == 0

    companion object {

        /**
         * The chunks of [sections], where each section [isCuttable] says so is composed line by line, or a Chords
         * section row by row. A section [isFolded] says so of plays none of its lines, and a piece of a run plays the lines
         * [runSlotLines] gives it (an engraved staff system its bars, two a line). [hiddenRows] is how many rows a section
         * has folded away ([hiddenRowsOf]).
         */
        fun of(
            sections: List<RenderSection>,
            isFolded: (RenderSection) -> Boolean = { false },
            runSlotLines: (SectionItem.RunSlot) -> Int = { 1 },
            hiddenRows: (RenderSection) -> Int = { 0 },
            isCuttable: (RenderSection) -> Boolean,
        ): SongUnits {
            val sectionStarts = IntArray(sections.size + 1)
            val unitSections = mutableListOf<Int>()
            val itemRanges = mutableListOf<IntRange>()
            val isCuttableBefore = mutableListOf<Boolean>()
            val lineCount = mutableListOf<Int>()
            val playedLineCount = mutableListOf<Int>()
            val isStanzaBreakBefore = mutableListOf<Boolean>()
            val cardStarts = IntArray(sections.size) { -1 }
            var cardCount = 0
            sections.forEachIndexed { index, section ->
                val itemCount = when (section) {
                    is RenderSection.Lines -> section.itemCount
                    is RenderSection.Chords -> section.itemCount
                    else -> 1
                }
                val ranges = if (isCuttable(section) && itemCount > 1) List(itemCount) { item -> item..item } else listOf(0 until itemCount)
                val cutStarts = when (section) {
                    is RenderSection.Lines -> section.chunkStarts
                    is RenderSection.Chords -> section.chunkStarts
                    else -> null
                }
                val kinds = (section as? RenderSection.Lines)?.itemKinds
                val isSectionFolded = isFolded(section)
                ranges.forEach { range ->
                    unitSections += index
                    itemRanges += range
                    isCuttableBefore += range.first > 0 && cutStarts?.contains(range.first) == true
                    lineCount += kinds?.let { range.count { item -> it[item] == SectionItemKind.CONTENT } } ?: 0
                    playedLineCount += kinds?.takeUnless { isSectionFolded }?.let {
                        range.sumOf { item ->
                            when (it[item]) {
                                SectionItemKind.CONTENT -> 1
                                SectionItemKind.RUN -> runSlotLines(section.sectionItems[item] as SectionItem.RunSlot)
                                else -> 0
                            }
                        }
                    } ?: 0
                    isStanzaBreakBefore += kinds != null && range.first > 0 &&
                        (kinds[range.first - 1] == SectionItemKind.BLANK || kinds[range.first] == SectionItemKind.COMMENT)
                }
                sectionStarts[index + 1] = sectionStarts[index] + ranges.size
                if (section is RenderSection.Lines && section.isOnCard) {
                    cardStarts[index] = cardCount
                    cardCount += ranges.size
                }
            }
            return SongUnits(
                sectionStarts = sectionStarts,
                unitSections = unitSections.toIntArray(),
                itemRanges = itemRanges,
                isCuttableBefore = isCuttableBefore.toBooleanArray(),
                lineCount = lineCount.toIntArray(),
                playedLineCount = playedLineCount.toIntArray(),
                isStanzaBreakBefore = isStanzaBreakBefore.toBooleanArray(),
                cardStarts = cardStarts,
                cardCount = cardCount,
                timingSections = timingSectionsOf(sections),
                isTimingSection = BooleanArray(sections.size) { sections[it] is RenderSection.Timing },
                startsWithBackingOffer = sections.firstOrNull() is RenderSection.BackingOffer,
            ).apply {
                this.hiddenRows = IntArray(sections.size) { hiddenRows(sections[it]) }
                endsInCutNotice = (sections.lastOrNull() as? RenderSection.Comment)?.isCutNotice == true
                isDrawnSection = BooleanArray(sections.size) { index ->
                    val section = sections[index]
                    section is RenderSection.Image || section is RenderSection.Lines && section.sectionItems.any { it is SectionItem.RunSlot && it.tune != null }
                }
                if (sections.any { it is RenderSection.Image }) isKeptWholeSection = BooleanArray(sections.size) { sections[it] is RenderSection.Image }
            }
        }
    }
}

/**
 * The key each of [sections] is emitted under in [SongLyrics]: what it is (its content where nothing the reader changes
 * moves that), so a section inserted above the others does not hand each of their nodes the section that used to be its
 * neighbour, equal sections told apart by the order they come in.
 */
internal fun sectionKeysOf(sections: List<RenderSection>): List<SectionKey> {
    val occurrences = HashMap<Any, Int>()
    return sections.map { section ->
        val identity: Any = when (section) {
            // Kept by its kind rather than its content: a shape chosen is the same section, its diagrams crossfading
            // rather than composed afresh.
            is RenderSection.Chords -> RenderSection.Chords::class
            // By what the file calls it, so that the chords switched off or on, a transposition, or a notation is the
            // same section drawn differently, which springs to its new place: composed afresh, it would be placed there
            // at once, over the sections still on their way.
            is RenderSection.Lines -> RenderSection.Lines::class to section.foldKey
            // What these say moves with the transposition and the notation: keyed by it, two of them a semitone apart
            // would trade keys on a step, each gliding to where the other stood.
            is RenderSection.KeyChange -> RenderSection.KeyChange::class
            is RenderSection.Comment -> RenderSection.Comment::class
            // What it says changes once a tune of the song is heard, which is the same card saying it.
            is RenderSection.BackingOffer -> RenderSection.BackingOffer::class
            else -> section
        }
        val occurrence = (occurrences[identity] ?: 0) + 1
        occurrences[identity] = occurrence
        SectionKey(hash = identity.hashCode(), occurrence = occurrence)
    }
}

/** The key of each chunk of [units], by its section's key in [sectionKeys]. */
internal fun unitKeysOf(units: SongUnits, sectionKeys: List<SectionKey>) =
    List(units.unitSections.size) { unit -> UnitKey(section = sectionKeys[units.unitSections[unit]], firstItem = units.itemRanges[unit].first) }

/** The key of each card of [units], as many for a section on a card as it could be cut into. */
internal fun cardKeysOf(units: SongUnits, sectionKeys: List<SectionKey>) = buildList {
    sectionKeys.indices.forEach { section ->
        if (units.cardStarts[section] >= 0) {
            repeat(units.sectionStarts[section + 1] - units.sectionStarts[section]) { piece -> add(CardKey(section = sectionKeys[section], piece = piece)) }
        }
    }
}
