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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProPlays
import com.pandulapeter.campfire.chordpro.grid.SongPlay
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import com.pandulapeter.campfire.data.model.preferences.BackingMixer
import com.pandulapeter.campfire.metronome.api.model.Accompaniment
import com.pandulapeter.campfire.metronome.api.model.MetronomePattern
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.mapper.timeSignatureOf
import com.pandulapeter.campfire.presentation.ui.chords.model.SongChord
import com.pandulapeter.campfire.presentation.ui.chords.model.songChordsOf
import com.pandulapeter.campfire.presentation.ui.chords.selectShape
import com.pandulapeter.campfire.presentation.ui.playing.withTempo
import kotlin.concurrent.Volatile
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * What a backing plays: a ChordPro [text] holding a grid, and the style it names or defines, read as `ui/backing`'s
 * readers read a song. The Backing screen's draft is one; a song's grid is the same text with the [pitch] and [tempo] its
 * playback gives it ([backingPitchOf]), so both are played by one path.
 *
 * @param tempo The tempo the song opens at on this device where it is not the file's, null where it is: every later
 *   tempo of the song keeps its ratio to the file's opening one, as the click plays them (`ui/playing`'s `withTempo`).
 * @param onlyGroove The one groove whose plays the loop is made of, null for every play: a song's groove sheet
 *   loops only what it edits, so that an edit is heard again within a few bars rather than after the whole song.
 */
data class BackingSource(
    val text: String,
    val pitch: BackingPitch = BackingPitch(shapeTransposition = 0, capo = 0),
    val tempo: Int? = null,
    val onlyGroove: OnlyGroove? = null,
)

/**
 * The groove a loop is limited to ([BackingSource.onlyGroove]): the plays heard in the groove of [name], as the text's
 * grooves are named ([BackingLoopGroove.name]), or where [name] is null, the plays heard in the automatic style. A groove
 * no section plays (a song keeps every groove it holds) is heard over the plays of [over], the section its sheet was
 * opened for, where it has any, else over the whole song.
 */
data class OnlyGroove(val name: String?, val over: GrooveOver? = null)

/** A section's plays: those of its grids [environments] where they are not sung over, or the sung section [sung]'s. */
data class GrooveOver(val environments: List<Int>, val sung: Int?) {

    /** Whether the play of the grid [environment], sung over by the section [sung] (null for none), is one of the section's. */
    fun holds(environment: Int, sung: Int?) = if (this.sung != null) sung == this.sung else sung == null && environment in environments
}

/** Where the style a backing plays comes from, which the breadcrumbs name instead of the style. */
enum class BackingStyleKind {
    /** One Campfire ships, named by its id. */
    BUILT_IN,

    /** One the text defines itself. */
    CUSTOM,

    /** The automatic one of the grid's meter, where the text names none that is there and fits ([playedStyleOf]). */
    AUTOMATIC,
}

/**
 * A backing as the engine loops it: the [accompaniment] at full level, its tempo and meter map
 * ([Accompaniment.spans]) what the click counts it in: a span where a section's tempo or time signature changes.
 *
 * @param styleKind Where the first groove heard comes from: the song's, where a section plays it.
 * @param instruments The instrument of each of the accompaniment's tracks, in its order, null for one Campfire does not
 *   play: what [mixedBy] sets their levels by, so a fader changes nothing that was arranged.
 * @param barsIntoSection The bar of the pattern each loop bar plays (how far into its section it is, round the pattern's
 *   own length), [Accompaniment.bars] long: the bar the step grid lights.
 * @param grooves Every groove the loop plays, the song's first where a section plays it, each with its tracks.
 * @param spans Each section's heard bars, in playing order, and the groove of [grooves] it plays.
 * @param fillBars Which loop bars play their groove's fills ([fillBarsOf]), [Accompaniment.bars] long: where the step grid
 *   lights a fill's row rather than the track it fills.
 * @param songBars For a loop limited to one groove ([BackingSource.onlyGroove]) that leaves plays out, the bar of the whole
 *   song's loop each of its bars plays, [Accompaniment.bars] long, so that a page of the whole song lights the part heard;
 *   empty where every play is kept, each bar being the song's own.
 */
