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

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.data.model.preferences.AudienceSettings
import com.pandulapeter.campfire.presentation.ui.audience.AudienceFrame
import com.pandulapeter.campfire.presentation.ui.audience.AudienceMode
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem

/**
 * The sections of an [AudienceFrame] that show [shown] of a song's [sections] in [mode].
 *
 * [AudienceMode.LYRICS] keeps the words that are sung and the headings, a section of nothing but chords or tablature
 * leaving its heading alone: a room waits through a solo better for knowing it is one. On a page with words such a
 * heading stays only between them, those before the first and after the last taking the room the words are read by.
 * [AudienceMode.LYRICS_AND_CHORDS] adds the chords, the lines and the grids of nothing else, and the comments, which are
 * the band's. Neither shows tablature, staff notation, or pictures: they are read by one player from
 * an arm's length, and would shrink the words everybody else came for. Of the headings, [settings] may leave out all, or those
 * with nothing under them.
 */
internal fun audienceSectionsOf(
    sections: List<RenderSection>,
    shown: List<ShownItems>,
    mode: AudienceMode,
    settings: AudienceSettings,
): List<PlacedAudienceSection> = shown.flatMap { (index, items) ->
    when (val section = sections.getOrNull(index)) {
        is RenderSection.Lines -> section.toAudienceSections(index, items, mode)
        is RenderSection.Comment -> listOfNotNull(
            section.toNote(mode)?.let { PlacedAudienceSection(AudienceFrame.Section(lines = listOf(it)), source = index, items = listOf(0)) },
        )
        else -> emptyList()
    }
}.withHeadingsOf(settings).withoutOuterHeadings()

private fun List<PlacedAudienceSection>.withHeadingsOf(settings: AudienceSettings) = when {
    !settings.areSectionNamesShown -> filter { it.items.isNotEmpty() }.map { it.copy(section = it.section.copy(heading = null)) }
    !settings.areWordlessSectionsShown -> filter { it.items.isNotEmpty() }
    else -> this
}

private fun List<PlacedAudienceSection>.withoutOuterHeadings() =
    if (any { it.items.isNotEmpty() }) dropWhile { it.items.isEmpty() }.dropLastWhile { it.items.isEmpty() } else this

/** The section's [items], cut where the file leaves a line blank, so that the stanzas of one environment stay apart. */
private fun RenderSection.Lines.toAudienceSections(source: Int, items: IntRange, mode: AudienceMode): List<PlacedAudienceSection> {
    val stanzas = mutableListOf(mutableListOf<Pair<Int, AudienceFrame.Line>>())
    items.forEach { index ->
        val item = sectionItems.getOrNull(index) ?: return@forEach
        if ((item as? SectionItem.Line)?.line == ChordProLine.Blank) {
            stanzas += mutableListOf<Pair<Int, AudienceFrame.Line>>()
        } else {
            item.toAudienceLine(mode)?.let { stanzas.last() += index to it }
        }
    }
    val written = stanzas.filter { it.isNotEmpty() }
    val heading = header?.trim()?.takeIf { it.isNotEmpty() }
    return if (written.isEmpty()) {
        listOfNotNull(heading?.let { PlacedAudienceSection(AudienceFrame.Section(heading = it), source, items = emptyList()) })
    } else {
        written.mapIndexed { index, lines ->
            PlacedAudienceSection(
                section = AudienceFrame.Section(heading = heading.takeIf { index == 0 }, lines = lines.map { it.second }),
                source = source,
                items = lines.map { it.first },
            )
        }
    }
}

private fun SectionItem.toAudienceLine(mode: AudienceMode): AudienceFrame.Line? = when (this) {
    is SectionItem.Line -> (line as? ChordProLine.Lyrics)?.toAudienceLine(mode)
    is SectionItem.Inline -> (part as? RenderSection.Comment)?.toNote(mode)
    is SectionItem.RunSlot -> if (mode == AudienceMode.LYRICS_AND_CHORDS && kind == FoldableKind.GRID) {
        run.filterIsInstance<ChordProLine.Grid>().getOrNull(slot)?.toAudienceLine()
    } else {
        null
    }
}

