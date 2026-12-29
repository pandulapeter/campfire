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
import com.pandulapeter.campfire.chordpro.grid.ChordProGrids
import com.pandulapeter.campfire.chordpro.grid.ChordProPlays
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.chordpro.grid.PlayableTune
import com.pandulapeter.campfire.chordpro.grid.PlayedGrid
import com.pandulapeter.campfire.chordpro.grid.PlayedTab
import com.pandulapeter.campfire.chordpro.grid.PlayedTune
import com.pandulapeter.campfire.chordpro.grid.SongPlay
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabPlayback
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
 * @param onlyStyle The one style whose plays the loop is made of, null for every play: a song's style sheet
 *   loops only what it edits, so that an edit is heard again within a few bars rather than after the whole song.
 * @param tabs The reader the text's tabs are read for (`TabReading.player`, the one the page draws them for): a tab its
 *   file plays (`PlayableTab.isPlayed`) is heard at its place where it is written for that reader. Null plays no
 *   tab. Whatever names this loop's bars by the plays (`songBackingPlaysOf`) must be handed the same reader, or the
 *   loop's bar and the drawn one part at the first tab.
 * @param onlyTab The tab (its `PlayableTab.environment`) the loop plays alone, round and round, in its own style or none,
 *   in place of the text's plays: a tab's chip off the song's order. Read for [tabs], so nothing plays without one.
 * @param tunes The text's ABC tunes as heard (`playableTuneOf`), by `PlayableTune.environment`, each played at its place:
 *   performed at its key change (`WrittenTune.transpose`), never at [pitch], which moves it here. A tune left out plays
 *   nothing. Whatever names this loop's bars by the plays must be handed the same, as with [tabs].
 */
data class BackingSource(
    val text: String,
    val pitch: BackingPitch = BackingPitch(shapeTransposition = 0, capo = 0),
    val tempo: Int? = null,
    val onlyStyle: OnlyStyle? = null,
    val tabs: TabPlayer? = null,
    val onlyTab: Int? = null,
    val tunes: Map<Int, PlayableTune> = emptyMap(),
)

/**
 * The style a loop is limited to ([BackingSource.onlyStyle]): the plays heard in the style of [name], as the text's
 * styles are named ([BackingLoopStyle.name]), or where [name] is null, the plays heard in the automatic style. A style
 * no section plays (a song keeps every style it holds) is heard over the plays of [over], the section its sheet was
 * opened for, where it has any, else over the whole song.
 */
data class OnlyStyle(val name: String?, val over: StyleOver? = null)

