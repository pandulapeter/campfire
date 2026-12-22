/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import com.pandulapeter.campfire.presentation.ui.backing.SungHeard
import com.pandulapeter.campfire.presentation.ui.backing.SungWordPlace
import com.pandulapeter.campfire.presentation.ui.backing.SungWords
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * What a page draws of its song's [backing] as it plays, followed once for the whole page ([follow]) rather than by each
 * line: the bar lit and filled on a grid line ([gridBarOf]), the bar and moment lit on a tab ([tabLightOf]), the chord lit on a line sung over a grid and the words sung to
 * it ([sungChordOf], [sungWordsOf]), how far the section heard has played ([sectionFillOf]), and how dimmed a part already
 * played is ([dimmingOf]). A line takes its own state here and reads it only in its drawing, so a page with a backing does
 * no work per frame while it plays nothing, and while it plays, a bar heard redraws only the lines the light moves
 * between: the cost of a collector of the backing's state per line, which every frame of any animation woke, is gone.
 *
 * A line's light moves as its own collector moved it: one crossfade at a time, what is heard meanwhile conflated into the
 * last ([Followed]). A line drawn while its light is on, or while it is dimmed, shows that at once.
 */
@Stable
internal class BackingFollower(private val backing: GridBacking) {

    /** The order the page dims what it has played by ([SongPlayOrder]), written by the page as its sections change. */
    var order by mutableStateOf<SongPlayOrder?>(null)

    /** Where the page's tabs are drawn ([tabRunPlacesOf]), written by the page as its sections change. */
    var tabPlaces by mutableStateOf<TabRunPlaces?>(null)

    private val gridBars = HashMap<GridLineKey, Followed<Int?, GridBarProgress>>()
    private val sungChords = HashMap<PlayedPart.Sung, Followed<Int?, GridBarLight<Int>>>()
    private val sungWords = HashMap<SungWordsKey, Followed<SungWords?, GridBarLight<SungWords>>>()
    private val sungPlaces = HashMap<PlayedPart.Sung, Followed<SungWordPlace?, GridBarLight<SungWordPlace>>>()
    private val dimmings = HashMap<PlayedPart, Followed<Boolean, PlayedDimming>>()
    private val tabLights = HashMap<Int, FollowedTab>()

    /** How far the bar heard has played, which the heading of the section heard draws ([sectionFillOf]). */
    private var sectionFill by mutableStateOf(BarFill(bar = null, fraction = 0f))

    /** The bar lit on the grid line [key] and how far it is filled ([GridBarProgress]). */
    fun gridBarOf(key: GridLineKey) = gridBar(key).state

    /** The bar and the moment lit on the tab [environment] ([TabMomentLight]). */
    fun tabLightOf(environment: Int) = tabLight(environment).light

    /** The chord lit on the line [sung] of a section sung over a grid, where it is drawn ([rememberSungChordLight]). */
    fun sungChordOf(sung: PlayedPart.Sung) = sungChord(sung).state

    /**
     * The words lit on the line [sung], drawn as [text], where it is drawn ([rememberSungWordsLight]), lit at once
     * where [order] has them heard there when the line is first drawn, as the page's [order] says from then on.
     */
    fun sungWordsOf(sung: PlayedPart.Sung, text: SungText, order: SongPlayOrder) = sungWords.getOrPut(SungWordsKey(sung, text)) {
        // Read without observation, or the composition registering the line would compose again with every chord heard.
        val words = Snapshot.withoutReadObservation { wordsOn(sung, text, order, backing.heardSung()) }
        Followed(GridBarLight(words), words) { light, values -> values.collect { light.moveTo(it) } }
    }.state

    /**
     * The place the play heard has reached on the line [sung], where it is drawn ([sungPlaceOn]): what is before it is
     * sung. Lit at once where [order] has the line heard when it is first drawn, as the page's [order] says from then on.
     */
    fun sungPlaceOf(sung: PlayedPart.Sung, order: SongPlayOrder) = sungPlaces.getOrPut(sung) {
        // Read without observation, or the composition registering the line would compose again with every chord heard.
        val place = Snapshot.withoutReadObservation { sungPlaceOn(sung, order, backing.heardSung(), current = null) }
        Followed(GridBarLight(place), place) { light, places -> places.collect { light.moveTo(it) } }
    }.state

    /**
     * The dimming of [part] as laid out by [order], dimmed at once where it has been played when it is first drawn, as
     * the page's [order] says from then on.
     */
    fun dimmingOf(part: PlayedPart, order: SongPlayOrder) = dimmings.getOrPut(part) {
        val isDimmed = Snapshot.withoutReadObservation { part.isDimmedAt(order, order.playedTo(backing.heardBeat()?.accompanimentBar, backing.heardTab())) }
        Followed(PlayedDimming(isDimmed), isDimmed) { dimming, values -> values.collectLatest { dimming.dimTo(it) } }
    }.state