private fun ChordProLine.Lyrics.toAudienceLine(mode: AudienceMode): AudienceFrame.Line? = when {
    mode == AudienceMode.LYRICS -> if (text.isBlank()) null else withSingleSpaces(chords = emptyList())
    text.isNotBlank() -> withSingleSpaces(chords = chords)
    chords.isEmpty() -> null
    // Nothing is sung here, so where the chords stand over the blanks of the file says nothing either.
    else -> AudienceFrame.Line(text = chords.joinToString(CHORD_GAP) { it.name }, kind = AudienceFrame.LineKind.CHORDS)
}

/** A grid's row as text, or null for the strokes under it, which only the strumming hand reads. */
private fun ChordProLine.Grid.toAudienceLine(): AudienceFrame.Line? {
    if (tokens.any { it is GridToken.Strum }) return null
    val text = tokens.joinToString(" ") { token ->
        when (token) {
            is GridToken.Bar -> token.text
            is GridToken.Chord -> token.name.replace('~', ' ')
            GridToken.Beat -> "·"
            is GridToken.Repeat -> token.text
            is GridToken.Strum -> ""
            is GridToken.Text -> token.text
        }
    }
    return text.takeIf { it.isNotBlank() }?.let { AudienceFrame.Line(text = it, kind = AudienceFrame.LineKind.CHORDS) }
}

private fun RenderSection.Comment.toNote(mode: AudienceMode) =
    text.trim().takeIf { it.isNotEmpty() && mode == AudienceMode.LYRICS_AND_CHORDS }?.let { AudienceFrame.Line(text = it, kind = AudienceFrame.LineKind.NOTE) }

/**
 * The line with every run of blanks as one space and none at its ends, its [chords] and formatting moved along: the blanks a
 * file keeps its chords apart with are the spacing of a page set in columns, not of words read from across a room, where
 * whoever draws the line makes the room its chords need.
 */
private fun ChordProLine.Lyrics.withSingleSpaces(chords: List<ChordProLine.Lyrics.Chord>): AudienceFrame.Line {
    val single = StringBuilder()
    // Where each character of the line, and its end, went.
    val positions = IntArray(text.length + 1)
    text.forEachIndexed { index, character ->
        if (character.isWhitespace()) {
            if (single.isNotEmpty() && single.last() != ' ') single.append(' ')
            positions[index] = single.length
        } else {
            positions[index] = single.length
            single.append(character)
        }
    }
    val shown = single.toString().trimEnd()
    positions[text.length] = single.length
    return AudienceFrame.Line(
        text = shown,
        chords = chords.map { AudienceFrame.Chord(position = positions[it.position.coerceIn(0, text.length)].coerceAtMost(shown.length), name = it.name) },
        formatting = formatting.mapNotNull { formatting ->
            val style = formatting.style.toAudienceStyle() ?: return@mapNotNull null
            val start = positions[formatting.start.coerceIn(0, text.length)].coerceAtMost(shown.length)
            val end = positions[formatting.end.coerceIn(0, text.length)].coerceAtMost(shown.length)
            if (start < end) AudienceFrame.Formatting(start = start, end = end, style = style) else null
        },
    )
}

private fun ChordProLine.Lyrics.Formatting.Style.toAudienceStyle() = when (this) {
    ChordProLine.Lyrics.Formatting.Style.BOLD -> AudienceFrame.Formatting.Style.BOLD
    ChordProLine.Lyrics.Formatting.Style.ITALIC -> AudienceFrame.Formatting.Style.ITALIC
    ChordProLine.Lyrics.Formatting.Style.UNDERLINE -> AudienceFrame.Formatting.Style.UNDERLINE
    ChordProLine.Lyrics.Formatting.Style.STRIKETHROUGH,
    ChordProLine.Lyrics.Formatting.Style.SUPERSCRIPT,
    ChordProLine.Lyrics.Formatting.Style.SUBSCRIPT,
    ChordProLine.Lyrics.Formatting.Style.COLOR,
    -> null
}

/** Between two chords of a line of nothing else: more than a space, so that they read as separate names. */
private const val CHORD_GAP = "   "
