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
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * A groove a song's file holds besides its own: [name] as the file names it (a block's name, or a built-in's id), shown
 * as [title] (a built-in by its style's name).
 */
@Immutable
data class SongGroove(val name: String, val title: String)

/**
 * The grooves the song [text] holds besides the song's own, of [timeSignature]'s meter, by title: each block it defines,
 * and each built-in ([builtIns]) a section names by its id alone. What a section's groove chip offers on song details,
 * under the song's own: the song's file is where its grooves live, so nothing of the library is listed.
 */
fun songGroovesOf(text: String, builtIns: List<Pair<String, BackingStyle>>, timeSignature: TimeSignature): List<SongGroove> {
    val reading = BackingDraftReading(text)
    val songs = ChordProBacking.styleNameOf(reading.song.metadata)
    val own = ChordProBacking.stylesIn(text).filter { it.name != songs && it.fits(timeSignature) }
    val ownNames = own.map { it.name }.toSet()
    val named = reading.referencedGrooves.filter { it != songs && it !in ownNames }.mapNotNull { id ->
        builtIns.firstOrNull { it.first == id }?.second?.takeIf { it.fits(timeSignature) }?.let { SongGroove(name = id, title = it.name) }
    }
    return (own.map { SongGroove(name = it.name, title = it.name) } + named).sortedBy { it.title.lowercase() }
}

/**
 * The groove the song [text] plays by its own `{x_campfire_backing}`, as [songGroovesOf] names one (a built-in by its
 * style's name, through [builtIns]), or null where it plays the automatic style.
 */
fun songsGrooveOf(text: String, builtIns: List<Pair<String, BackingStyle>>): SongGroove? {
    val name = ChordProBacking.styleNameOf(BackingDraftReading(text).song.metadata) ?: return null
    val title = ChordProBacking.styleIn(text, name)?.name ?: builtIns.firstOrNull { it.first == name }?.second?.name ?: name
    return SongGroove(name = name, title = title)
}

/**
 * [name], or where a groove of the song is named so already ([taken]), the first of "[name] 2", "[name] 3", … that is
 * not: a groove started from a preset the song holds a copy of already is a groove of its own, never the same one.
 */
fun numberedGrooveName(name: String, taken: Collection<String>): String {
    if (name !in taken) return name
    return generateSequence(2) { it + 1 }.map { "$name $it" }.first { it !in taken }
}
