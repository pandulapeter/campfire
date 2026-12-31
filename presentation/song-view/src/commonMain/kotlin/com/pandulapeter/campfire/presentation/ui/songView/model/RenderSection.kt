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

import com.pandulapeter.campfire.presentation.ui.songView.SongChordsSection
import com.pandulapeter.campfire.presentation.ui.songView.SongSectionContent
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.presentation.ui.pictures.SongImageSize
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.presentation.ui.chords.ChordCell
import com.pandulapeter.campfire.presentation.ui.drawing.RunPiece
import com.pandulapeter.campfire.presentation.ui.drawing.runPieces
import com.pandulapeter.campfire.presentation.ui.notation.AbcTune
import com.pandulapeter.campfire.presentation.ui.notation.abcTune
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songLayout.chordSlotCount
import com.pandulapeter.campfire.presentation.ui.songLayout.environmentLabel
import com.pandulapeter.campfire.presentation.ui.songLayout.foldableKind
import com.pandulapeter.campfire.presentation.ui.songLayout.groupIntoRuns
import com.pandulapeter.campfire.presentation.ui.songLayout.runSlotCount
import com.pandulapeter.campfire.presentation.ui.songLayout.wholeFoldableKind

/**
 * [text] with its runs of whitespace collapsed into single spaces and cut to [DESCRIPTION_LENGTH] characters, an ellipsis
 * marking the cut, short enough for a screen reader to read as the name of a button. The cut never falls between the two
 * halves of a surrogate pair, which would leave half a character for the screen reader to stumble over.
 */
internal fun shortenedForDescription(text: String): String {
    val collapsed = text.trim().split(WHITESPACE).joinToString(" ")
    if (collapsed.length <= DESCRIPTION_LENGTH) return collapsed
    val end = if (collapsed[DESCRIPTION_LENGTH - 1].isHighSurrogate()) DESCRIPTION_LENGTH - 1 else DESCRIPTION_LENGTH
    return collapsed.take(end) + "…"
}

private const val DESCRIPTION_LENGTH = 40
private val WHITESPACE = Regex("\\s+")

/**
 * One section of the song. The column layout places sections whole, or as the chunks they may be cut into as a last
 * resort (see [SongUnits]).
 *
 * Immutable, and marked so on every class rather than on the interface alone, since the compiler would infer the lists
 * they hold as unstable: they are built fresh by [toRenderSections] and never changed, which is what lets a section
 * whose content did not change skip recomposition.
 */
@Immutable
sealed interface RenderSection {

    /**
     * The diagrams a `{chord}` asks for where it stands, named by their index in [SongLyricsModel.chords] ([places])
     * until [withPlacedDiagrams] gives them their cells. It is cut between its rows of diagrams like any section, its rows
     * drawn as slots the way a run of tablature is drawn as systems (see [SongChordsSection]).
     */
    @Immutable
    data class Chords(
        val cells: List<ChordCell>,
        val places: List<Int> = emptyList(),
    ) : RenderSection {

        /** One slot per row the diagrams can wrap into ([chordSlotCount]). */
        val itemCount = chordSlotCount(cells.size)

        /** Every row may start a piece: a row of diagrams is a line. */
        val chunkStarts = sectionChunkStarts(List(itemCount) { SectionItemKind.CONTENT })
    }

