/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.list

import com.pandulapeter.campfire.presentation.ui.components.EDGE_FADE_SIZE
import com.pandulapeter.campfire.presentation.ui.components.appBar.LIST_APP_BAR_HEIGHT
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import com.pandulapeter.campfire.presentation.ui.components.OverscrollPull
import com.pandulapeter.campfire.presentation.ui.components.BounceOverscrollEffect
import com.pandulapeter.campfire.presentation.ui.components.rememberContentOverscrollEffect

/**
 * The fade the two list screens' cards go out in towards the top of the list, where the pinned section header and the
 * app bar's buttons float over them with nothing behind them: the cards are gone entirely under the header's row, so
 * its text is read against the screen's background whatever is scrolled under it, and fade back in below the row.
 *
 * It is drawn by each card rather than over the list, because the sticky headers are items of the same list and an
 * overlay would fade them out with the cards. Each card paints the part of the gradient it overlaps over itself in the
 * screen's background, which is what stands behind every card of the list, from where it is laid out relative to the
 * top of the list ([listTopFadeViewport]): the same picture as masking the card away, without the offscreen layer a
 * mask would take on every card under the fade. It is as strong as the list is scrolled, up to the height it fades
 * over, so a list resting at its top shows its first cards whole - they start right under the first header's row, where the fade
 * would otherwise begin - and the fade comes in as the list is moved rather than all at once. It is at full strength
 * before a card has come up far enough to reach the header's text.
 *
 * A card under the gradient takes no presses there either (see [fadingUnderListTop]): what is faded out is not what a
 * tap near the header or the buttons is meant for, and a card that can barely be seen should not open on a slip of
 * the finger aimed at a pill.
 *
 * A list too short to scroll is still carried up under the header by the overscroll effect when it is pulled
 * ([overscrollPull], handed to the grid's `bounceScrollableContent`), so the fade follows that pull too: as strong as
 * the list has been pulled, and moved down the cards by as much, since the stretch carries the cards' own drawing up
 * with them.
 *
 * A list whose sections each start with a header of [sectionHeaderContentType] measures the fade from the start of the
 * section being read instead (see [sectionStart]), so a list brought to one of its headers - which is where a
 * tap on a header takes it - shows that section's first card whole, as it shows the first section's at the top.
 */
