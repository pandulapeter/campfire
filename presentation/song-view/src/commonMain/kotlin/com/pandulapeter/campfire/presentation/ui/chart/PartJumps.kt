/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** A part of the Visual pane's song a head's note links to ([HeadNote]). */
@Immutable
internal sealed interface PartJump {

    /** The grid section at [section] among the lane's. */
    data class Grid(val section: Int) : PartJump

    /** The lyric part at [block] among the song's blocks. */
    data class Lyrics(val block: Int) : PartJump
}

/**
 * Takes the editor's Visual pane to a part a head's note names ([PartJump]): the page ([scroll]) moves as a pedal's step
 * does until the part's head stands at its top, or as near as the page goes, and the part then flashes a tint behind it
 * for a moment, so that the eye finds where it landed. Each part places itself ([jumpTarget]) as it is laid out, and is
 * measured only when a jump asks for it, so that a scroll recomposes and remeasures nothing.
 * The jump is the reader's own scroll to the page's backing follow ([VisualBackingFollow]), which it suspends.
 */
@Stable
internal class PartJumps(private val scroll: SectionDragScroll) {
    private val parts = mutableMapOf<PartJump, PlacedPart>()

    /**
     * Makes [placed] where a jump to [target] goes. [forget] takes it away only while it is still that one, so that a part
     * a move or a removal brings to the place keeps it, whichever of the two runs its effects first.
     */
    fun register(target: PartJump, placed: PlacedPart) {
        parts[target] = placed
    }

    fun forget(target: PartJump, placed: PlacedPart) {
        if (parts[target] === placed) parts.remove(target)
    }

    suspend fun jumpTo(target: PartJump) {
        val kind = if (target is PartJump.Grid) "grid" else "part"
        val coordinates = parts[target]?.coordinates?.takeIf { it.isAttached }
        if (coordinates == null) {
            println("Visual link not followed: $kind not on the page")
            return
        }
        println("Visual link followed: $kind")
        stepAndFlash(target, coordinates)
    }

    /**
     * Flashes the part [target] that an edit made on a sheet closed over it changed, so that the eye finds what changed:
     * where it stands while enough of it shows ([isPartInView]), the page held still; else taken to it first, as [jumpTo] does.
     */
    suspend fun flash(target: PartJump) {
        val placed = parts[target] ?: return
        val coordinates = placed.coordinates?.takeIf { it.isAttached } ?: return
        val top = coordinates.positionInWindow().y
        val viewport = scroll.viewport
        val isInView = isPartInView(
            top = top,
            bottom = top + coordinates.size.height,
            viewportTop = viewport.top,
            viewportBottom = viewport.bottom - scroll.bottomInset,
        )
        if (isInView) placed.flash() else stepAndFlash(target, coordinates)
    }

    private suspend fun stepAndFlash(target: PartJump, coordinates: LayoutCoordinates) {
        scroll.stepTo(coordinates.positionInWindow().y)
        settleAt(target)
        parts[target]?.flash()
    }

    /**
     * Brings the head of the part [target] to the viewport's top over the frames after a step to it: a part far away stood
     * as a placeholder of a guessed height, and the parts composed on the way in, below the viewport, moved it as they were
     * measured. Done once the head is there, or the page has stopped going any further for [SETTLING_STILL_FRAMES].
     */
    private suspend fun settleAt(target: PartJump) {
        var stillFrames = 0
        repeat(SETTLING_FRAMES) {
            withFrameNanos { }
            val distance = (topOf(target) ?: return) - scroll.viewport.top
            if (abs(distance) < 1f) return
            stillFrames = if (scroll.scrollBy(distance) == 0f) stillFrames + 1 else 0
            if (stillFrames >= SETTLING_STILL_FRAMES) return
        }
    }

    /**
     * [jumpTo] the part [target] once it has been laid out, for a page opening on it, which lays its parts out over its
     * first frames; nothing where it is not there after [OPENING_FRAMES] of them.
     */
    suspend fun jumpOnceShown(target: PartJump) {
        repeat(OPENING_FRAMES) {
            if (topOf(target) != null) return jumpTo(target)
            withFrameNanos { }
        }
    }

    /** The part whose top is the last at or above the page's viewport's, null where every part laid out is below it. */
    fun partAtTop(): PartJump? {
        val viewportTop = scroll.viewport.top
        return parts.keys.mapNotNull { target -> topOf(target)?.let { target to it } }
            .filter { (_, top) -> top <= viewportTop + TOP_TOLERANCE }
            .maxByOrNull { (_, top) -> top }
            ?.first
    }

    /** Where the top of the part [target] stands in the window, null where it is not on the page. */
    fun topOf(target: PartJump): Float? = parts[target]?.coordinates?.takeIf { it.isAttached }?.positionInWindow()?.y

