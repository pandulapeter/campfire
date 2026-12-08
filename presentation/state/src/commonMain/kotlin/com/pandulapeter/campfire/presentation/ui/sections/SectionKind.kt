/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.sections

import com.pandulapeter.campfire.chordpro.grid.SungSection
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_editor_section_bridge
import com.pandulapeter.campfire.presentation.resources.song_editor_section_chorus
import com.pandulapeter.campfire.presentation.resources.song_editor_section_intro
import com.pandulapeter.campfire.presentation.resources.song_editor_section_outro
import com.pandulapeter.campfire.presentation.resources.song_editor_section_pre_chorus
import com.pandulapeter.campfire.presentation.resources.song_editor_section_solo
import com.pandulapeter.campfire.presentation.resources.song_editor_section_verse
import org.jetbrains.compose.resources.StringResource

/**
 * The kinds of section the editor writes and the Backing screen's chart names, in the order a song runs through them.
 *
 * @param environment What a song writes the kind as (`{start_of_<environment>}`), and its name in English.
 */
enum class SectionKind(
    val environment: String,
    val title: StringResource,
) {
    INTRO("intro", Res.string.song_editor_section_intro),
    VERSE("verse", Res.string.song_editor_section_verse),
    PRE_CHORUS("pre-chorus", Res.string.song_editor_section_pre_chorus),
    CHORUS("chorus", Res.string.song_editor_section_chorus),
    BRIDGE("bridge", Res.string.song_editor_section_bridge),
    SOLO("solo", Res.string.song_editor_section_solo),
    OUTRO("outro", Res.string.song_editor_section_outro),
}

/**
 * The kind a label is the name of, or null where it names none: a grid has no kind of its own, so a chart's section is of
 * the kind its label spells, in the reader's language ([names]) or as a song writes it ("Chorus", "pre-chorus",
 * "Prechorus"), whatever its case, spaces, hyphens, and underscores. "Verse 2" is no kind: it is the player's own name.
 */
fun sectionKindOf(label: String?, names: Map<SectionKind, String>): SectionKind? {
    val wanted = label?.let(::comparable)?.takeIf { it.isNotEmpty() } ?: return null
    return SectionKind.entries.firstOrNull { kind -> wanted == comparable(kind.environment) || names[kind]?.let(::comparable) == wanted }
}

/**
 * What a chart's section is labelled with once picked: its own [name] where it has one, else its [kind]'s name in the
 * reader's language ([names]), else nothing.
 */
fun sectionLabelOf(kind: SectionKind?, name: String?, names: Map<SectionKind, String>): String? =
    name?.trim()?.takeIf { it.isNotEmpty() } ?: kind?.let(names::get)

/**
 * What a chart's section made of a song's [section] is labelled with (Chart from chords): the song's label where it gives
 * one, else its kind's name in the reader's language ([names]), a kind the editor has no name for in the song's own
 * wording, capitalized ("Interlude"); a paragraph, of no kind, none.
 */
fun sungSectionLabelOf(section: SungSection, names: Map<SectionKind, String>): String? = section.label?.trim()?.takeIf { it.isNotEmpty() }
    ?: when (val type = section.type) {
        SectionType.Verse -> names[SectionKind.VERSE]
        SectionType.Chorus -> names[SectionKind.CHORUS]
        SectionType.Bridge -> names[SectionKind.BRIDGE]
        is SectionType.Custom -> sectionKindOf(type.name, names)?.let(names::get) ?: type.name.replace('_', ' ').replaceFirstChar { it.uppercaseChar() }
        SectionType.Paragraph -> null
    }

private fun comparable(text: String) = text.filterNot { it.isWhitespace() || it == '-' || it == '_' }.lowercase()