    /** A titled block of lines: an environment, an implicit paragraph, or a repeated chorus. */
    @Immutable
    data class Lines(
        val header: String?,
        /** What the section is folded away by, see [FoldedRuns]. */
        val foldKey: String,
        /** The lines, and the comments that stand between them inside the section, in the order the file has them. */
        val parts: List<SectionPart>,
        /** Choruses (and their recalls) are drawn on a raised card so that they stand out. */
        val isOnCard: Boolean,
        /**
         * The ordinal of the `{x_campfire_over}` of a lyric section sung over a grid (`SungOver.ordinal`), whose heading
         * plays it; null for any other, and for the rest of a section something cut, which its first piece heads.
         */
        val sung: Int? = null,
        /** Which play of [sung] the section is drawn for (`SongHeardBar.occurrence`): 0 where written, one more for each recall. */
        val sungOccurrence: Int = 0,
        /**
         * Where the first of the blocks the section was made from stands among the song's top-level blocks, which names
         * it in terms of the text it was read from (`songDetails.SongTextLines`); null for one built by hand.
         */
        val block: Int? = null,
    ) : RenderSection {

        /** Text-dependent values are built with the section, never again during zoom or theme recomposition. */
        val lines = parts.flatMap { (it as? SectionPart.Lines)?.lines.orEmpty() }

        /**
         * What [SongSectionContent] draws the section as, one under the other: every comment between two of its lines,
         * every line, and every run of tablature or grid lines as the pieces it may be cut into ([runSlotCount]).
         */
        val itemKinds = parts.flatMap { part ->
            when (part) {
                // A key change is kept with the line it is written above, as a comment is.
                is Comment, is KeyChange -> listOf(SectionItemKind.COMMENT)
                is SectionPart.Lines -> part.runs.flatMap { run ->
                    val kind = run.first().foldableKind()
                    if (kind != null) {
                        List(run.runSlotCount(kind)) { SectionItemKind.RUN }
                    } else {
                        run.map { line -> if (line == ChordProLine.Blank) SectionItemKind.BLANK else SectionItemKind.CONTENT }
                    }
                }
            }
        }
        val itemCount get() = itemKinds.size

        /** What each of the section's items is, in the order [itemKinds] counts them, see [SectionItem]. */
        val sectionItems: List<SectionItem> = buildSectionItems(parts, foldKey)

        /** Where the section may be cut, see [sectionChunkStarts]. */
        val chunkStarts = sectionChunkStarts(itemKinds)
        val wholeFoldableKind = lines.wholeFoldableKind()
        val firstEnvironmentLabel = lines.firstNotNullOfOrNull { it.environmentLabel }

        /** The words of the section's first sung line, which name a fold toggle that has no header to read. */
        val firstLyric = lines.firstNotNullOfOrNull { line -> (line as? ChordProLine.Lyrics)?.text?.trim()?.takeIf { it.isNotEmpty() } }
            ?.let(::shortenedForDescription)
    }

    /**
     * A comment between two sections, or one inside a section as one of its [SectionPart]s, its [text] without the
     * markup that gave it its [formatting]. One that [isCutNotice] is none of the song's: it ends one too long to be laid
     * out whole (see [LayoutBudget]) and says so to its reader alone, so it is on no page of the audience's and counts for
     * nothing in how the song is set.
     */
    @Immutable
    data class Comment(
        val text: String,
        val style: CommentStyle,
        val formatting: List<ChordProLine.Lyrics.Formatting> = emptyList(),
        val isCutNotice: Boolean = false,
    ) : RenderSection, SectionPart

    /**
     * Where a `{transpose}` further down the song changes its key, naming the [key] it is in from there on: between two
     * sections, or inside the one it was written in as one of its [SectionPart]s, the way a comment stands in either.
     */
    @Immutable
    data class KeyChange(val key: String) : RenderSection, SectionPart

    /**
     * Where a `{tempo}` or a `{time}` further down the song changes how it is played, naming both from there on as the
     * click plays them: the [tempo] held to the click's range, null where the song never names one, and the [time]
     * signature the click counts, the common time where the song names none. Always a unit of its own between two
     * sections, a line where it stands (see [SongUnits.timingSections]), and never folded or cut. [isOpening] where it
     * names the song's opening tempo and time signature, which a song with a later change shows above its first line so
     * that the opening has a line to pick it by too: no change, so the click keeps the opening's own tempo there, with
     * its setlist or library override.
     */
    @Immutable
    data class Timing(val tempo: String?, val time: String, val isOpening: Boolean = false) : RenderSection

    /**
     * A picture the song names, a unit of its own between sections, never cut or folded, and kept in lyrics-only mode,
     * where it may be all there is. [size] is what the picture was read as before the model was built, null where it is
     * still being read; part of the content, so a picture added or deleted measures the unit again.
     */
    @Immutable
    data class Image(val image: ChordProBlock.Image, val size: SongImageSize?) : RenderSection

    /**
     * The card offering a backing made from the song's chords, the song's first unit where the screen offers one
     * ([prepareSongLyrics]' `offersBacking`) and the song has a section to give one to: a unit of its own, never cut or
     * folded, and nothing the backing plays. [isPartial] where the song already plays some of its sections, which the card
     * then says.
     */
    @Immutable
    data class BackingOffer(val isPartial: Boolean) : RenderSection
}