    /**
     * How far the heading of [place] has played, from 0 to 1, the bar heard counted as far as it is filled
     * ([GridBacking.progressOf]), or null while it is not the section heard. Reads the fill only for the section heard,
     * so a frame of the fill redraws no other heading.
     */
    fun sectionFillOf(place: BackingPlace): Float? {
        if (backing.progressOf(place, 0f) == null) return null
        val filled = sectionFill
        val isOfBarHeard = filled.bar != null && filled.bar == backing.heardBeat()?.accompanimentBar
        return backing.progressOf(place, if (isOfBarHeard) filled.fraction else 0f)
    }

    /** Follows the backing for as long as the page is drawn, moving each line's state as what it plays moves. */
    suspend fun follow() = coroutineScope {
        val scope = this
        launch {
            var litLine: GridLineKey? = null
            snapshotFlow { backing.litBar() }.collect { lit ->
                val line = lit?.let { GridLineKey(it.environment, it.line) }
                if (litLine != null && litLine != line) litLine?.let { gridBar(it).moveTo(scope, null) }
                if (lit != null && line != null) gridBar(line).moveTo(scope, lit.bar)
                litLine = line
            }
        }
        launch {
            snapshotFlow { backing.litBar()?.let { bar -> backing.heardBeat()?.let { bar to it } } }.collectLatest { heard ->
                val (bar, beat) = heard ?: return@collectLatest
                val progress = gridBarOf(GridLineKey(bar.environment, bar.line))
                glideThroughOrHold(beat, isHeld = backing.isHeld(), from = progress.heardOf(bar.bar)) { progress.fillTo(bar.bar, it) }
            }
        }
        launch {
            var litTab: Int? = null
            snapshotFlow { backing.heardTab() }.collect { heard ->
                litTab?.takeIf { it != heard?.environment }?.let { tabLight(it).moveTo(scope, bar = null, moment = null) }
                if (heard != null) tabLight(heard.environment).bar.moveTo(scope, TabLitBar(heard.system, heard.bar))
                litTab = heard?.environment
            }
        }
        launch {
            // The moment heard is worked out from the beat and the tempo, as the bar's fill is, never reported per note.
            snapshotFlow { backing.heardTab()?.let { tab -> backing.heardBeat()?.let { tab to it } } }.collectLatest { heard ->
                val (tab, beat) = heard ?: return@collectLatest
                val followed = tabLight(tab.environment)
                // Held, the bar is lit with no moment in it: nothing is struck until the backing plays again.
                if (backing.isHeld()) return@collectLatest followed.moment.moveTo(scope, null)
                val beatEnd = beatEndOf(beat.beatIndex, beat.timeSignature.beats)
                glideThrough(beat) { fraction ->
                    followed.moment.moveTo(scope, tab.momentAt(fraction, beatEnd)?.let { TabLitMoment(TabLitBar(tab.system, tab.bar), tab.index, it, tab.moments.size) })
                }
            }
        }
        launch {
            var sungLine: PlayedPart.Sung? = null
            snapshotFlow { order to backing.heardSung() }.collect { (order, heard) ->
                val line = heard?.let { SungLine(it.sung, it.line) }?.let { line ->
                    order?.sectionOfSungLine(line, heard.occurrence)?.let { PlayedPart.Sung(it, line) }
                }
                if (sungLine != null && sungLine != line) sungLine?.let { sungChord(it).moveTo(scope, null) }
                if (heard != null && line != null) sungChord(line).moveTo(scope, heard.chord)
                sungLine = line
                sungWords.forEach { (key, followed) ->
                    followed.moveTo(scope, wordsOn(key.line, key.text, order, heard))
                }
                sungPlaces.forEach { (sung, followed) -> followed.moveTo(scope, sungPlaceOn(sung, order, heard, followed.value)) }
            }
        }
        launch {
            snapshotFlow { backing.heardBeat() }.collectLatest { beat ->
                val bar = beat?.accompanimentBar ?: return@collectLatest
                val from = sectionFill.takeIf { it.bar == bar }?.fraction ?: 0f
                glideThroughOrHold(beat, isHeld = backing.isHeld(), from = from) { sectionFill = BarFill(bar, it) }
            }
        }
        snapshotFlow { order?.let { it to it.playedTo(backing.heardBeat()?.accompanimentBar, backing.heardTab()) } to backing.heardSung() }.collect { (position, sung) ->
            dimmings.forEach { (part, followed) -> followed.moveTo(scope, position?.let { (order, at) -> part.isDimmedAt(order, at, sung) } == true) }
        }
    }

