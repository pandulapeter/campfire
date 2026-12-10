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
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * The Backing screen's draft, a ChordPro text of a header (`{tempo}`, `{time}`), its sections (labelled grids), and the
 * style it plays as a copy of its own (`{x_campfire_backing}` naming the `{x_campfire_start_of_groove}` block under it), read and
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
     * [text] playing a copy of [style] instead of its own, the song's groove: the style it plays taken out first, since a
     * style of another name is a block beside the old one to `withStyle`, and one of the same name would be edited rather
     * than replaced. A section naming the style replaced plays [style] too. Every other line, the grid and the tempo
     * among them, is kept as written.
     */
    fun withStyle(text: String, style: BackingStyle): String = withGrooveReplaced(text, groove = null, style = style)

    /**
     * [text] playing a copy of [style] wherever it played the groove named [groove] (the song's where that is null): the
     * song's style line and every section naming it name [style] instead, the groove's block taken out and [style]'s
     * written, over a style of its name where the text has one ([ChordProBacking.withStyleReplaced]).
     */
    fun withGrooveReplaced(text: String, groove: String?, style: BackingStyle): String {
        val name = groove ?: styleOf(text)?.name ?: return ChordProBacking.withStyle(ChordProBacking.withStyleName(text, style.name), style)
        return ChordProBacking.withStyleReplaced(text, name, style)
    }

    /**
     * [text] with the section of the grid [environment] playing a copy of [style] (written as a block of the text's own,
     * over one of its name where there is one), or the song's groove where that is null. The groove it played before goes
     * with it where nothing else plays it ([withoutUnusedGroove]), but in a song's file ([keepsGroove]), which keeps every
     * groove it holds until one is removed.
     */
    fun withSectionGroove(text: String, environment: Int, style: BackingStyle?, keepsGroove: Boolean = false): String {
        val before = ChordProGridSections.groovesOf(text).getOrNull(environment)
        val written = if (style == null) {
            ChordProGridSections.withGroove(text, environment, null)
        } else {
            val normalized = style.normalized()
            ChordProGridSections.withGroove(ChordProBacking.withStyle(text, normalized), environment, normalized.name)
        }
        return if (keepsGroove) written else withoutUnusedGroove(written, before)
    }

    /**
     * [text] with the lyric section whose `{x_campfire_over}` is [ordinal] playing a copy of [style] (its directive's
     * `backing`), or its grid's groove where that is null, as [withSectionGroove] gives a grid's section one.
     */
    fun withSungSectionGroove(text: String, ordinal: Int, style: BackingStyle?, keepsGroove: Boolean = false): String {
        val before = BackingDraftReading(text).lyricSections.firstOrNull { it.sungOver?.ordinal == ordinal }?.sungOver?.groove
        val written = if (style == null) {
            ChordProSungSections.withSungGroove(text, ordinal, null)
        } else {
            val normalized = style.normalized()
            ChordProSungSections.withSungGroove(ChordProBacking.withStyle(text, normalized), ordinal, normalized.name)
        }
        return if (keepsGroove) written else withoutUnusedGroove(written, before)
    }

    /**
     * [text] without the groove named [groove], an explicit Remove ([BackingSession.remove]): its block taken out, every
     * section naming it playing the song's groove again, and where it is the song's own, the song the automatic style
     * ([ChordProBacking.withoutStyle]). A groove it holds no block of (a built-in named by its id alone, which a song's
     * groove sheet opens as a copy) is left as it is.
     */
    fun withGrooveRemoved(text: String, groove: String): String = ChordProBacking.withoutStyle(text, groove)

    /**
     * [text] without the style named [groove] where nothing references it any more ([BackingDraftReading.referencedGrooves]:
     * the song, a section, or a later version's directive): a section given another groove, or removed, leaves no block
     * nothing plays behind it.
     */
    fun withoutUnusedGroove(text: String, groove: String?): String {
        groove ?: return text
        if (groove in BackingDraftReading(text).referencedGrooves) return text
        return ChordProBacking.withoutStyle(text, groove)
    }

    /**
     * [after], what an edit of the chart made of [before], without the grooves only the sections it removed played: a
     * section's removal, or its last bar's, leaves no block nothing plays behind it.
     */
    fun withoutGroovesLeft(before: String, after: String): String {
        val left = BackingDraftReading(before).referencedGrooves - BackingDraftReading(after).referencedGrooves
        return left.fold(after, ::withoutUnusedGroove)
    }

    /**
     * [text] playing a new, blank groove named [name] in place of the groove named [groove] (the song's where that is
     * null): a style of no track in the meter of the groove it replaces (the song's where that is none of the text's own),
     * which plays silence (the step grid offers Add track) rather than the automatic style, as a style of the meter is
     * played as written. The chart, the tempo, the key, and the time signature are kept.
     */
    fun withNewGroove(text: String, name: String, groove: String? = null): String {
        val reading = BackingDraftReading(text)
        val replaced = groove?.let { reading.grooves.firstOrNull { style -> style.name == it } }
        val timeSignature = replaced?.let { TimeSignature(it.beats, it.unit) } ?: reading.timeSignature
        return withGrooveReplaced(text, groove, BackingStyle(name = name, tracks = emptyList(), beats = timeSignature.beats, unit = timeSignature.unit))
    }

    /**
     * [text] as a song titled [title], every line of the draft kept, but each groove equal to a built-in, named by its id
     * alone ([withBuiltInsNamed]).
     */
    fun asSong(text: String, title: String, builtInIdOf: (BackingStyle) -> String?) =
        ChordProMetadataFields.set(withBuiltInsNamed(text, builtInIdOf), mapOf(ChordProMetadataFields.Field.TITLE to title))

    /**
     * [text] with each groove equal to a built-in, which [builtInIdOf] names, named by that one's id alone: its copy
     * taken out, and the song (`{x_campfire_backing: <id>}`) and its sections naming the id, as a built-in picked in a
     * song is named; every other line as it is. A groove holding anything this version cannot read
     * ([BackingStyle.isFullyRead]) is kept as a copy whatever it equals, since the id would keep none of that.
     */
    fun withBuiltInsNamed(text: String, builtInIdOf: (BackingStyle) -> String?) = BackingDraftReading(text).grooves.fold(text) { written, groove ->
        groove.takeIf { it.isFullyRead }?.let(builtInIdOf)?.let { ChordProBacking.withStyleReferenced(written, groove.name, it) } ?: written
    }

    /**
     * [text] playing [chart] (a song's, `Song.backingChart`, its grids shown and naming no groove) in place of its own: the
     * chart's key, tempo, meter, and grids, as a copy, under the song's groove [text] plays (its `{x_campfire_backing}`
     * and its blocks, [BackingDraftAreas]); a groove only the replaced sections played goes ([withoutGroovesLeft]), and
     * the key is named where the chart names none ([withKeyNamed]).
     */
    fun withChart(text: String, chart: String): String {
        val reading = BackingDraftReading(text)
        val named = ChordProBacking.withStyleName(chart, ChordProBacking.styleNameOf(reading.song.metadata))
        val joined = BackingDraftAreas.join(BackingDraftAreas.split(text).groove, named)
        return withKeyNamed(withoutGroovesLeft(text, joined))
    }

    /** [text] with [style] written over its own copy of the style of that name, every other line kept as written. */
    fun withEditedStyle(text: String, style: BackingStyle) = ChordProBacking.withStyle(text, style)

    /** [text] at [bpm], its header's `{tempo}` rewritten where it stands. */
    fun withTempo(text: String, bpm: Int) = ChordProMetadataFields.set(text, mapOf(ChordProMetadataFields.Field.TEMPO to bpm.toString()))

    /**
     * [text] in [timeSignature]: its header's `{time}` rewritten where it stands, and the styles [from] (every groove of
     * the draft's own unless given: the song's and the sections', which play in one meter) moved into the new bar by
     * beats ([BackingStyle.refitted]) with their `time` written, so that they go on fitting the grid they play over. A
     * refit cuts the beats a shorter bar has no room for, so a screen browsing meters passes the styles as they were
     * before the first pick: a meter picked and picked back then loses nothing, and a style in its own meter is written
     * as it is, never spread finer. The grid is kept as written: its cells divide whatever bar it is in.
     */
    fun withTimeSignature(text: String, timeSignature: TimeSignature, from: List<BackingStyle> = BackingDraftReading(text).grooves): String {
        val timed = ChordProMetadataFields.set(text, mapOf(ChordProMetadataFields.Field.TIME to timeSignature.toString()))
        return from.fold(timed) { written, style ->
            val fitted = if (style.beats == timeSignature.beats && style.unit == timeSignature.unit) {
                style
            } else {
                style.refitted(beats = timeSignature.beats, unit = timeSignature.unit)
            }
            ChordProBacking.withStyle(written, fitted)
        }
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
