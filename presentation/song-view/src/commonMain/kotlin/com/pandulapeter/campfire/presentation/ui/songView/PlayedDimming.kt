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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.pandulapeter.campfire.presentation.ui.backing.SungHeard
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine
import kotlinx.coroutines.flow.collectLatest

/**
 * What the song's backing plays and has played of the section [section] (its index among those laid out, by [order]), lit
 * and dimmed as the page follows the backing ([BackingFollower]): nothing while it plays nothing, so stopping it brings
 * every line back.
 */
@Stable
internal class SectionPlays(private val follower: BackingFollower, private val order: SongPlayOrder, private val section: Int) {

    /**
     * The chunk's dimming: dimmed once every line of the section the backing plays has been played, or the backing has
     * skipped a section it plays nothing of; the chunk is dimmed then, not each line.
     */
    fun sectionDimming() = follower.dimmingOf(PlayedPart.Section(section), order)

    /** The grid line [key], dimmed by itself: played, in a section with lines still ahead. */
    fun gridLineDimming(key: GridLineKey) = follower.dimmingOf(PlayedPart.GridLine(section, key), order)

    /** The sung [line], dimmed by itself: sung, in a section with lines still ahead. */
    fun sungLineDimming(line: SungLine) = follower.dimmingOf(PlayedPart.Sung(section, line), order)

    /** The place the play this section draws has reached on the sung [line] while it is heard ([sungPlaceOn]). */
    fun sungPlaceLight(line: SungLine) = follower.sungPlaceOf(PlayedPart.Sung(section, line), order)

    /** The chord lit on the sung [line] while the play this section draws is heard. */
    fun sungChordLight(line: SungLine) = follower.sungChordOf(PlayedPart.Sung(section, line))

    /** The words lit on the sung [line], drawn as [text], while the play this section draws is heard. */
    fun sungWordsLight(line: SungLine, text: SungText) = follower.sungWordsOf(PlayedPart.Sung(section, line), text, order)
}

/** What the backing has played of the section a chunk draws, provided around each chunk, and each part of the Visual pane. */
internal val LocalSectionPlays = staticCompositionLocalOf<SectionPlays?> { null }

/** A part of the page that is dimmed once the backing has played it ([SongPlayOrder]): a section's chunk, or one of its lines. */
internal sealed interface PlayedPart {

    /** Whether this is dimmed when the bar of index [at] of [order] is heard, with [sung] what is heard in it. */
    fun isDimmed(order: SongPlayOrder, at: Int, sung: SungHeard?): Boolean

    /** A chunk of the section [section], dimmed once every line of it the backing plays has been played. */
    data class Section(val section: Int) : PlayedPart {
        override fun isDimmed(order: SongPlayOrder, at: Int, sung: SungHeard?) = order.isSectionPlayed(section, at, sung)
    }

    /** The grid line [key] drawn in [section], dimmed by itself while lines of its section are still ahead. */
    data class GridLine(val section: Int, val key: GridLineKey) : PlayedPart {
        override fun isDimmed(order: SongPlayOrder, at: Int, sung: SungHeard?) =
            order.isGridLinePlayed(section, key, at) && !order.isSectionPlayed(section, at, sung)
    }

    /** The sung [line] drawn in [section], dimmed by itself while lines of its section are still ahead. */
    data class Sung(val section: Int, val line: SungLine) : PlayedPart {
        override fun isDimmed(order: SongPlayOrder, at: Int, sung: SungHeard?) =
            order.isSungLinePlayed(section, line, at, sung) && !order.isSectionPlayed(section, at, sung)
    }
}

/**
 * How dimmed a part of the page is ([PlayedPart]), faded to each new state: read only by its layer, so a bar heard
 * recomposes nothing. Its layer is there only while it is dimmed or fading ([isLayered]), so a page that has played
 * nothing, or has faded back after a stop, draws its lines with none.
 */
@Stable
internal class PlayedDimming(isDimmed: Boolean) {
    private val alpha = Animatable(if (isDimmed) PLAYED_ALPHA else 1f)

    /** Whether the part is played, which its fade is on its way to. */
    var isPlayed by mutableStateOf(isDimmed)
        private set

    /** How opaque the part is drawn right now, from [PLAYED_ALPHA] to 1. */
    val opacity get() = alpha.value

    var isLayered by mutableStateOf(isDimmed)
        private set

    val layer: GraphicsLayerScope.() -> Unit = { alpha = this@PlayedDimming.alpha.value }

    suspend fun dimTo(isDimmed: Boolean) {
        isPlayed = isDimmed
        if (isDimmed) isLayered = true
        alpha.animateTo(if (isDimmed) PLAYED_ALPHA else 1f, tween(DIMMING_MILLIS))
        if (!isDimmed) isLayered = false
    }
}

/**
 * Draws this as dimmed as [dimming] says, in a layer of its own only while it is dimmed at all, which is decided when it
 * is placed: only the alpha changes, never the layout, and a part that has never been played has no layer. The layer cuts off
 * what is drawn outside it, so it is [overhang] wider on either side than what it draws, whose content may reach that far.
 */
internal fun Modifier.dimmedBy(dimming: PlayedDimming, overhang: Dp = 0.dp) = layout { measurable, constraints ->
    val room = overhang.roundToPx()
    val placeable = measurable.measure(if (room == 0) constraints else constraints.offset(horizontal = 2 * room))
    layout(placeable.width - 2 * room, placeable.height) {
        if (dimming.isLayered) placeable.placeWithLayer(-room, 0, layerBlock = dimming.layer) else placeable.place(-room, 0)
    }
}.then(if (overhang == 0.dp) Modifier else Modifier.padding(horizontal = overhang))

/**
 * Dims what this draws once [isDimmed], and brings it back once not, both faded as [PlayedDimming] fades: read only by
 * its layer and a coroutine, so a bar heard recomposes nothing. Only the alpha changes, never the layout.
 */
@Composable
internal fun Modifier.dimmedOncePlayed(isDimmed: () -> Boolean): Modifier {
    val currentIsDimmed by rememberUpdatedState(isDimmed)
    // Read without observation, or the composition would read the backing's state and compose again with every beat.
    val dimming = remember { PlayedDimming(Snapshot.withoutReadObservation { isDimmed() }) }
    LaunchedEffect(dimming) {
        snapshotFlow { currentIsDimmed() }.collectLatest(dimming::dimTo)
    }
    return dimmedBy(dimming)
}

/** How opaque a part of the page the backing has played is drawn, a line or a bar of a tab or tune heard. */
internal const val PLAYED_ALPHA = 0.45f
private const val DIMMING_MILLIS = 400
