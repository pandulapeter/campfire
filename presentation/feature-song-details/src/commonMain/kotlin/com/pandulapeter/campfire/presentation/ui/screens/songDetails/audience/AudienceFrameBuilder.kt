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
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem

/**
 * The sections of an [AudienceFrame] that show [shown] of a song's [sections], with as much of them as [settings] ask for.
 *
 * Without the chords it keeps the words that are sung and the headings, a section of nothing but chords or tablature
 * leaving its heading alone, wherever on the page it is: a room waits through an intro or a solo better for knowing it is one.
 * [AudienceSettings.areChordsShown] adds the chords, the lines and the grids of nothing else, and the comments, which are
 * the band's. Neither way shows tablature, staff notation, or pictures: they are read by one player from
 * an arm's length, and would shrink the words everybody else came for. The chords written over a tab or a staff are the whole
 * band's, though, and stand in its place as a grid ([runChords]), unless the page has that very grid already, as an imported
 * tune's does. Of the headings, [settings] may leave out all, or those
 * with nothing under them.
 */
internal fun audienceSectionsOf(
    sections: List<RenderSection>,
    shown: List<ShownItems>,
    settings: AudienceSettings,
    runChords: AudienceRunChords,
): List<PlacedAudienceSection> {
    val writtenGrid by lazy(LazyThreadSafetyMode.NONE) { writtenGridOf(sections, shown) }
    return shown.flatMap { (index, items) ->
        when (val section = sections.getOrNull(index)) {
            is RenderSection.Lines -> section.toAudienceSections(items, settings.areChordsShown) { run, slots ->
                val lines = runChords.rowsOf(run, slots).mapNotNull { it.toAudienceLine() }
                if (run.kind == FoldableKind.VERBATIM && writtenGrid.holds(lines)) emptyList() else lines
            }
            is RenderSection.Comment -> listOfNotNull(
                section.toNote(settings.areChordsShown)?.let { AudienceFrame.Section(lines = listOf(it)) },
            )
            else -> emptyList()
        }.map { PlacedAudienceSection(section = it, source = index) }
    }.withHeadingsOf(settings)
}

private fun List<PlacedAudienceSection>.withHeadingsOf(settings: AudienceSettings) = when {
    !settings.areSectionNamesShown -> filter { it.section.lines.isNotEmpty() }.map { it.copy(section = it.section.copy(heading = null)) }
    !settings.areWordlessSectionsShown -> filter { it.section.lines.isNotEmpty() }
    else -> this
}

/** The rows of every grid the file writes that is on the page. */
private fun writtenGridOf(sections: List<RenderSection>, shown: List<ShownItems>) = shown.flatMap { (index, items) ->
    val sectionItems = (sections.getOrNull(index) as? RenderSection.Lines)?.sectionItems.orEmpty()
    items.mapNotNull { item ->
        (sectionItems.getOrNull(item) as? SectionItem.RunSlot)?.takeIf { it.kind == FoldableKind.GRID }?.toAudienceLine(areChordsShown = true)
    }
}

private fun List<AudienceFrame.Line>.holds(lines: List<AudienceFrame.Line>) = lines.isNotEmpty() && windowed(lines.size).any { it == lines }

/**
 * The section's [items], cut where the file leaves a line blank, so that the stanzas of one environment stay apart; the
 * systems of a tab are one stanza, though, each being a single row of chords here. [chordRowsOf] gives the lines of a run of a
 * tab or a staff by the slots of it that are shown.
 */
private fun RenderSection.Lines.toAudienceSections(
    items: IntRange,
    areChordsShown: Boolean,
    chordRowsOf: (SectionItem.RunSlot, Set<Int>) -> List<AudienceFrame.Line>,
): List<AudienceFrame.Section> {
    val shownRuns = items.mapNotNull { sectionItems.getOrNull(it) as? SectionItem.RunSlot }.filter { it.kind != FoldableKind.GRID }.groupBy { it.runFoldKey }
    val stanzas = mutableListOf(mutableListOf<AudienceFrame.Line>())
    items.forEach { index ->
        val item = sectionItems.getOrNull(index) ?: return@forEach
        val run = shownRuns[(item as? SectionItem.RunSlot)?.runFoldKey]
        when {
            item.isBlank -> if (!isBetweenTabs(index)) stanzas += mutableListOf<AudienceFrame.Line>()
            run == null -> item.toAudienceLine(areChordsShown)?.let { stanzas.last() += it }
            // A run is written once, where its first slot on the page is.
            areChordsShown && run.first() === item -> stanzas.last() += chordRowsOf(run.first(), run.map { it.slot }.toSet())
        }
    }
    val written = stanzas.filter { it.isNotEmpty() }
    val heading = header?.trim()?.takeIf { it.isNotEmpty() }
    return if (written.isEmpty()) {
        listOfNotNull(heading?.let { AudienceFrame.Section(heading = it) })
    } else {
        written.mapIndexed { index, lines -> AudienceFrame.Section(heading = heading.takeIf { index == 0 }, lines = lines) }
    }
}

private fun RenderSection.Lines.isBetweenTabs(index: Int): Boolean {
    val before = sectionItems.subList(0, index).lastOrNull { !it.isBlank }
    val after = sectionItems.subList(index, sectionItems.size).firstOrNull { !it.isBlank }
    return listOf(before, after).all { (it as? SectionItem.RunSlot)?.kind == FoldableKind.TAB }
}

private val SectionItem.isBlank get() = (this as? SectionItem.Line)?.line == ChordProLine.Blank

private fun SectionItem.toAudienceLine(areChordsShown: Boolean): AudienceFrame.Line? = when (this) {
    is SectionItem.Line -> (line as? ChordProLine.Lyrics)?.toAudienceLine(areChordsShown)
    is SectionItem.Inline -> (part as? RenderSection.Comment)?.toNote(areChordsShown)
    is SectionItem.RunSlot -> if (areChordsShown && kind == FoldableKind.GRID) {
        run.filterIsInstance<ChordProLine.Grid>().getOrNull(slot)?.tokens?.toAudienceLine()
    } else {
        null
    }
}

private fun ChordProLine.Lyrics.toAudienceLine(areChordsShown: Boolean): AudienceFrame.Line? = when {
    !areChordsShown -> if (text.isBlank()) null else withSingleSpaces(chords = emptyList())
    text.isNotBlank() -> withSingleSpaces(chords = chords)
    chords.isEmpty() -> null
    // Nothing is sung here, so where the chords stand over the blanks of the file says nothing either.
    else -> AudienceFrame.Line(text = chords.joinToString(CHORD_GAP) { it.name }, kind = AudienceFrame.LineKind.CHORDS)
}

/** A grid's row as text, or null for the strokes under it, which only the strumming hand reads. */
private fun List<GridToken>.toAudienceLine(): AudienceFrame.Line? {
    if (any { it is GridToken.Strum }) return null
    val text = joinToString(" ") { token ->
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

private fun RenderSection.Comment.toNote(areChordsShown: Boolean) =
    text.trim().takeIf { it.isNotEmpty() && areChordsShown }?.let { AudienceFrame.Line(text = it, kind = AudienceFrame.LineKind.NOTE) }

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