@Stable
class ListTopFade internal constructor(
    private val listState: LazyGridState,
    private val coveredHeight: () -> Float,
    val fadeHeightPx: Float,
    private val firstCardIndex: Int,
    private val sectionHeaderContentType: Any?,
    private val bounce: BounceOverscrollEffect?,
    platformOverscrollEffect: OverscrollEffect?,
) {

    /**
     * The list's grid's `overscrollEffect`: on iOS the app's own bounce, which the grid applies to drags past its ends
     * and `bounceScrollableContent` hands a list that fits its drags to, so that one offset says where the cards are
     * drawn whether the list scrolls or not; elsewhere the platform's own.
     */
    val overscrollEffect: OverscrollEffect? = bounce ?: platformOverscrollEffect

    val overscrollPull = OverscrollPull(listBounce = bounce)

    /**
     * How far the cards are drawn above where they are laid out. Under Android's stretch only a list that cannot scroll
     * is followed, and a pull left over by a list that has grown scrollable meanwhile, whose release was cut short with
     * it, counts for nothing; iOS's bounce says where it carries the list either way.
     */
    val pullPx: Float
        get() = if (bounce == null && (listState.canScrollBackward || listState.canScrollForward)) 0f else overscrollPull.towardsStart

    /**
     * How far the sticky item at [index], laid out [laidOutTop] below the top of the list, is placed down to stay where
     * it is ([heldAtTopWhilePulled]): as far as iOS's bounce carries the list up past its end, while the item is in the
     * pinned row ([isInPinnedRow]); nothing otherwise. Android's stretch distorts the content rather than moving it, so
     * nothing is held there.
     */
    fun heldDistance(index: Int, laidOutTop: Float): Int {
        if (bounce == null) return 0
        val carried = overscrollPull.towardsStart
        return if (carried > 0f && isInPinnedRow(index, laidOutTop)) carried.toInt() else 0
    }

    /**
     * How much of a sticky item at [index] laid out [laidOutTop] below the top of the list is left while iOS's bounce
     * carries the list up: a header below the pinned row fades out as it comes up under it, as the cards do, since a
     * pull pushes no header out of its place the way a scroll does.
     */
    fun headerOpacity(index: Int, laidOutTop: Float): Float {
        val carried = if (bounce == null) 0f else overscrollPull.towardsStart
        if (carried == 0f || isInPinnedRow(index, laidOutTop)) return 1f
        return pulledHeaderOpacity(laidOutTop = laidOutTop, carried = carried, coveredHeightPx = coveredHeightPx, fadeHeightPx = fadeHeightPx)
    }

    /**
     * Whether the sticky item at [index] shows in the pinned row with the list at rest: the one the grid pins, and also
     * one laid out in the row, pushing it. The grid pins the header of the first item it lays out, and a card's last
     * pixels left in the top content padding count, so at a list's end the header resting in the row is often not the
     * one pinned: judged by index alone, it would fade out at once while the one pinned has already been pushed away.
     */
    private fun isInPinnedRow(index: Int, laidOutTop: Float) = index <= listState.firstVisibleItemIndex || laidOutTop < coveredHeightPx

    /** How far down from the top of the list the fade reaches. */
    val coveredHeightPx: Float
        get() = coveredHeight()

    val heightPx: Float
        get() = coveredHeightPx + fadeHeightPx

    /** The list ([listTopFadeViewport]), which the cards measure their places from. */
    internal var viewport: LayoutCoordinates? = null

    /**
     * Where [card] is laid out below the top of the list, however far a pull draws it moved: a card placed again while
     * the list is pulled (anything laying the list out anew) must not count the pull, which the fade already moves itself
     * down by ([pullPx]), or it vanishes under the fade at once. Under Android's stretch the list is measured inside the
     * effect, which moves nothing it places; iOS's bounce, which the grid applies inside the list, is taken back out.
     */
    internal fun topOf(card: LayoutCoordinates): Float {
        val list = viewport?.takeIf { it.isAttached } ?: return card.positionInWindow().y
        return list.localPositionOf(card, Offset.Zero).y - (bounce?.carried?.y ?: 0)
    }

    /** The fade of the frame being drawn, worked out once for the whole list rather than again by every card under it. */
    private val frame by derivedStateOf(structuralEqualityPolicy()) { frameStrength() }

    /**
     * How strong the fade is over a card whose top is [cardTop] below the top of the list, which grows with how far the
     * list has been scrolled from its top. Thinned out near the start of a section for the cards of that section only:
     * the end of the section before, above its header, is still under the row of the header pinned at the top, or in the
     * room above the start of the section the list rests at ([SECTION_START_ROOM]), and is never shown there.
     */
    fun strengthAt(cardTop: Float): Float {
        val frame = frame
        return if (cardTop < frame.sectionCardTop) frame.strength else frame.sectionStrength
    }

    private fun frameStrength(): FrameStrength {
        val strength = listTopFadeStrength(
            canScrollBackward = listState.canScrollBackward,
            firstVisibleItemIndex = listState.firstVisibleItemIndex,
            scrollOffset = listState.firstVisibleItemScrollOffset,
            firstCardIndex = firstCardIndex,
            coveredHeightPx = coveredHeightPx,
            fadeHeightPx = fadeHeightPx,
            overscrollPullPx = pullPx,
        )
        val unthinned = FrameStrength(strength = strength, sectionCardTop = Float.POSITIVE_INFINITY, sectionStrength = strength)
        if (sectionHeaderContentType == null || strength == 0f) return unthinned
        val layoutInfo = listState.layoutInfo
        val sectionStart = sectionStart(
            firstVisibleItemIndex = listState.firstVisibleItemIndex,
            scrollOffset = listState.firstVisibleItemScrollOffset,
            // A header collapsed to nothing, as the song list's are while its search is open, starts no section
            // anybody can see, and counting it would thin the fade out over every card that follows one.
            headerPositions = layoutInfo.visibleItemsInfo.mapNotNull { item ->
                if (item.contentType == sectionHeaderContentType && item.size.height > 0) item.index to item.offset.y else null
            },
        ) ?: return unthinned
        return FrameStrength(
            strength = strength,
            // Item offsets start below the content padding, and the cards' tops below the top of the list.
            sectionCardTop = (sectionStart.top + layoutInfo.beforeContentPadding).toFloat(),
            // A pull carries the section's cards up under its header's row as far as a scroll would, so it counts too:
            // without it the first section's cards would pass under the app bar's buttons unfaded.
            sectionStrength = minOf(strength, ((sectionStart.distance + pullPx) / fadeHeightPx).coerceIn(0f, 1f)),
        )
    }
}