    private fun gridBar(key: GridLineKey) = gridBars.getOrPut(key) { Followed(GridBarProgress(), null) { progress, bars -> bars.collect { progress.moveTo(it) } } }

    private fun tabLight(environment: Int) = tabLights.getOrPut(environment) { FollowedTab(TabMomentLight()) }

    private fun sungChord(line: PlayedPart.Sung) = sungChords.getOrPut(line) { Followed(GridBarLight(), null) { light, chords -> chords.collect { light.moveTo(it) } } }

    private fun PlayedPart.isDimmedAt(order: SongPlayOrder, at: Int?, sung: SungHeard? = backing.heardSung()) = at != null && isDimmed(order, at, sung)
}

/**
 * The page's [BackingFollower], provided around its sections where the song drawn has a backing ([LocalGridBacking]): song
 * details', and the song editor's Visual pane's. Not static: the Visual pane follows each change of what the draft
 * plays with a follower of its own, which would otherwise recompose every part and line rather than its readers.
 */
internal val LocalBackingFollower = compositionLocalOf<BackingFollower?> { null }

/**
 * The words [heard] on the line [sung] drawn as [text], or null where they take none of it, or where [order] draws
 * the play heard in another section (a chorus and its recalls).
 */
private fun wordsOn(sung: PlayedPart.Sung, text: SungText, order: SongPlayOrder?, heard: SungHeard?): SungWords? {
    if (heard == null || heard.sung != sung.line.ordinal || order?.sectionOfSungLine(sung.line, heard.occurrence) != sung.section) return null
    return heard.words?.takeIf { it.rangeOn(sung.line.line, text.length, text::positionOf) != null }
}

/**
 * The place the play [heard] has reached on the line [sung], where [order] draws that play: the chord heard where it
 * stands on this line (after its last word too, where the words light nothing), the line's start where the words sung to
 * a chord of a line before run on into it, and where it was ([current]) through a silence the grid holds on this line, so
 * that what was sung stays dimmed until the next chord is heard; null on any other line, and in any other play.
 */
internal fun sungPlaceOn(sung: PlayedPart.Sung, order: SongPlayOrder?, heard: SungHeard?, current: SungWordPlace?): SungWordPlace? {
    if (heard == null || heard.sung != sung.line.ordinal || order?.sectionOfSungLine(sung.line, heard.occurrence) != sung.section) return null
    val line = sung.line.line
    val words = heard.words ?: return current.takeIf { heard.line == line }
    val until = words.until
    return when {
        words.from.line == line -> words.from
        words.from.line < line && (until == null || until.line >= line) -> SungWordPlace.startOf(line)
        else -> null
    }
}

/** A line sung over a grid, where it is drawn, with its text as drawn, which decides which words heard touch it. */
private data class SungWordsKey(val line: PlayedPart.Sung, val text: SungText)

/** How much ([fraction], 0 to 1) of the loop's bar [bar] has been heard. */
private class BarFill(val bar: Int?, val fraction: Float)

/**
 * A tab's [light], its bar and its moment each moved as a line's state is ([Followed]). A moment shorter than the
 * crossfade cuts it short rather than being skipped, so that every one is lit.
 */
private class FollowedTab(val light: TabMomentLight) {
    val bar = Followed<TabLitBar?, GridBarLight<TabLitBar>>(light.bar, null) { lit, bars -> bars.collect { lit.moveTo(it) } }
    val moment = Followed<TabLitMoment?, GridBarLight<TabLitMoment>>(light.moment, null) { lit, moments -> moments.collectLatest { lit.moveTo(it) } }

    fun moveTo(scope: CoroutineScope, bar: TabLitBar?, moment: TabLitMoment?) {
        this.bar.moveTo(scope, bar)
        this.moment.moveTo(scope, moment)
    }
}

/**
 * The [state] of one line, moved by [move] to each value the page hands it ([moveTo]) the way a collector of the line's
 * own would: one value at a time, the ones arriving meanwhile conflated into the last. Nothing runs for it until it is
 * first handed a value other than [initial], and the line's state is all it holds after that.
 */
private class Followed<T, S>(val state: S, initial: T, private val move: suspend (state: S, values: Flow<T>) -> Unit) {
    private val target = MutableStateFlow(initial)

    /** The value last handed over, which the state is moving to. */
    val value get() = target.value
    private var job: Job? = null

    fun moveTo(scope: CoroutineScope, value: T) {
        if (value == target.value) return
        target.value = value
        if (job?.isActive != true) job = scope.launch { move(state, target) }
    }
}