/** A piece of a [RenderSection.Lines]: a run of its lines, or a comment standing between two of them. */
@Immutable
sealed interface SectionPart {

    /**
     * Lines standing after a key change of [tuneOffset] semitones, which moves an ABC tune among them (`abcTunesOf`), and
     * where they are of a lyric section sung over a grid, each one's name in it ([sung], one per line), else none.
     */
    @Immutable
    data class Lines(val lines: List<ChordProLine>, val tuneOffset: Int = 0, val sung: List<SungLine> = emptyList()) : SectionPart {
        /** Run boundaries depend on the lines alone, including their environment labels. */
        val runs = lines.groupIntoRuns()
    }
}

/**
 * One item of a [RenderSection.Lines], worked out with the section rather than while it is composed: a section that may
 * be cut is composed as one chunk per item, and a chunk that had to walk the section to find its own items would make a
 * section of thousands of lines cost the square of that on every step of a pinch.
 */
@Immutable
sealed interface SectionItem {

    /** A comment or a key change standing between two lines. */
    @Immutable
    data class Inline(val part: SectionPart) : SectionItem

    /** A line that is not part of a run of tablature or a grid, named as its backing names it where it is sung over one. */
    @Immutable
    data class Line(val line: ChordProLine, val sung: SungLine? = null) : SectionItem

    /**
     * The [slot]-th of the [slotCount] pieces of a run of tablature or grid lines, folded under [runFoldKey].
     *
     * @param pieces What of the section's tabs, grids, and notation that strokes may be drawn on is in the run.
     * @param tune The run's ABC tune under the key change it stands after, null for a run that is no tune: one instance
     * shared by every slot of the run, worked out once when the model is built, since a long tune is cut into hundreds of
     * slots and each would otherwise join its whole text again, and hash it afresh, on every pass that asks for it.
     */
    @Immutable
    data class RunSlot(
        val run: List<ChordProLine>,
        val kind: FoldableKind,
        val slot: Int,
        val slotCount: Int,
        val runFoldKey: String,
        val tune: AbcTune?,
        val pieces: List<RunPiece> = emptyList(),
    ) : SectionItem {

        /**
         * Whether the run is headed by a fold toggle of its own. A single unnamed row of a grid among a section's lines
         * reads as one of them, the bars counted over the lyric under it, and a "Grid" toggle over every such row of a
         * song would bury its words; one the file names keeps its heading.
         */
        val isFoldable get() = kind != FoldableKind.GRID || run.size > 1 || run.first().environmentLabel != null
    }
}

/**
 * The items of the section folded as [sectionFold] that consists of [parts], one for each of its [RenderSection.Lines.itemKinds].
 * Every run's fold is counted, drawn or not, since a run is named by how many runs of its name came before it in the section.
 */
private fun buildSectionItems(parts: List<SectionPart>, sectionFold: String): List<SectionItem> {
    val runNameCounts = mutableMapOf<String, Int>()
    val foldableRuns = parts.filterIsInstance<SectionPart.Lines>().flatMap { part ->
        part.runs.mapNotNull { run -> run.first().foldableKind()?.let { kind -> RunPiece.Place(run, kind, run.abcTune()?.let { AbcTune(it, part.tuneOffset) }) } }
    }
    val runs = foldableRuns.zip(foldableRuns.runPieces()).iterator()
    return parts.flatMap { part ->
        when (part) {
            is RenderSection.Comment, is RenderSection.KeyChange -> listOf(SectionItem.Inline(part))
            is SectionPart.Lines -> part.runs.runningFold(0) { start, run -> start + run.size }.zip(part.runs).flatMap { (start, run) ->
                val kind = run.first().foldableKind()
                if (kind == null) {
                    run.mapIndexed { index, line -> SectionItem.Line(line, part.sung.getOrNull(start + index)) }
                } else {
                    val runFoldKey = runNameCounts.nextRunFoldKey(sectionFold = sectionFold, label = run.first().environmentLabel, kind = kind)
                    val slotCount = run.runSlotCount(kind)
                    val (place, pieces) = runs.next()
                    List(slotCount) { slot -> SectionItem.RunSlot(run = run, kind = kind, slot = slot, slotCount = slotCount, runFoldKey = runFoldKey, tune = place.tune, pieces = pieces) }
                }
            }
        }
    }
}