data class BackingLoop(
    val accompaniment: Accompaniment,
    val styleKind: BackingStyleKind,
    val instruments: List<BackingInstrument?>,
    val barsIntoSection: List<Int>,
    val grooves: List<BackingLoopGroove> = listOf(BackingLoopGroove(name = null, kind = styleKind, firstTrack = 0, trackCount = instruments.size)),
    val spans: List<BackingLoopSpan> = emptyList(),
    val fillBars: List<Boolean> = emptyList(),
    val songBars: List<Int> = emptyList(),
) {

    /** The bar of the whole song's loop that the loop's bar [loopBar] (round the loop) plays ([songBars]). */
    fun songBarOf(loopBar: Int) = if (songBars.isEmpty()) loopBar else songBars[loopBar.mod(songBars.size)]

    /** The first of the loop's bars that plays the whole song's bar [songBar], or null where the loop leaves it out. */
    fun loopBarOf(songBar: Int): Int? = if (songBars.isEmpty()) songBar else songBars.indexOf(songBar).takeIf { it >= 0 }

    /** Whether the loop's bar [loopBar] (round the loop) plays its groove's fills; false where none is known. */
    fun isFillBar(loopBar: Int) = fillBars.isNotEmpty() && fillBars[loopBar.mod(fillBars.size)]

    /** The groove the loop's bar [loopBar] plays (round the loop), or null where the loop holds no bar. */
    fun grooveAt(loopBar: Int): BackingLoopGroove? {
        if (accompaniment.bars <= 0) return null
        val bar = loopBar.mod(accompaniment.bars)
        val span = spans.firstOrNull { bar >= it.firstBar && bar < it.firstBar + it.bars } ?: return grooves.singleOrNull()
        return grooves.getOrNull(span.groove)
    }

    /**
     * The accompaniment with each track at its kind's level in [mixer], times its own in [trackMixes] (the groovebox's,
     * by the groove it is a track of); a track Campfire does not play stays silent. The automatic style is none of the
     * tracks a mix was set for, so it is heard whole.
     */
    fun mixedBy(mixer: BackingMixer, trackMixes: BackingTrackMixes = BackingTrackMixes()) = accompaniment.copy(
        tracks = accompaniment.tracks.mapIndexed { index, track ->
            val groove = grooves.firstOrNull { index >= it.firstTrack && index < it.firstTrack + it.trackCount }
            val ownLevel = if (groove == null || groove.kind == BackingStyleKind.AUTOMATIC) 1f else trackMixes.of(groove.name).levelOf(index - groove.firstTrack)
            track.copy(level = instruments.getOrNull(index)?.let { mixer.levelOf(BackingMixKind.of(it)) * ownLevel } ?: 0f)
        },
    )
}

/**
 * The loop [source] plays, or null where no chord sounds in any of its plays. Every play of the text
 * ([ChordProPlays.playsOf]: each shown grid at its place, each lyric section sung over a grid that grid again at the
 * section's, as many times as its directive's `times` says) is played, one where no chord sounds with its drums alone, one
 * after another, then round from the first, each in its own time signature and tempo: its grid's `{time}` and the
 * `{tempo}` in force where it is heard (`SongPlay.tempo`; 120 and 4/4 where the song names none), handed to the engine
 * as its tempo and meter map ([Accompaniment.spans]). A sung section plays the groove its directive names, else its
 * grid's; a grid plays the groove its groove line names
 * ([com.pandulapeter.campfire.chordpro.grid.ChordProGridSections.withGroove]), else the song's, which
 * the song's own `{x_campfire_groove}` names: the text's own style of a name before a built-in of that id. A section's groove naming
 * nothing there, or nothing of its meter, plays the song's, and where that does too, the automatic one of its meter
 * ([playedStyleOf]). A guitar track plays the shapes `ui/chords` picks for the standard guitar: the text's `{define}`, then the player's
 * pick in [storedShapes] (`UserPreferences.storedChordShapes` of [ChordTuning.GUITAR]), then the app's first. The search
 * for a shape is slow, so this is called off the main thread. A source limited to one groove ([BackingSource.onlyGroove])
 * plays only the plays heard in it, in the song's order, then round ([playsKeptFor]).
 */
