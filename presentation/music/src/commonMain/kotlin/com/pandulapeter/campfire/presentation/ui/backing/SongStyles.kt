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

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.domain.api.text.NaturalOrder
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * A style a song's file holds besides its own: [name] as the file names it (a block's name, or a built-in's id), shown
 * as [title] (a built-in by its style's name).
 */
@Immutable
data class SongStyle(val name: String, val title: String)

/**
 * The styles the song [text] holds besides the song's own ([withSongs] lists that one too), of [timeSignature]'s meter, by
 * title: each block it defines, and each built-in ([builtIns]) a section names by its id alone, titled as the style sheet
 * opens its copy ([SongBackingText.builtInCopiesOf]: apart from a block of the built-in's name). What a part's style chip
 * offers on the editor's Visual pane, under the song's own: the song's file is where its styles live, so nothing of the
 * library is listed.
 */
fun songStylesOf(text: String, builtIns: List<Pair<String, BackingStyle>>, timeSignature: TimeSignature, withSongs: Boolean = false): List<SongStyle> {
    val reading = BackingDraftReading(text)
    val left = if (withSongs) null else ChordProBacking.styleNameOf(reading.song)
    val own = ChordProBacking.stylesIn(text).filter { it.name != left && it.fits(timeSignature) }
    val ownNames = own.map { it.name }.toSet()
    val copies = SongBackingText.builtInCopiesOf(text, builtIns)
    val named = reading.referencedStyles.filter { it != left && it !in ownNames }.mapNotNull { id ->
        builtIns.firstOrNull { it.first == id }?.second?.takeIf { it.fits(timeSignature) }?.let { SongStyle(name = id, title = copies[id] ?: it.name) }
    }
    return (own.map { SongStyle(name = it.name, title = it.name) } + named).sortedWith(compareBy(NaturalOrder) { it.title.lowercase() })
}

/**
 * The style the song [text] plays by its own `{x_campfire_style}`, as [songStylesOf] names one (a built-in by the
 * name of its copy, through [builtIns]), or null where it plays the automatic style.
 */
fun songsStyleOf(text: String, builtIns: List<Pair<String, BackingStyle>>): SongStyle? {
    val name = ChordProBacking.styleNameOf(BackingDraftReading(text).song) ?: return null
    val title = ChordProBacking.styleIn(text, name)?.name ?: SongBackingText.builtInCopiesOf(text, builtIns)[name] ?: name
    return SongStyle(name = name, title = title)
}

/**
 * [name], or where a style of the song is named so already ([taken]), the first of "[name] 2", "[name] 3", … that is
 * not: a style started from a starting point the song holds a copy of already is a style of its own, never the same one.
 * A reserved name (`none`, [ChordProBacking.isReservedName]) is never given.
 */
fun numberedStyleName(name: String, taken: Collection<String>): String {
    if (name !in taken && !ChordProBacking.isReservedName(name)) return name
    return generateSequence(2) { it + 1 }.map { "$name $it" }.first { it !in taken && !ChordProBacking.isReservedName(it) }
}

/**
 * The name a copy of the style named [name] is given among the song's names ([taken]): numbered apart as any new style
 * is ([numberedStyleName]), from the name it was numbered from where [name] is itself one so numbered ("Ballad 2" beside
 * a "Ballad"), so that the copies of one style count on ("Ballad 3") rather than stacking numbers ("Ballad 2 2").
 */
fun duplicateStyleNameOf(name: String, taken: Collection<String>): String {
    val base = name.substringBeforeLast(' ').takeIf { it != name && name.substringAfterLast(' ').toIntOrNull()?.let { number -> number >= 2 } == true }
    return numberedStyleName(base?.takeIf { it in taken } ?: name, taken)
}

/**
 * Whether a style of the song read as [reading] named [from] may be named [name]: never a blank name, nor one another
 * style of the song holds already (a block of its own, or a name a line of it plays, a built-in's id among them), nor the
 * name a built-in it names by id is shown under ([builtIns]), compared as the file compares style names, so that a rename
 * never makes two styles one or two rows of one name. Its own name is free; `none` never is.
 */
fun isStyleNameFree(reading: BackingDraftReading, from: String, name: String, builtIns: List<Pair<String, BackingStyle>>): Boolean {
    val typed = BackingStyle(name = name, tracks = emptyList()).normalized().name
    if (typed.isEmpty() || ChordProBacking.isReservedName(typed)) return false
    val references = reading.referencedStyles
    val titles = builtIns.filter { (id, _) -> id in references && id != from }.map { it.second.normalized().name }
    val taken = ChordProBacking.stylesIn(reading.text).map { it.normalized().name } + references + titles
    return typed == from || typed !in taken
}

/**
 * The song [text] with its style named [from] named [name] wherever it names it: the `{x_campfire_start_of_style}` block and
 * every `{x_campfire_style}` line, the song's, a grid's, a sung section's, and a later version's
 * (`ChordProBacking.withStyleRenamed`). A built-in the song names by its id alone ([builtIns]) becomes a block of the song's
 * own, a copy of it under the new name. [text] itself where [isStyleNameFree] says no.
 */
fun withStyleRenamed(text: String, from: String, name: String, builtIns: List<Pair<String, BackingStyle>>): String {
    if (!isStyleNameFree(BackingDraftReading(text), from, name, builtIns)) return text
    if (ChordProBacking.styleIn(text, from) != null) return ChordProBacking.withStyleRenamed(text, from, name)
    val builtIn = builtIns.firstOrNull { it.first == from }?.second ?: return text
    return ChordProBacking.withStyleReplaced(text, from, builtIn.copy(name = name))
}