    /**
     * Keeps the part [target] at [top] in the window while what an edit wrote above it comes in (a grid fading and growing
     * in over [HOLD_MILLIS]), the page moved by as much as the part would move, each frame: the reader is looking at the
     * part they acted on, never at what pushed it down.
     */
    suspend fun holdStill(target: PartJump, top: Float) {
        val start = withFrameNanos { it }
        var now = start
        while (now - start < HOLD_MILLIS * NANOS_PER_MILLI) {
            topOf(target)?.let { moved -> if (abs(moved - top) >= 1f) scroll.scrollBy(moved - top) }
            now = withFrameNanos { it }
        }
    }
}

/**
 * Whether a part from [top] to [bottom] shows enough of itself for a flash to be seen on what an edit changed: all of it,
 * or, for one that runs off the bottom, its head in the viewport's upper half. A head alone at the bottom edge would
 * flash with every one of its bars out of sight.
 */
internal fun isPartInView(top: Float, bottom: Float, viewportTop: Float, viewportBottom: Float) =
    top >= viewportTop && (bottom <= viewportBottom || top < (viewportTop + viewportBottom) / 2)

/**
 * The [PartJumps] of the Visual pane's song, provided by `VisualSongHost`, and of the Backing screen's chart, whose sections
 * flash after a section's sheet changed them ([PartJumps.flash]) and whose notes link nowhere; none elsewhere.
 */
internal val LocalPartJumps = staticCompositionLocalOf<PartJumps?> { null }

/**
 * Where the pane's [PartJumps] take the page for the [target]: this part's top. The part's arrival flash is drawn
 * behind it, a little wider than the part so that its text does not touch the tint's edge, read only while drawing.
 */
@Composable
internal fun Modifier.jumpTarget(target: PartJump): Modifier {
    val jumps = LocalPartJumps.current ?: return this
    val placed = remember { PlacedPart() }
    DisposableEffect(jumps, target, placed) {
        jumps.register(target, placed)
        onDispose { jumps.forget(target, placed) }
    }
    val motion = MaterialTheme.motionScheme
    val fadeIn = motion.fastEffectsSpec<Float>()
    val fadeOut = motion.slowEffectsSpec<Float>()
    SideEffect {
        placed.fadeIn = fadeIn
        placed.fadeOut = fadeOut
    }
    val tint = MaterialTheme.colorScheme.primary
    return onPlaced { placed.coordinates = it }.drawBehind {
        val strength = placed.flash.value
        if (strength > 0f) {
            val outsetX = FLASH_OUTSET_HORIZONTAL.toPx()
            val outsetY = FLASH_OUTSET_VERTICAL.toPx()
            drawRoundRect(
                color = tint,
                topLeft = Offset(-outsetX, -outsetY),
                size = Size(size.width + outsetX * 2, size.height + outsetY * 2),
                cornerRadius = CornerRadius(FLASH_CORNER_RADIUS.toPx()),
                alpha = strength * FLASH_ALPHA,
            )
        }
    }
}

/** Where a part a jump may go to was last laid out, and its arrival flash; read only by a jump and its drawing. */
internal class PlacedPart {
    var coordinates: LayoutCoordinates? = null

    /** How strongly the arrival flash shows, from none (0) to its full tint (1). */
    val flash = Animatable(0f)
    var fadeIn: AnimationSpec<Float> = snap()
    var fadeOut: AnimationSpec<Float> = snap()

    /**
     * Fades the tint in, holds it, and fades it out: about 700 ms with the motion scheme's effects springs. A jump cut short
     * (its note leaving the page) takes the tint away at once, so that it is never left standing.
     */
    suspend fun flash() {
        try {
            flash.animateTo(1f, fadeIn)
            delay(FLASH_HOLD_MILLIS)
            flash.animateTo(0f, fadeOut)
        } finally {
            if (flash.value > 0f && !flash.isRunning) withContext(NonCancellable) { flash.snapTo(0f) }
        }
    }
}

private const val FLASH_HOLD_MILLIS = 250L

/** How far below the viewport's top a part's top may stand and still be the part at the top, its jump's rounding. */
private const val TOP_TOLERANCE = 1f
private const val OPENING_FRAMES = 30
private const val SETTLING_FRAMES = 60
private const val SETTLING_STILL_FRAMES = 2
private const val HOLD_MILLIS = 700L
private const val NANOS_PER_MILLI = 1_000_000L
private const val FLASH_ALPHA = 0.16f
private val FLASH_OUTSET_HORIZONTAL = 8.dp
private val FLASH_OUTSET_VERTICAL = 4.dp
private val FLASH_CORNER_RADIUS = 12.dp