suspend fun backingLoopOf(source: BackingSource, storedShapes: Map<String, String>, referencePitch: Int): BackingLoop? {
    // A newer edit's arrangement cancels this one, which then stops at its next stage rather than finishing for nothing.
    val context = currentCoroutineContext()
    val song = ChordProTransposer.transpose(ChordProParser.parse(source.text).withTempo(source.tempo), source.pitch.shapeTransposition)
    val allPlays = ChordProPlays.playsOf(song)
    if (allPlays.none(SongPlay::soundsChord)) return null
    context.ensureActive()
    val allTimings = allPlays.map { play ->
        BackingSectionTiming(
            timeSignature = timeSignatureOf(play.grid.time) ?: TimeSignature.COMMON_TIME,
            bpm = MetronomePattern.coerceBpm(ChordProTempo.parse(play.tempo) ?: MetronomePattern.DEFAULT_BPM),
        )
    }
    val resolver = GrooveResolver(source.text, ::readBuiltInStyle)
    val songGrooveName = ChordProBacking.styleNameOf(song)
    val sectionGrooves = ChordProGridSections.groovesOf(source.text)
    val onlyGroove = source.onlyGroove
    val heardGrooves = allPlays.mapIndexed { index, play ->
        val meter = allTimings[index].timeSignature
        val groove = play.groove?.let { resolver.resolve(it, meter) }
            ?: resolver.resolve(sectionGrooves.getOrNull(play.grid.environment), meter)
            ?: resolver.resolve(songGrooveName, meter)
        LoopGroove(resolved = groove, meter = meter)
    }
    // A groove no section plays is heard over the section its sheet was opened for, in place of the section's own.
    val over = onlyGroove?.over?.takeIf { onlyGroove.name != null && heardGrooves.none { it.resolved?.name == onlyGroove.name } }
    val allPlayedGrooves = if (over == null) {
        heardGrooves
    } else {
        heardGrooves.mapIndexed { index, heard ->
            val play = allPlays[index]
            if (over.holds(play.grid.environment, play.sung)) LoopGroove(resolver.resolve(onlyGroove.name, heard.meter) ?: heard.resolved, heard.meter) else heard
        }
    }
    val kept = playsKeptFor(
        onlyGroove = source.onlyGroove,
        grooveNames = allPlayedGrooves.map { it.resolved?.name },
        soundsChord = allPlays.map(SongPlay::soundsChord),
    )
    val plays = kept.map(allPlays::get)
    val timings = kept.map(allTimings::get)
    val playedGrooves = kept.map(allPlayedGrooves::get)
    // The song's groove leads where a section plays it, so that a single groove's tracks are the loop's first, as they were
    // before sections had grooves of their own; the others follow in the order they are first heard.
    val songGroove = resolver.resolve(songGrooveName, timings.first().timeSignature)?.let { LoopGroove(it, timings.first().timeSignature) }
    val grooves = (listOfNotNull(songGroove?.takeIf { it in playedGrooves }) + playedGrooves).distinct()
    val styles = grooves.map { it.resolved?.style ?: automaticStyleOf(it.meter) }
    val grooveOfSection = playedGrooves.map(grooves::indexOf)
    val sections = plays.map { it.bars }
    val guitarVoicingOf = guitarVoicingsOf(song, storedShapes)
    context.ensureActive()
    val accompaniment = arrangeBacking(
        sections = sections,
        styles = styles,
        grooveOfSection = grooveOfSection,
        setting = BackingSetting(
            timeSignature = timings.first().timeSignature,
            bpm = timings.first().bpm,
            capo = source.pitch.capo,
            referencePitch = referencePitch,
            sectionTimings = timings,
        ),
        guitarVoicingOf = guitarVoicingOf,
        ensureActive = context::ensureActive,
    ) ?: return null
    var firstTrack = 0
    val loopGrooves = grooves.mapIndexed { index, groove ->
        val kind = groove.resolved?.kind ?: BackingStyleKind.AUTOMATIC
        BackingLoopGroove(name = groove.resolved?.name, kind = kind, firstTrack = firstTrack, trackCount = styles[index].tracks.size)
            .also { firstTrack += it.trackCount }
    }
    return BackingLoop(
        accompaniment = accompaniment,
        styleKind = loopGrooves.first().kind,
        instruments = styles.flatMap { style -> style.tracks.map { it.kind } },
        barsIntoSection = barsIntoSectionOf(sections, accompaniment.bars),
        grooves = loopGrooves,
        spans = spansOf(plays, grooveOfSection, accompaniment.bars),
        fillBars = fillBarsOf(sectionOfBarOf(sections, accompaniment.bars)),
        songBars = if (kept.size == allPlays.size) emptyList() else songBarsOf(allPlays, kept, accompaniment.bars),
    )
}

