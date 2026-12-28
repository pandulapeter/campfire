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

import com.pandulapeter.campfire.presentation.ui.songView.grid.DecidedGrid
import com.pandulapeter.campfire.presentation.ui.songView.grid.hasSameCellsAs
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** How the sections of [SongLyrics] get to the place a change of its layout gives them. */
enum class SectionMotion {

    /**
     * A change that comes on its own - a window maximised, a step of the text size, a preference switched - is narrated:
     * every section springs from where it was to its new place ([SectionGlides]). Only the place is animated, never the
     * size: a section is laid out at its new size at once, so its lines, controls, and chips are arranged once and travel
     * with it, rather than being arranged again at every size it passes through on the way.
     */
    SPRING,

    /**
     * A change that keeps coming - a pinch, a window edge being dragged - is followed as it comes, and only the jump a
     * section makes where the grid changes is glided over: a spring restarted on every frame would trail behind the
     * change.
     */
    GLIDE,

    /**
     * Every section is simply where the layout puts it, which is the editor's Visual pane: it shows what is being typed rather
     * than narrating it, and every edit that changes a section's height would otherwise move every section below it.
     */
    NONE,
}

/**
 * The glide of every section to a new place, see [SongSectionsLayout] and [SectionMotion]. The positions are followed in the
 * lookahead pass and the offsets read in the approach pass, both by the key of each section, so a section that is
 * added or edited has no position to glide from.
 */
internal class SectionGlides(
    private val scope: CoroutineScope,
    private val spec: AnimationSpec<IntOffset>,
) {

    private val glides = HashMap<Any, SectionGlide>()
    private val sizeGlides = HashMap<Any, SectionGlide>()
    private var lastKeys: List<Any>? = null
    private var lastGrid: DecidedGrid? = null
    private var lastArrival: Any? = null

    /** Whether the last layout followed is glided to. */
    var isGliding = false
        private set

    /** How far from its place the chunk or the card of [key] is drawn, which is state. */
    fun offsetOf(key: Any) = glides[key]?.offset ?: IntOffset.Zero

    /** How much wider and taller than its place the card of [key] is drawn, which is state. */
    fun sizeOffsetOf(key: Any) = sizeGlides[key]?.offset ?: IntOffset.Zero

    /**
     * Takes the [positions] the sections of [keys] are placed at in [grid], and starts a glide for every one whose
     * position moved: every one where [glidesEveryMove], otherwise only where the grid changed (see [SectionMotion]).
     * A new [arrival] (`SongNotations.arrival`) places every one at once for the pass that first sees it. The [sizes]
     * the same keys are placed at, where one is not null (the cards'), change the same way: a card is only a
     * background, so growing it on the spring its neighbours move on re-arranges nothing in it, and a card that shrank or
     * grew at once would have its edge jump while everything around it glides.
     */
    fun follow(keys: List<Any>, grid: DecidedGrid, positions: Array<IntOffset>, sizes: List<IntSize?>, glidesEveryMove: Boolean, arrival: Any?) {
        // A tune's first rendering is data arriving: the pass that lays it out sends every section straight to its new
        // place, the grid's jump included, and only that pass. A token rather than a flag, which would stay set until the
        // song is next composed and silence a later move that only measures.
        val isArrival = arrival != null && arrival !== lastArrival
        lastArrival = arrival
        // Compared by content: the list is built anew for every pass, and the same keys are nothing to clean up after.
        if (keys != lastKeys) {
            val current = keys.toHashSet()
            glides.entries.removeAll { (key, glide) -> (key !in current).also { if (it) glide.stop() } }
            sizeGlides.entries.removeAll { (key, glide) -> (key !in current).also { if (it) glide.stop() } }
            lastKeys = keys
        }
        val isNewGrid = lastGrid.let { it != null && !it.hasSameCellsAs(grid) }
        lastGrid = grid
        isGliding = !isArrival && (glidesEveryMove || isNewGrid)
        keys.forEachIndexed { index, key ->
            glides.getOrPut(key) { SectionGlide(scope, spec) }.follow(positions[index], isGliding)
            sizes[index]?.let { size -> sizeGlides.getOrPut(key) { SectionGlide(scope, spec) }.follow(IntOffset(size.width, size.height), isGliding) }
        }
    }

    /** Has every section set off from where it was before the scroll around them moved them all [by] this much ([SectionGlideCarry]). */
    fun carry(by: IntOffset) = glides.values.forEach { it.start(jump = -by) }
}

/**
 * The glide of one section: where it was last placed, and how far from there it is still drawn. A jump is added to
 * [offset] in the pass that finds it rather than when the coroutine that animates it gets to run, which is after that
 * frame has been placed, so the section would otherwise be drawn at its new place for a frame before being sent back.
 */
private class SectionGlide(private val scope: CoroutineScope, private val spec: AnimationSpec<IntOffset>) {

    var target: IntOffset? = null
    private val animatable = Animatable(IntOffset.Zero, IntOffset.VectorConverter)
    private var pendingJump = IntOffset.Zero
    private var job: Job? = null

    val offset get() = animatable.value + pendingJump

    fun start(jump: IntOffset) {
        pendingJump += jump
        job?.cancel()
        job = scope.launch {
            val velocity = animatable.velocity
            animatable.snapTo(animatable.value + pendingJump)
            pendingJump = IntOffset.Zero
            animatable.animateTo(targetValue = IntOffset.Zero, animationSpec = spec, initialVelocity = velocity)
        }
    }

    /** Takes the [place] it is laid out at now, starting a glide from the last one where [isGliding]. */
    fun follow(place: IntOffset, isGliding: Boolean) {
        val previous = target
        target = place
        if (isGliding && previous != null && previous != place) start(jump = previous - place)
    }

    fun stop() {
        job?.cancel()
    }
}
