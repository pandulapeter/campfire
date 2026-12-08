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

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * The Backing screen's draft, a ChordPro text of a header (`{tempo}`, `{time}`), its sections (labelled grids), and the
 * style it plays as a copy of its own (`{x_campfire_backing}` naming the `{x_campfire_style}` block under it), read and
 * written through `:libs:chordpro` alone, so that the screen and `backingLoopOf` read the same text the same way.
 */
object BackingDraftText {

    /** The progression every draft starts from: four bars of 4/4, which the Backing screen's chord lane edits. */
    const val STARTING_GRID = "| G . . . | C . . . | D . . . | G . . . |"

    /** The key of the [STARTING_GRID], which a draft names so that the key it is moved from is never a guess. */
    const val STARTING_KEY = "G"

    /** A draft of the [STARTING_GRID] in its key at [bpm] in 4/4, playing [style] as its own copy where there is one. */
    fun of(bpm: Int, style: BackingStyle?): String {
        val text = "{key: $STARTING_KEY}\n{tempo: $bpm}\n{time: ${TimeSignature.COMMON_TIME}}\n\n{start_of_grid}\n$STARTING_GRID\n{end_of_grid}\n"
        return if (style == null) text else withStyle(text, style)
    }

    /**
     * [text] playing a copy of [style] instead of its own: the style it plays taken out first, since a style of another
     * name is a block beside the old one to `withStyle`, and one of the same name would be edited rather than replaced.
     * Every other line, the grid and the tempo among them, is kept as written.
     */
    fun withStyle(text: String, style: BackingStyle): String {
        val withoutOwn = styleOf(text)?.let { ChordProBacking.withoutStyle(text, it.name) } ?: text
        return ChordProBacking.withStyle(ChordProBacking.withStyleName(withoutOwn, style.name), style)
    }

    /**
     * [text] playing a new, blank groove named [name]: a style of no track in the meter its grid is in, which plays
     * silence (the step grid offers Add track) rather than the automatic style, as a style of the meter is played as
     * written. The chart, the tempo, the key, and the time signature are kept.
     */
    fun withNewGroove(text: String, name: String): String {
        val timeSignature = timeSignatureOf(text)
        return withStyle(text, BackingStyle(name = name, tracks = emptyList(), beats = timeSignature.beats, unit = timeSignature.unit))
    }

    /**
     * [text] as a song titled [title], every line of the draft kept, but a style equal to the built-in [builtInId]
     * names, which the song names alone (`{x_campfire_backing: <id>}`), as a built-in picked in a song is named.
     */
    fun asSong(text: String, title: String, builtInId: String?): String {
        val style = styleOf(text)
        val named = if (style == null || builtInId == null) text else ChordProBacking.withStyleName(ChordProBacking.withoutStyle(text, style.name), builtInId)
        return ChordProMetadataFields.set(named, mapOf(ChordProMetadataFields.Field.TITLE to title))
    }

    /** [text] with [style] written over its own copy of the style of that name, every other line kept as written. */
    fun withEditedStyle(text: String, style: BackingStyle) = ChordProBacking.withStyle(text, style)

    /** [text] at [bpm], its header's `{tempo}` rewritten where it stands. */
    fun withTempo(text: String, bpm: Int) = ChordProMetadataFields.set(text, mapOf(ChordProMetadataFields.Field.TEMPO to bpm.toString()))

    /**
     * [text] in [timeSignature]: its header's `{time}` rewritten where it stands, and the style [from] (the draft's own
     * unless given) moved into the new bar by beats ([BackingStyle.refitted]) with its `time` written, so that it goes on
     * fitting the grid it plays over. A refit cuts the beats a shorter bar has no room for, so a screen browsing meters
     * passes the style as it was before the first pick: a meter picked and picked back then loses nothing, and [from] in
     * its own meter is written as it is, never spread finer. The grid is kept as written: its cells divide whatever bar
     * it is in.
     */
    fun withTimeSignature(text: String, timeSignature: TimeSignature, from: BackingStyle? = styleOf(text)): String {
        val timed = ChordProMetadataFields.set(text, mapOf(ChordProMetadataFields.Field.TIME to timeSignature.toString()))
        val style = from ?: return timed
        val fitted = if (style.beats == timeSignature.beats && style.unit == timeSignature.unit) {
            style
        } else {
            style.refitted(beats = timeSignature.beats, unit = timeSignature.unit)
        }
        return ChordProBacking.withStyle(timed, fitted)
    }

    /**
     * [text] moved by [semitones], the grid's chords and the `{key}` together, as the editor's transposition moves a
     * song's text: the key is what the groovebox plays its progression in, so a new one moves the progression rather
     * than relabelling it. The style is untouched, its roles being the chord's whatever the chord is named.
     */
    fun withKeyMoved(text: String, semitones: Int) = ChordProTransposer.transposeText(withKeyNamed(text), semitones)

    /**
     * The key [text] is in: the `{key}` it names, else the one its chords are heard in, as a song naming none is read
     * everywhere ([withKeyNamed]); null only where it names none and no key can be told, which the screen then shows as
     * the editor's stepper does.
     */
    fun keyOf(text: String): String? = BackingDraftReading(text).key

    /**
     * [text] naming its key in its header, where it names none and its chords tell one ([keyOf]). A draft kept from
     * before the draft had a key, or one whose key was cleared, would otherwise be
     * moved from a key nobody can see; unchanged where it names one already, so writing it again changes nothing.
     */
    fun withKeyNamed(text: String): String = withKeyNamed(BackingDraftReading(text))

    /** [withKeyNamed] of the text [reading] has read, asking it rather than parsing the text again. */
    fun withKeyNamed(reading: BackingDraftReading): String {
        if (reading.namedKey != null) return reading.text
        val key = reading.key ?: return reading.text
        return ChordProMetadataFields.set(reading.text, mapOf(ChordProMetadataFields.Field.KEY to key))
    }

    /** The tempo [text]'s grid plays at, as `backingLoopOf` reads it: 120 where it names none. */
    fun tempoOf(text: String) = BackingDraftReading(text).tempo

    /** The time signature [text]'s grid plays in, as `backingLoopOf` reads it: 4/4 where it names none. */
    fun timeSignatureOf(text: String) = BackingDraftReading(text).timeSignature

    /** The style [text] defines and names, normalized as it is read; null where it plays a built-in by id or none. */
    fun styleOf(text: String): BackingStyle? = BackingDraftReading(text).style
}
