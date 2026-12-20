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
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * The Backing screen's draft, a ChordPro text of a header (`{tempo}`, `{time}`), its sections (labelled grids), and the
 * style it plays as a copy of its own (its own `{x_campfire_style}` naming the `{x_campfire_start_of_style}` block under it), read and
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
     * [text] playing a copy of [style] instead of its own, the song's style: the style it plays taken out first, since a
     * style of another name is a block beside the old one to `withStyle`, and one of the same name would be edited rather
     * than replaced. A section naming the style replaced plays [style] too. Every other line, the grid and the tempo
     * among them, is kept as written.
     */
    fun withStyle(text: String, style: BackingStyle): String = withStyleReplaced(text, styleName = null, style = style)

    /**
     * [text] playing a copy of [style] wherever it played the style named [styleName] (the song's where that is null): the
     * song's style line and every section naming it name [style] instead, the style's block taken out and [style]'s
     * written, over a style of its name where the text has one ([ChordProBacking.withStyleReplaced]).
     */
    fun withStyleReplaced(text: String, styleName: String?, style: BackingStyle): String {
        val name = styleName ?: styleOf(text)?.name ?: return ChordProBacking.withStyle(ChordProBacking.withStyleName(text, style.name), style)
        return ChordProBacking.withStyleReplaced(text, name, style)
    }

    /**
     * [text] with the section of the grid [environment] playing a copy of [style] (written as a block of the text's own,
     * over one of its name where there is one), or the song's style where that is null. The style it played before goes
     * with it where nothing else plays it ([withoutUnusedStyle]), but in a song's file ([keepsStyle]), which keeps every
     * style it holds until one is removed.
     */
    fun withSectionStyle(text: String, environment: Int, style: BackingStyle?, keepsStyle: Boolean = false): String {
        val before = ChordProGridSections.stylesOf(text).getOrNull(environment)
        val written = if (style == null) {
            ChordProGridSections.withSectionStyle(text, environment, null)
        } else {
            val normalized = style.normalized()
            ChordProGridSections.withSectionStyle(ChordProBacking.withStyle(text, normalized), environment, normalized.name)
        }
        return if (keepsStyle) written else withoutUnusedStyle(written, before)
    }

    /**
     * [text] with the lyric section whose `{x_campfire_over}` is [ordinal] playing a copy of [style] (its own style
     * line), or its grid's style where that is null, as [withSectionStyle] gives a grid's section one.
     */
    fun withSungSectionStyle(text: String, ordinal: Int, style: BackingStyle?, keepsStyle: Boolean = false): String {
        val before = BackingDraftReading(text).lyricSections.firstOrNull { it.sungOver?.ordinal == ordinal }?.sungOver?.styleName
        val written = if (style == null) {
            ChordProSungSections.withSungStyle(text, ordinal, null)
        } else {
            val normalized = style.normalized()
            ChordProSungSections.withSungStyle(ChordProBacking.withStyle(text, normalized), ordinal, normalized.name)
        }
        return if (keepsStyle) written else withoutUnusedStyle(written, before)
    }

    /**
     * [text] without the style named [styleName], an explicit Remove ([BackingSession.remove]): its block taken out, every
     * section naming it playing the song's style again, and where it is the song's own, the song the automatic style
     * ([ChordProBacking.withoutStyle]). A style it holds no block of (a built-in named by its id alone, which a song's
     * style sheet opens as a copy) is left as it is.
     */
    fun withStyleRemoved(text: String, styleName: String): String = ChordProBacking.withoutStyle(text, styleName)

    /**
     * [text] without the style named [styleName] where nothing references it any more ([BackingDraftReading.referencedStyles]:
     * the song, a section, or a later version's directive): a section given another style, or removed, leaves no block
     * nothing plays behind it.
     */
    fun withoutUnusedStyle(text: String, styleName: String?): String {
        styleName ?: return text
        if (styleName in BackingDraftReading(text).referencedStyles) return text
        return ChordProBacking.withoutStyle(text, styleName)
    }

    /**
     * [after], what an edit of the chart made of [before], without the styles only the sections it removed played: a
     * section's removal, or its last bar's, leaves no block nothing plays behind it.
     */
    fun withoutStylesLeft(before: String, after: String): String {
        val left = BackingDraftReading(before).referencedStyles - BackingDraftReading(after).referencedStyles
        return left.fold(after, ::withoutUnusedStyle)
    }

    /**
     * [text] playing a new, blank style named [name] in place of the style named [styleName] (the song's where that is
     * null): a style of no track in the meter of the style it replaces (the song's where that is none of the text's own),
     * which plays silence (the step grid offers Add track) rather than the automatic style, as a style of the meter is
     * played as written. The chart, the tempo, the key, and the time signature are kept.
     */
    fun withNewStyle(text: String, name: String, styleName: String? = null): String {
        val reading = BackingDraftReading(text)
        val replaced = styleName?.let { reading.styles.firstOrNull { style -> style.name == it } }
        val timeSignature = replaced?.let { TimeSignature(it.beats, it.unit) } ?: reading.timeSignature
        return withStyleReplaced(text, styleName, BackingStyle(name = name, tracks = emptyList(), beats = timeSignature.beats, unit = timeSignature.unit))
    }

    /**
     * [text] as a song titled [title], every line of the draft kept, but each style equal to a built-in, named by its id
     * alone ([withBuiltInsNamed]).
     */
    fun asSong(text: String, title: String, builtInIdOf: (BackingStyle) -> String?) =
        ChordProMetadataFields.set(withBuiltInsNamed(text, builtInIdOf), mapOf(ChordProMetadataFields.Field.TITLE to title))

    /**
     * [text] with each style equal to a built-in, which [builtInIdOf] names, named by that one's id alone: its copy
     * taken out, and the song's style line and its sections' naming the id, as a built-in picked in a
     * song is named; every other line as it is. A style holding anything this version cannot read
     * ([BackingStyle.isFullyRead]) is kept as a copy whatever it equals, since the id would keep none of that.
     */
    fun withBuiltInsNamed(text: String, builtInIdOf: (BackingStyle) -> String?) = BackingDraftReading(text).styles.fold(text) { written, style ->
        style.takeIf { it.isFullyRead }?.let(builtInIdOf)?.let { ChordProBacking.withStyleReferenced(written, style.name, it) } ?: written
    }

    /**
     * [text] playing [chart] (a song's, `Song.backingChart`, its grids shown and naming no style) in place of its own: the
     * chart's key, tempo, meter, and grids, as a copy, under the song's style [text] plays (its own `{x_campfire_style}`
     * and its blocks, [BackingDraftAreas]); a style only the replaced sections played goes ([withoutStylesLeft]), and
     * the key is named where the chart names none ([withKeyNamed]).
     */
    fun withChart(text: String, chart: String): String {
        val reading = BackingDraftReading(text)
        val named = ChordProBacking.withStyleName(chart, ChordProBacking.styleNameOf(reading.song))
        val joined = BackingDraftAreas.join(BackingDraftAreas.split(text).style, named)
        return withKeyNamed(withoutStylesLeft(text, joined))
    }

    /** [text] with [style] written over its own copy of the style of that name, every other line kept as written. */
    fun withEditedStyle(text: String, style: BackingStyle) = ChordProBacking.withStyle(text, style)

    /** [text] at [bpm], its header's `{tempo}` rewritten where it stands. */
    fun withTempo(text: String, bpm: Int) = ChordProMetadataFields.set(text, mapOf(ChordProMetadataFields.Field.TEMPO to bpm.toString()))

    /**
     * [text] in [timeSignature]: its header's `{time}` rewritten where it stands, and the styles [from] (every style of
     * the draft's own unless given: the song's and the sections', which play in one meter) moved into the new bar by
     * beats ([BackingStyle.refitted]) with their `time` written, so that they go on fitting the grid they play over. A
     * refit cuts the beats a shorter bar has no room for, so a screen browsing meters passes the styles as they were
     * before the first pick: a meter picked and picked back then loses nothing, and a style in its own meter is written
     * as it is, never spread finer. The grid is kept as written: its cells divide whatever bar it is in.
     */
    fun withTimeSignature(text: String, timeSignature: TimeSignature, from: List<BackingStyle> = BackingDraftReading(text).styles): String {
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
     * [text] with [opened] (a style of it, as a sheet opened on it) in [timeSignature], moved into the new bar by beats
     * ([BackingStyle.refitted]: each bar kept, cut or filled at its end) and its `time` written, the grids and their
     * `{time}` left as written. Picks are each made from [opened], so a meter browsed and put back loses no step, and the
     * style's own meter puts it back as it was.
     */
    fun withStyleTimeSignature(text: String, opened: BackingStyle, timeSignature: TimeSignature) = withEditedStyle(
        text = text,
        style = if (opened.fits(timeSignature)) opened else opened.refitted(beats = timeSignature.beats, unit = timeSignature.unit),
    )

    /**
     * [text] moved by [semitones], the grid's chords and the `{key}` together, as the editor's transposition moves a
     * song's text: the key is what the groovebox plays its progression in, so a new one moves the progression rather
     * than relabelling it. The style is untouched, its roles being the chord's whatever the chord is named. A chord typed in
     * Latin (`Re`) is moved as the screen reads it, written in standard notation first, as the editor writes it.
     */
    fun withKeyMoved(text: String, semitones: Int) =
        ChordProTransposer.transposeText(inStandardNotation(withKeyNamed(text)), semitones)

    /**
     * [text] with its chords named in the standard notation, as every edit of the Visual side writes them: one typed into
     * a text holding a German `H` would be read in German, a `B` picked for it as a B flat.
     */
    fun inStandardNotation(text: String) = ChordProNotation.convertText(text, ChordNotation.STANDARD, ChordNotation.STANDARD)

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

    /**
     * The text [after], an edit of [before]'s chords, in the key its chords are now heard in: the key is the progression's,
     * so one typed over the [STARTING_GRID] must not stay in [STARTING_KEY], which the chords suggested and the key's steps
     * would go by. Only where the key named was the chords' own, or these told none: one named against them, as a song's
     * chart may name its, is kept, and so is the last one told while the new chords tell none.
     */
    fun withKeyFollowed(before: BackingDraftReading, after: BackingDraftReading): String {
        val named = before.namedKey ?: return after.text
        if (after.text == before.text || after.namedKey != named || before.chordsKey.let { it != null && it != named }) return after.text
        val told = after.chordsKey?.takeIf { it != named } ?: return after.text
        return ChordProMetadataFields.set(after.text, mapOf(ChordProMetadataFields.Field.KEY to told))
    }

    /** The tempo [text]'s grid plays at, as `backingLoopOf` reads it: 120 where it names none. */
    fun tempoOf(text: String) = BackingDraftReading(text).tempo

    /** The time signature [text]'s grid plays in, as `backingLoopOf` reads it: 4/4 where it names none. */
    fun timeSignatureOf(text: String) = BackingDraftReading(text).timeSignature

    /** The style [text] defines and names, normalized as it is read; null where it plays a built-in by id or none. */
    fun styleOf(text: String): BackingStyle? = BackingDraftReading(text).style
}