/** The bar of the whole song's loop each bar of a loop of the plays [kept] of [allPlays] plays, [loopBars] long. */
private fun songBarsOf(allPlays: List<SongPlay>, kept: List<Int>, loopBars: Int): List<Int> {
    val firstBars = allPlays.runningFold(0) { firstBar, play -> firstBar + play.bars.size }
    return kept.flatMap { index -> firstBars[index] until firstBars[index] + allPlays[index].bars.size }.take(loopBars)
}

/**
 * The indices of the plays a loop limited to [onlyGroove] is made of, in song order: those heard in that groove, each play
 * heard in the groove named by its entry of [grooveNames] (null for the automatic style). Every play where [onlyGroove] is
 * null, and where none of the plays it keeps sounds a chord ([soundsChord]), since a loop of none would play nothing: a
 * groove no section plays any longer (an undo took it away) is heard over the whole song instead.
 */
internal fun playsKeptFor(onlyGroove: OnlyGroove?, grooveNames: List<String?>, soundsChord: List<Boolean>): List<Int> {
    val all = grooveNames.indices.toList()
    if (onlyGroove == null) return all
    val kept = all.filter { grooveNames[it] == onlyGroove.name }
    return if (kept.any(soundsChord::get)) kept else all
}

/** Whether a chord sounds anywhere in this play, rather than its drums alone. */
private fun SongPlay.soundsChord() = bars.any { bar -> bar.chords.any { it.name != null } }

/** Each play's heard bars in a loop of [loopBars], a play past its end left out and the last one cut there. */
private fun spansOf(plays: List<SongPlay>, grooveOfSection: List<Int>, loopBars: Int): List<BackingLoopSpan> {
    var firstBar = 0
    return plays.indices.mapNotNull { index ->
        val bars = minOf(plays[index].bars.size, loopBars - firstBar)
        if (bars <= 0) return@mapNotNull null
        BackingLoopSpan(
            environment = plays[index].grid.environment,
            firstBar = firstBar,
            bars = bars,
            groove = grooveOfSection[index],
            sung = plays[index].sung,
        ).also { firstBar += bars }
    }
}

/** A groove a loop plays: [resolved], or the automatic one of [meter] where that is null. */
private data class LoopGroove(val resolved: ResolvedGroove?, val meter: TimeSignature)

/** The built-in style [id] names, or null where it names none or its file cannot be read: the automatic one plays then. */
private suspend fun readBuiltInStyle(id: String): BackingStyle? = try {
    BuiltInBackingStyles.read(id)
} catch (exception: CancellationException) {
    throw exception
} catch (_: Exception) {
    println("Backing style file unreadable, playing the automatic style")
    null
}

/**
 * The shape a guitar track plays each chord of [song] with, by the name the grid writes, as `selectShape` picks it for
 * the standard guitar. A name another spelling of the same chord stands for (`(G)` beside `G`) is found by its notes.
 */
private fun guitarVoicingsOf(song: ChordProSong, storedShapes: Map<String, String>): (String) -> ChordVoicing? {
    val unsearched = songChordsOf(song = song, notation = ChordNotation.STANDARD, tuning = ChordTuning.GUITAR, searchesShapes = false)
    lastGuitarVoicings?.takeIf { it.chords == unsearched && it.storedShapes == storedShapes }?.let { return it.voicingOf }
    val chords = songChordsOf(song = song, notation = ChordNotation.STANDARD, tuning = ChordTuning.GUITAR)
        .map { chord -> chord to selectShape(chord = chord, tuning = ChordTuning.GUITAR, storedShapes = storedShapes).shape }
    val byName = chords.associate { (chord, shape) -> (chord.spelling ?: chord.name) to shape }
    val byChord = chords.associate { (chord, shape) -> chord.chord to shape }
    val voicingOf = { name: String -> byName[name] ?: ChordProChords.parse(name)?.let(byChord::get) }
    lastGuitarVoicings = LastGuitarVoicings(chords = unsearched, storedShapes = storedShapes, voicingOf = voicingOf)
    return voicingOf
}

/**
 * The shapes the last song arranged was played with ([guitarVoicingsOf]), kept with the chords they were found for (as
 * read without the search, which is the slow part) and the stored shapes they were picked from: a tempo, swing, or groove
 * edit arranges the loop again over the same chords, which then search for no shape again. One value, written whole, so
 * that two arrangements overlapping on the arranging dispatcher at worst search twice.
 */
private class LastGuitarVoicings(val chords: List<SongChord>, val storedShapes: Map<String, String>, val voicingOf: (String) -> ChordVoicing?)

@Volatile
private var lastGuitarVoicings: LastGuitarVoicings? = null
