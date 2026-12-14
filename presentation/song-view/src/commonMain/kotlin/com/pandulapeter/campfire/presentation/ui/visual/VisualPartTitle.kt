/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Composable
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.presentation.localization.joinIsolated
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_section_untitled
import com.pandulapeter.campfire.presentation.resources.song_details_attachment_picture
import com.pandulapeter.campfire.presentation.resources.song_editor_section_abc
import com.pandulapeter.campfire.presentation.resources.song_editor_section_tab
import com.pandulapeter.campfire.presentation.resources.visual_part_repeated
import com.pandulapeter.campfire.presentation.resources.visual_part_text_block
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.sungPartLabelOf
import com.pandulapeter.campfire.presentation.ui.instrument.model.instrumentLabel
import com.pandulapeter.campfire.presentation.ui.players.instrumentWrittenFor
import com.pandulapeter.campfire.presentation.ui.sections.SectionKind
import com.pandulapeter.campfire.presentation.ui.sections.sectionKindNames

/**
 * What heads [part] on the Visual pane: an unlabelled block of no words to sing by what it is ("Tab", "Sheet music",
 * "Text block"), by its environment or else by the one kind of content it holds; a lyric section by its name, else its
 * place ("Section 2", never its first words, which stand right under the head; `sungPartLabelOf`); a recall by what it
 * repeats ("Chorus (repeated)"); any other block by its label, else its kind's name, else its place. A part whose start
 * line names an instrument (`{start_of_verse-guitar}`), or that is one item whose own start line does, is named for it
 * too; a negated or unknown selector names nothing.
 */
@Composable
fun visualPartTitleOf(parts: SongChartParts, part: SongPart): String = withInstrumentOf(part.songBlock, ownTitleOf(parts, part))

/**
 * [title] of [block], named for the instrument its start line, or the start line of the one item it is, is written for
 * ("Verse 1 · Guitar", "Tune · Reel · Piano"), as a tab written for one is; [title] alone for any other.
 */
@Composable
internal fun withInstrumentOf(block: SongBlock, title: String): String {
    val instrument = instrumentWrittenFor(block.selector ?: onlyItemOf(block)?.selector) ?: return title
    return listOf(title, instrumentLabel(instrument)).joinIsolated(" · ")
}

/** What heads [part] whoever it is written for, see [visualPartTitleOf]. */
@Composable
private fun ownTitleOf(parts: SongChartParts, part: SongPart): String {
    val lyric = (part as? SongPart.Lyrics)?.lyric
    val block = part.songBlock
    if (block.label == null) {
        environmentNameOf(block.environment)?.let { return it }
        onlyContentKindOf(block)?.let { return otherContentNameOf(it) }
    }
    if (lyric != null && !lyric.isRecall && block.isLyricSection) return sungPartLabelOf(parts, lyric.section)
    val names = sectionKindNames()
    if (block.recall != null) return textResource(Res.string.visual_part_repeated, block.label ?: names.getValue(SectionKind.CHORUS))
    return block.label
        ?: SectionKind.entries.firstOrNull { it.environment == block.environment }?.let(names::getValue)
        ?: block.environment?.replaceFirstChar { it.uppercaseChar() }
        ?: stringResource(Res.string.backing_section_untitled, part.block + 1)
}

/** The one kind of content [block] holds where it has no line of words and nothing else, as a tab outside a section. */
private fun onlyContentKindOf(block: SongBlock) = block.contents
    .filter { it.line in block.firstLine..block.lastLine }
    .takeIf { block.lines.isEmpty() && block.recall == null && it.isNotEmpty() }
    ?.map { (it as? SongBlockContent.Other)?.kind }
    ?.distinct()
    ?.singleOrNull()

/** What a block of [environment] is where it holds no words to sing (a tab, notation, prose), as a player would name it. */
@Composable
private fun environmentNameOf(environment: String?) = when (environment) {
    "tab" -> stringResource(Res.string.song_editor_section_tab)
    "abc", "ly" -> stringResource(Res.string.song_editor_section_abc)
    "svg" -> stringResource(Res.string.song_details_attachment_picture)
    "textblock" -> stringResource(Res.string.visual_part_text_block)
    else -> null
}

/**
 * The one item [block] holds where it holds nothing else, no line of words and no recall (a tab, a tune, a picture, or a
 * text block of its own): its head names it, so it stands under the head with no row naming it again.
 */
internal fun onlyItemOf(block: SongBlock): SongBlockContent.Other? = block.contents
    .filter { it.line in block.firstLine..block.lastLine }
    .takeIf { block.lines.isEmpty() && block.recall == null }
    ?.singleOrNull() as? SongBlockContent.Other