/** A section's plays: those of its grids [environments] where they are not sung over, or the sung section [sung]'s. */
data class StyleOver(val environments: List<Int>, val sung: Int?) {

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
 * ([Accompaniment.spans]) what the click counts it in: a span where a section's, or a tune's own, tempo or time signature changes.
 *
 * @param styleKind Where the first style heard comes from: the song's, where a section plays it.
 * @param instruments The instrument of each of the accompaniment's tracks, in its order, null for one Campfire does not
 *   play: what [mixedBy] sets their levels by, so a fader changes nothing that was arranged.
 * @param barsIntoSection The bar of the pattern each loop bar plays (how far into its section it is, round the pattern's
 *   own length), [Accompaniment.bars] long: the bar the step grid lights.
 * @param styles Every style the loop plays, the song's first where a section plays it, each with its tracks.
 * @param spans Each section's heard bars, in playing order, and the style of [styles] it plays; a tune changing its time
 *   signature has one for each stretch of a single one.
 * @param fillBars Which loop bars play their style's fills ([fillBarsOf]), [Accompaniment.bars] long: where the step grid
 *   lights a fill's row rather than the track it fills.
 * @param songBars For a loop limited to one style ([BackingSource.onlyStyle]) that leaves plays out, the bar of the whole
 *   song's loop each of its bars plays, [Accompaniment.bars] long, so that a page of the whole song lights the part heard;
 *   empty where every play is kept, each bar being the song's own.
 * @param tabTrack The accompaniment's track playing the tabs' notes ([arrangeTabs]), after every style's, mixed on
 *   [BackingMixKind.TAB] (its entry of [instruments] null), or null where the loop plays no tab.
 * @param onlyTab The tab the loop plays alone ([BackingSource.onlyTab]), whose bars are its own and none of the song's
 *   order: what lights the song by the loop's bar lights nothing then but that tab.
 * @param melodyTrack The accompaniment's track playing the tunes' melodies ([arrangeTunes]), after the tabs' where there
 *   is one, mixed on [BackingMixKind.MELODY] (its entry of [instruments] null), or null where the loop
 *   plays no tune.
 */
data class BackingLoop(
    val accompaniment: Accompaniment,
    val styleKind: BackingStyleKind,
    val instruments: List<BackingInstrument?>,
    val barsIntoSection: List<Int>,
    val styles: List<BackingLoopStyle> = listOf(BackingLoopStyle(name = null, kind = styleKind, firstTrack = 0, trackCount = instruments.size)),
    val spans: List<BackingLoopSpan> = emptyList(),
    val fillBars: List<Boolean> = emptyList(),
    val songBars: List<Int> = emptyList(),
    val tabTrack: Int? = null,
    val onlyTab: Int? = null,
    val melodyTrack: Int? = null,
) {

    /** The bar of the whole song's loop that the loop's bar [loopBar] (round the loop) plays ([songBars]). */
    fun songBarOf(loopBar: Int) = if (songBars.isEmpty()) loopBar else songBars[loopBar.mod(songBars.size)]

    /** The first of the loop's bars that plays the whole song's bar [songBar], or null where the loop leaves it out. */
    fun loopBarOf(songBar: Int): Int? = if (songBars.isEmpty()) songBar else songBars.indexOf(songBar).takeIf { it >= 0 }

    /** Whether the loop's bar [loopBar] (round the loop) plays its style's fills; false where none is known. */
    fun isFillBar(loopBar: Int) = fillBars.isNotEmpty() && fillBars[loopBar.mod(fillBars.size)]

    /** The style the loop's bar [loopBar] plays (round the loop), or null where the loop holds no bar. */
    fun styleAt(loopBar: Int): BackingLoopStyle? {
        if (accompaniment.bars <= 0) return null
        val bar = loopBar.mod(accompaniment.bars)
        val span = spans.firstOrNull { bar >= it.firstBar && bar < it.firstBar + it.bars } ?: return styles.singleOrNull()
        return styles.getOrNull(span.styleIndex)
    }

    /**
     * The accompaniment with each track at its kind's level in [mixer], times its own in [trackMixes] (the groovebox's,
     * by the style it is a track of); a track Campfire does not play stays silent. The automatic style is none of the
     * tracks a mix was set for, so it is heard whole, and so is the tabs' track, which only the mixer's Tabs row sets. A tab
     * looped alone ([onlyTab]) is heard at that row's volume even while the row is off: its own play was asked for.
     */
    fun mixedBy(mixer: BackingMixer, trackMixes: BackingTrackMixes = BackingTrackMixes()) = accompaniment.copy(
        tracks = accompaniment.tracks.mapIndexed { index, track ->
            if (index == tabTrack) {
                val level = if (onlyTab == null) mixer.levelOf(BackingMixKind.TAB) else mixer.volumeOf(BackingMixKind.TAB)
                return@mapIndexed track.copy(level = level)
            }
            if (index == melodyTrack) return@mapIndexed track.copy(level = mixer.levelOf(BackingMixKind.MELODY))
            val style = styles.firstOrNull { index >= it.firstTrack && index < it.firstTrack + it.trackCount }
            val ownLevel = if (style == null || style.kind == BackingStyleKind.AUTOMATIC) 1f else trackMixes.of(style.name).levelOf(index - style.firstTrack)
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
 * as its tempo and meter map ([Accompaniment.spans]). A sung section plays the style its directive names, else its
 * grid's; a grid plays the style its style line names
 * ([com.pandulapeter.campfire.chordpro.grid.ChordProGridSections.withSectionStyle]), else the song's, which
 * the song's own `{x_campfire_style}` names: the text's own style of a name before a built-in of that id. A section's style naming
 * nothing there, or nothing of its meter, plays the song's, and where that does too, the automatic one of its meter
 * ([playedStyleOf]). A guitar track plays the shapes `ui/chords` picks for the standard guitar: the text's `{define}`, then the player's
 * pick in [storedShapes] (`UserPreferences.storedChordShapes` of [ChordTuning.GUITAR]), then the app's first. The search
 * for a shape is slow, so this is called off the main thread. A source limited to one style ([BackingSource.onlyStyle])
 * plays only the plays heard in it, in the song's order, then round ([playsKeptFor]).
 *
 * A tab played at its place (`ChordProPlays.playsOf`), read for [BackingSource.tabs], is a play like a grid's, its own meter and tempo a span of the map,
 * its notes one track after the styles' ([arrangeTabs], [BackingLoop.tabTrack]), the band under it the chords named over
 * its staff in the style its own style line names where that fits its meter, else the song's, as an ABC tune's band (a
 * style line naming `none` leaves the tab alone, where the band would double its riff). A source of one tab alone
 * ([BackingSource.onlyTab]) loops that tab. An ABC tune ([BackingSource.tunes]) plays as a grid does, in its own meter
 * and through its changes of meter and tempo ([BackingStretch]), its melody one more track ([arrangeTunes], [BackingLoop.melodyTrack]), on its
 * own instrument ([ChordProTunes.instrumentsOf]), in its own style ([ChordProTunes.stylesOf]) as a grid is.
 */
suspend fun backingLoopOf(source: BackingSource, storedShapes: Map<String, String>, referencePitch: Int): BackingLoop? {
    // A newer edit's arrangement cancels this one, which then stops at its next stage rather than finishing for nothing.
    val context = currentCoroutineContext()
    val shapes = source.pitch.shapeTransposition
    val written = ChordProParser.parse(source.text).withTempo(source.tempo)
    val song = ChordProTransposer.transpose(written, shapes)
    // The plays are found in the text as written, as the page finds them (songBackingPlaysOf): a tab whose frets were
    // moved may read otherwise, and a section's chords moved by a key change no longer match what it is sung over.
    val writtenPlays = playsOf(written, source)
    val allPlays = writtenPlays.withChordsOf(song, shapes)
    if (allPlays.none(SongPlay::isHeard)) return null
    context.ensureActive()
    val allTimings = allPlays.map { play ->
        BackingBarTiming(
            timeSignature = timeSignatureOf(play.time) ?: TimeSignature.COMMON_TIME,
            bpm = MetronomePattern.coerceBpm(ChordProTempo.parse(play.tempo) ?: MetronomePattern.DEFAULT_BPM),
        )
    }
    val resolver = StyleResolver(source.text, ::readBuiltInStyle)
    val songStyleName = ChordProBacking.styleNameOf(song)
    val sectionStyles = ChordProGridSections.stylesOf(source.text)
    val tuneStyles = if (source.tunes.isEmpty()) emptyList() else ChordProTunes.stylesOf(source.text)
    val onlyStyle = source.onlyStyle
    suspend fun styleHeardIn(play: SongPlay, meter: TimeSignature): LoopStyle {
        val resolved = play.styleName?.let { resolver.resolve(it, meter) }
            ?: resolver.resolve(play.grid?.let { sectionStyles.getOrNull(it.environment) }, meter)
            ?: resolver.resolve((play.source as? PlayedTune)?.let { tuneStyles.getOrNull(it.environment) }, meter)
            ?: resolver.resolve(songStyleName, meter)
        return LoopStyle(resolved = resolved, meter = meter)
    }
    val heardStyles = allPlays.mapIndexed { index, play -> styleHeardIn(play, allTimings[index].timeSignature) }
    // A style no section plays is heard over the section its sheet was opened for, in place of the section's own.
    val over = onlyStyle?.over?.takeIf { onlyStyle.name != null && heardStyles.none { it.resolved?.name == onlyStyle.name } }
    val allPlayedStyles = if (over == null) {
        heardStyles
    } else {
        heardStyles.mapIndexed { index, heard ->
            val play = allPlays[index]
            if (play.grid?.let { over.holds(it.environment, play.sung) } == true) LoopStyle(resolver.resolve(onlyStyle.name, heard.meter) ?: heard.resolved, heard.meter) else heard
        }
    }
    val kept = playsKeptFor(
        onlyStyle = source.onlyStyle,
        styleNames = allPlayedStyles.map { it.resolved?.name },
        soundsChord = allPlays.map(SongPlay::isHeard),
    )
    val plays = kept.map(allPlays::get)
    val timingsOfPlays = kept.map { barTimingsOf(allPlays[it], opening = allTimings[it]) }
    val timings = timingsOfPlays.flatten()
    val stretches = plays.flatMapIndexed { index, play -> stretchesOf(index, play.bars, timingsOfPlays[index]) }
    val playedStyles = stretches.map { stretch ->
        allPlayedStyles[kept[stretch.play]].takeIf { it.meter == stretch.timeSignature } ?: styleHeardIn(plays[stretch.play], stretch.timeSignature)
    }
    // The song's style leads where a section plays it, so that a single style's tracks are the loop's first, as they were
    // before sections had styles of their own; the others follow in the order they are first heard.
    val songStyle = resolver.resolve(songStyleName, timings.first().timeSignature)?.let { LoopStyle(it, timings.first().timeSignature) }
    val loopedStyles = (listOfNotNull(songStyle?.takeIf { it in playedStyles }) + playedStyles).distinct()
    val styles = loopedStyles.map { it.resolved?.style ?: automaticStyleOf(it.meter) }
    val styleOfStretch = playedStyles.map(loopedStyles::indexOf)
    val sections = plays.map { it.bars }
    val stretchBars = stretches.map { it.bars }
    // What a section is sung over in another key may be a chord the song writes nowhere.
    val movedChords = allPlays.filterIndexed { index, _ -> writtenPlays[index].keyChanges.isNotEmpty() }
        .flatMapTo(mutableSetOf()) { play -> play.bars.flatMap { bar -> bar.chords.mapNotNull { it.name } } }
    val guitarVoicingOf = guitarVoicingsOf(song, movedChords, storedShapes)
    context.ensureActive()
    val accompaniment = arrangeBacking(
        sections = stretchBars,
        styles = styles,
        styleOfSection = styleOfStretch,
        setting = BackingSetting(
            timeSignature = timings.first().timeSignature,
            bpm = timings.first().bpm,
            capo = source.pitch.capo,
            referencePitch = referencePitch,
            barTimings = timings,
        ),
        guitarVoicingOf = guitarVoicingOf,
        ensureActive = context::ensureActive,
    ) ?: return null
    val tabs = plays.map { (it.source as? PlayedTab)?.tab }
    val tabTrack = accompaniment.tracks.size.takeIf { tabs.any { it != null } }
    // A tab never changes its meter, so its one stretch is the play; a play of no bars has none, and nothing to swing.
    val styleOfPlay = stretches.indices.associate { stretches[it].play to styles[styleOfStretch[it]] }
    val tabSwings = plays.indices.map { play -> styleOfPlay[play]?.let(::BackingSwing) }
    val tabHits = tabTrack?.let { arrangeTabs(sections, tabs, tabSwings, timings, pitchShift = shapes + source.pitch.capo, track = it) }
    val tunes = plays.map { (it.source as? PlayedTune)?.tune }
    val tuneInstruments = if (source.tunes.isEmpty()) emptyList() else ChordProTunes.instrumentsOf(source.text)
    val melodyVoices = tunes.map { tune -> (tune?.let { tuneInstruments.getOrNull(it.environment) } ?: ChordProTunes.DEFAULT_INSTRUMENT).voice }
    val melodyTrack = (accompaniment.tracks.size + listOfNotNull(tabTrack).size).takeIf { tunes.any { it != null } }
    val melodyHits = melodyTrack?.let { arrangeTunes(sections, tunes, melodyVoices, timings, pitchShift = shapes + source.pitch.capo, track = it) }
    var firstTrack = 0
    val loopStyles = loopedStyles.mapIndexed { index, looped ->
        val kind = looped.resolved?.kind ?: BackingStyleKind.AUTOMATIC
        BackingLoopStyle(name = looped.resolved?.name, kind = kind, firstTrack = firstTrack, trackCount = styles[index].tracks.size)
            .also { firstTrack += it.trackCount }
    }
    return BackingLoop(
        accompaniment = accompaniment.copy(tracks = accompaniment.tracks + listOfNotNull(tabHits, melodyHits)),
        styleKind = loopStyles.first().kind,
        instruments = styles.flatMap { style -> style.tracks.map { it.kind } } + listOfNotNull(tabTrack, melodyTrack).map { null },
        barsIntoSection = barsIntoSectionOf(stretchBars, accompaniment.bars),
        styles = loopStyles,
        spans = spansOf(plays, stretches, styleOfStretch, accompaniment.bars),
        fillBars = fillBarsOf(sectionOfBarOf(stretchBars, accompaniment.bars)),
        songBars = if (kept.size == allPlays.size) emptyList() else songBarsOf(allPlays, kept, accompaniment.bars),
        tabTrack = tabTrack,
        onlyTab = source.onlyTab,
        melodyTrack = melodyTrack,
    )
}

/**
 * The plays [source] loops of [song]: the song's ([ChordProPlays.playsOf], its tabs read for [BackingSource.tabs]), or
 * the one tab [BackingSource.onlyTab] names alone, in its own style, none where it is not there or no reader is given.
 */
private fun playsOf(song: ChordProSong, source: BackingSource): List<SongPlay> {
    val onlyTab = source.onlyTab ?: return ChordProPlays.playsOf(song, source.tabs, source.tunes)
    val tab = source.tabs?.let { ChordProTabPlayback.tabsOf(song, it) }?.firstOrNull { it.environment == onlyTab } ?: return emptyList()
    return listOf(SongPlay(PlayedTab(tab), sung = null, styleName = tab.style))
}

/**
 * These plays of a song as written with the chords of the shapes fingered: a grid's are those of [song], the same song
 * moved by [shapes] semitones and its key changes, a tab's and a tune's are moved as that one's are (a tune's, as abc2svg
 * heard them, by its key change already). A tab's notes stay as written, and are moved as they are arranged. A section
 * of a song whose key changes is played in its own key instead, notes and all ([SongPlay.inKeyHeard]).
 */
private fun List<SongPlay>.withChordsOf(song: ChordProSong, shapes: Int): List<SongPlay> {
    val grids = ChordProGrids.gridsOf(song).associateBy { it.environment }
    return map { play ->
        if (play.keyChanges.isNotEmpty()) return@map play.inKeyHeard(shapes)
        when (val source = play.source) {
            is PlayedGrid -> play.copy(source = PlayedGrid(grids[source.environment] ?: source.grid))
            is PlayedTab -> play.copy(source = PlayedTab(source.tab.withChordsMovedBy(shapes)))
            is PlayedTune -> play.copy(source = PlayedTune(source.tune.withChordsMovedBy(shapes)))
        }
    }
}

/** The bar of the whole song's loop each bar of a loop of the plays [kept] of [allPlays] plays, [loopBars] long. */
private fun songBarsOf(allPlays: List<SongPlay>, kept: List<Int>, loopBars: Int): List<Int> {
    val firstBars = allPlays.runningFold(0) { firstBar, play -> firstBar + play.bars.size }
    return kept.flatMap { index -> firstBars[index] until firstBars[index] + allPlays[index].bars.size }.take(loopBars)
}

/**
 * The indices of the plays a loop limited to [onlyStyle] is made of, in song order: those heard in that style, each play
 * heard in the style named by its entry of [styleNames] (null for the automatic style). Every play where [onlyStyle] is
 * null, and where none of the plays it keeps sounds a chord ([soundsChord]), since a loop of none would play nothing: a
 * style no section plays any longer (an undo took it away) is heard over the whole song instead.
 */
internal fun playsKeptFor(onlyStyle: OnlyStyle?, styleNames: List<String?>, soundsChord: List<Boolean>): List<Int> {
    val all = styleNames.indices.toList()
    if (onlyStyle == null) return all
    val kept = all.filter { styleNames[it] == onlyStyle.name }
    return if (kept.any(soundsChord::get)) kept else all
}

/**
 * Whether anything but drums sounds in this play: a chord anywhere, a note of a tune, or a note of a tab, in a bar its
 * columns read and of an instrument with a voice.
 */
internal fun SongPlay.isHeard() = bars.any { bar -> bar.chords.any { it.name != null } } ||
    (source as? PlayedTune)?.tune?.notes?.isNotEmpty() == true ||
    (source as? PlayedTab)?.tab?.bars?.any { it.isReadable && it.moments.isNotEmpty() && tabVoiceOf(it.tuning?.instrument) != null } == true

/** The heard bars of each of the [stretches] of [plays] in a loop of [loopBars], one past its end left out and the last one cut there. */
private fun spansOf(plays: List<SongPlay>, stretches: List<BackingStretch>, styleOfStretch: List<Int>, loopBars: Int): List<BackingLoopSpan> {
    var firstBar = 0
    return stretches.mapIndexedNotNull { index, stretch ->
        val play = plays[stretch.play]
        val bars = minOf(stretch.bars.size, loopBars - firstBar)
        if (bars <= 0) return@mapIndexedNotNull null
        BackingLoopSpan(
            environment = play.source.environment,
            firstBar = firstBar,
            bars = bars,
            styleIndex = styleOfStretch[index],
            sung = play.sung,
            isTab = play.source is PlayedTab,
            isTune = play.source is PlayedTune,
        ).also { firstBar += bars }
    }
}

/** A style a loop plays: [resolved], or the automatic one of [meter] where that is null. */
private data class LoopStyle(val resolved: ResolvedStyle?, val meter: TimeSignature)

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
 * The shape a guitar track plays each chord of [song] and of [moreChords] with, by the name the grid writes, as `selectShape` picks it for
 * the standard guitar. A name another spelling of the same chord stands for (`(G)` beside `G`) is found by its notes.
 */
private fun guitarVoicingsOf(song: ChordProSong, moreChords: Set<String>, storedShapes: Map<String, String>): (String) -> ChordVoicing? {
    val unsearched = songChordsOf(song = song, notation = ChordNotation.STANDARD, tuning = ChordTuning.GUITAR, searchesShapes = false, moreChords = moreChords)
    lastGuitarVoicings?.takeIf { it.chords == unsearched && it.storedShapes == storedShapes }?.let { return it.voicingOf }
    val chords = songChordsOf(song = song, notation = ChordNotation.STANDARD, tuning = ChordTuning.GUITAR, moreChords = moreChords)
        .map { chord -> chord to selectShape(chord = chord, tuning = ChordTuning.GUITAR, storedShapes = storedShapes).shape }
    val byName = chords.associate { (chord, shape) -> (chord.spelling ?: chord.name) to shape }
    val byChord = chords.associate { (chord, shape) -> chord.chord to shape }
    val voicingOf = { name: String -> byName[name] ?: ChordProChords.parse(name)?.let(byChord::get) }
    lastGuitarVoicings = LastGuitarVoicings(chords = unsearched, storedShapes = storedShapes, voicingOf = voicingOf)
    return voicingOf
}

/**
 * The shapes the last song arranged was played with ([guitarVoicingsOf]), kept with the chords they were found for (as
 * read without the search, which is the slow part) and the stored shapes they were picked from: a tempo, swing, or style
 * edit arranges the loop again over the same chords, which then search for no shape again. One value, written whole, so
 * that two arrangements overlapping on the arranging dispatcher at worst search twice.
 */
private class LastGuitarVoicings(val chords: List<SongChord>, val storedShapes: Map<String, String>, val voicingOf: (String) -> ChordVoicing?)

@Volatile
private var lastGuitarVoicings: LastGuitarVoicings? = null