/**
 * How much is left of a header laid out [laidOutTop] below the top of the list while a pull carries it up by [carried]:
 * gone as it reaches the pinned row, [coveredHeightPx] deep, over [fadeHeightPx] or over less where it rests nearer than
 * that, so that it starts whole; a header resting right under the row (about to push the pinned one) fades over the
 * first [fadeHeightPx] of the pull instead.
 */
internal fun pulledHeaderOpacity(laidOutTop: Float, carried: Float, coveredHeightPx: Float, fadeHeightPx: Float): Float {
    val room = (laidOutTop - coveredHeightPx).coerceAtLeast(0f)
    val span = if (room > 0f) minOf(room, fadeHeightPx) else fadeHeightPx
    return (1f - (carried - (room - span).coerceAtLeast(0f)) / span).coerceIn(0f, 1f)
}

/**
 * [ListTopFade.strengthAt] for one frame: [strength] over a card above [sectionCardTop], the top of the section being
 * read, and [sectionStrength] over the cards of that section.
 */
private data class FrameStrength(val strength: Float, val sectionCardTop: Float, val sectionStrength: Float)

/** The covered row recedes as the app bar takes its place; headerless lists fade directly below the bar. */
@Composable
fun rememberListTopFade(
    listState: LazyGridState,
    coveredHeightFraction: () -> Float = { 1f },
    firstCardIndex: Int = 0,
    sectionHeaderContentType: Any? = null,
): ListTopFade {
    val density = LocalDensity.current
    val overscrollEffect = rememberContentOverscrollEffect()
    return remember(listState, density, coveredHeightFraction, firstCardIndex, sectionHeaderContentType, overscrollEffect) {
        with(density) {
            ListTopFade(
                listState = listState,
                coveredHeight = { LIST_APP_BAR_HEIGHT.toPx() * coveredHeightFraction().coerceIn(0f, 1f) },
                fadeHeightPx = EDGE_FADE_SIZE.toPx(),
                firstCardIndex = firstCardIndex,
                sectionHeaderContentType = sectionHeaderContentType,
                bounce = overscrollEffect as? BounceOverscrollEffect,
                platformOverscrollEffect = overscrollEffect,
            )
        }
    }
}

/**
 * Measures distance from the real start, including an expanded header but excluding collapsed header slots, or, for a
 * list at its start, how far it has been pulled up past its end.
 */
internal fun listTopFadeStrength(
    canScrollBackward: Boolean,
    firstVisibleItemIndex: Int,
    scrollOffset: Int,
    firstCardIndex: Int,
    coveredHeightPx: Float,
    fadeHeightPx: Float,
    overscrollPullPx: Float = 0f,
): Float {
    if (!canScrollBackward) return (overscrollPullPx / fadeHeightPx).coerceIn(0f, 1f)
    if (firstVisibleItemIndex > firstCardIndex) return 1f
    val passedHeader = if (firstCardIndex > 0 && firstVisibleItemIndex == firstCardIndex) coveredHeightPx else 0f
    return ((passedHeader + scrollOffset) / fadeHeightPx).coerceIn(0f, 1f)
}

/**
 * How far the list is from the start of a section, in pixels: scrolled into the header at its top, or short of the
 * next header coming up from below - whichever is nearer, so the fade thins out as the next header reaches the top
 * and comes back as it is scrolled past, rather than dropping away in the frame that header becomes the first item.
 * Null where no section header is on screen but a pinned one, which is a section being read well past its start.
 *
 * @param headerPositions The index and the laid out top of every section header on screen, the pinned one included.
 */
internal fun sectionStart(
    firstVisibleItemIndex: Int,
    scrollOffset: Int,
    headerPositions: List<Pair<Int, Int>>,
): SectionStart? = headerPositions.mapNotNull { (index, top) ->
    when {
        // A pinned header is drawn at the top whatever its place, so only how far the list is scrolled into it counts.
        index == firstVisibleItemIndex -> SectionStart(distance = scrollOffset, top = top)
        index > firstVisibleItemIndex -> SectionStart(distance = top.coerceAtLeast(0), top = top)
        else -> null
    }
}.minByOrNull { it.distance }

/** How far the list is from the start of a section ([sectionStart]), and where that section's header is laid out. */
internal data class SectionStart(val distance: Int, val top: Int)

/**
 * Marks the list whose top [fade] is measured from. Goes after the list's `bounceScrollableContent`, inside its effect,
 * so that the cards' places are measured as laid out, never as a pull carries them ([ListTopFade.recordedTopOf]).
 */
fun Modifier.listTopFadeViewport(fade: ListTopFade) = onPlaced { fade.viewport = it }

/**
 * Fades a card of the list out as it passes under the top of it, and keeps presses there from reaching it.
 *
 * The fade is painted over the card in the screen's background rather than masked out of it, so [cardShape] inset by
 * [cardPadding] is what it covers: only the card, never the room around it in its cell, since cells overlap while cards
 * travel (a sort, the search's travel, a row dragged up a setlist) and background painted over a cell's padding would
 * cover the neighbour passing beneath it. An item with no surface of its own (a divider, a hint) passes no shape and
 * is painted over its own bounds.
 */
@Composable
fun Modifier.fadingUnderListTop(
    fade: ListTopFade,
    cardShape: Shape? = null,
    cardPadding: PaddingValues = NO_PADDING,
): Modifier {
    val position = remember { CardPosition() }
    // Read while drawing, so that a theme changing, whose colors move on every frame, redraws the fade without
    // composing the card again.
    val background by rememberUpdatedState(MaterialTheme.colorScheme.background)
    return this
        .onPlaced {
            position.exactTop = fade.topOf(it)
            position.top = minOf(position.exactTop, 2 * fade.heightPx)
        }
        .drawWithCache {
            // Keep the shader in viewport coordinates and move the canvas beneath it. Rebuilding the gradient
            // with the card's new offset allocated a brush and shader on every frame of a scroll.
            val color = background
            val paint = Brush.verticalGradient(
                colors = listOf(color, color.copy(alpha = 0f)),
                startY = fade.coveredHeightPx,
                endY = fade.heightPx,
            )
            val cardOutline = cardShape?.let { shape ->
                val left = cardPadding.calculateLeftPadding(layoutDirection).toPx()
                val top = cardPadding.calculateTopPadding().toPx()
                val cardSize = Size(
                    width = size.width - left - cardPadding.calculateRightPadding(layoutDirection).toPx(),
                    height = size.height - top - cardPadding.calculateBottomPadding().toPx(),
                )
                Path().apply {
                    addOutline(shape.createOutline(cardSize, layoutDirection, this@drawWithCache))
                    translate(Offset(left, top))
                }
            }
            onDrawWithContent {
                drawContent()
                // A pulled list draws its cards higher than they are laid out, so the gradient is drawn as much lower; a pull
                // can carry a card from anywhere in the list, so its exact place is taken, the clamped one read only for its
                // changes.
                val laidOutTop = maxOf(position.top, position.exactTop)
                val top = laidOutTop - fade.pullPx
                // The card's own position is read first, so that only a card under the fade reads the scroll offset at all.
                if (top < fade.heightPx) {
                    val strength = fade.strengthAt(laidOutTop)
                    if (strength > 0f) {
                        val drawFade = {
                            translate(top = -top) {
                                drawRect(
                                    brush = paint,
                                    topLeft = Offset(0f, top),
                                    size = size,
                                    alpha = strength,
                                )
                            }
                        }
                        if (cardOutline == null) drawFade() else clipPath(cardOutline) { drawFade() }
                    }
                }
            }
        }
        .pointerInput(fade) {
            awaitEachGesture {
                // Only the press is taken, before the card sees it, so that the card never starts one there - the
                // list's own scrolling does not ask whether the press was consumed, so a drag started there still
                // scrolls it.
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                // A card below the fade may hold twice the fade's own height as its top, which no press inside it adds
                // up to less than the fade's height, so the clamp leaves the answer as it would be with the real position.
                if (fade.strengthAt(position.top) > 0f && position.top + down.position.y < fade.heightPx) {
                    down.consume()
                }
            }
        }
}

/**
 * Where one card is relative to the top of its list, written as it is placed and read as it is drawn. It is no further
 * down than a pulled fade can reach, since below that the exact position makes no difference to how the card is drawn.
 */
private class CardPosition {

    var top by mutableFloatStateOf(0f)

    /**
     * The card's place unclamped, which a pull follows however far it carries the list; not observed, since a card
     * below the fade is drawn again by the pull itself, never by a scroll.
     */
    var exactTop = 0f
}

private val NO_PADDING = PaddingValues()
