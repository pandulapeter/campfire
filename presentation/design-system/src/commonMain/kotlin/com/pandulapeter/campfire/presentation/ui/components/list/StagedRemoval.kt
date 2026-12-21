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

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The stages of a removal from a lazy list: what leaves fades out where it stands with the rest held still, then
 * everything under it glides up together, and only then does what the removal brings in (the songs of the setlist opened
 * in place of a deleted one) fade in. A lazy list's own item animation runs all of them at once, which slides the cards
 * over the ones still fading out.
 */
@Stable
class StagedRemoval {
    private var leaving by mutableStateOf<Set<Any>>(emptySet())
    private var arriving by mutableStateOf<Set<Any>>(emptySet())

    /** Set where the list goes to another position with the removal, which nothing glides through. */
    private var isWholeListArriving by mutableStateOf(false)
    private val departingOpacity = Animatable(1f)
    private val arrivingOpacity = Animatable(1f)
    private var job: Job? = null

    /** Where the list goes with the removal ([indexAfterRemoval]), until it is there. Not state: read as a composition is applied. */
    private var keptIndex: Int? = null

    /** True from the start of a removal to its end, when the sticky headers glide too ([stickyItemAnimation]). */
    var isStaged by mutableStateOf(false)
        private set

    /** How opaque the item with [key] is drawn, read while drawing. */
    fun opacityOf(key: Any) = when {
        key in leaving -> departingOpacity.value
        isWholeListArriving || key in arriving -> arrivingOpacity.value
        else -> 1f
    }

    /**
     * What the list is to show for [content]: itself, or what was shown before it for as long as the items it no longer
     * has are fading out.
     *
     * @param listState Given for a grid with sticky headers, whose first visible item may leave together with the ones
     *   before it: the grid would fall back to that item's index, somewhere further down the list.
     * @param itemKeys The keys of the list's items, in its order.
     * @param isRemoval Whether the second list is the first with something taken out of it. Any other change is shown at once.
     */
    @Composable
    fun <T> shownFor(
        content: T,
        listState: LazyGridState? = null,
        itemKeys: (T) -> List<Any>,
        isRemoval: (from: T, to: T) -> Boolean,
    ): T {
        val coroutineScope = rememberCoroutineScope()
        val last = remember { LastShown(content) }
        var isHeld by remember(content) { mutableStateOf(last.content !== content && isRemoval(last.content, content)) }
        val shown = if (isHeld) last.content else content
        SideEffect {
            last.content = shown
            // Asked for as the shorter list is applied, so that the grid never measures the longer one at the new place.
            if (!isHeld) keptIndex?.let { listState?.requestScrollToItem(it) }
            if (!isHeld) keptIndex = null
        }
        LaunchedEffect(content) {
            if (isHeld) {
                job?.cancel()
                // Outlives this effect, so that a list arriving mid-glide does not cut the stages short.
                job = coroutineScope.launch {
                    run(from = itemKeys(shown), to = itemKeys(content), listState = listState, onFadedOut = { isHeld = false })
                }
            }
        }
        return shown
    }

    /**
     * [shownFor] for a list of rows that are edited where they stand: the rows staying are the latest ones while another
     * fades out, so that a field among them never shows, nor builds its next value from, what it held before the removal.
     */
    @Composable
    fun <T> shownRowsFor(rows: List<T>, key: (T) -> Any): List<T> =
        latestRows(shown = shownFor(content = rows, itemKeys = { list -> list.map(key) }, isRemoval = { from, to -> to.size < from.size }), latest = rows, key = key)

    private suspend fun run(from: List<Any>, to: List<Any>, listState: LazyGridState?, onFadedOut: () -> Unit) {
        try {
            val departures = departuresOf(from, to)
            // A second removal arriving while the first fades takes the fade on from where it is.
            if (departures.none { it in leaving }) departingOpacity.snapTo(1f)
            leaving = departures.toSet()
            isStaged = true
            departingOpacity.animateTo(0f, tween(FADE_MILLIS))
            arrivingOpacity.snapTo(0f)
            arriving = to.toSet() - from.toSet()
            val index = listState?.let { indexAfterRemoval(departures, firstKey = it.firstVisibleKey(), firstIndex = it.firstVisibleItemIndex) }
            keptIndex = index
            isWholeListArriving = index != null
            onFadedOut()
            if (index == null) delay(GLIDE_MILLIS)
            arrivingOpacity.animateTo(1f, tween(FADE_MILLIS))
            // The items that left are still drawn by the list's own fade, held invisible until it is done.
            delay(DEPARTURE_TAIL_MILLIS)
        } finally {
            if (job == currentCoroutineContext()[Job]) {
                leaving = emptySet()
                arriving = emptySet()
                isWholeListArriving = false
                isStaged = false
            }
        }
    }

    private fun LazyGridState.firstVisibleKey() = layoutInfo.visibleItemsInfo.firstOrNull { it.index == firstVisibleItemIndex }?.key

    /** Not state: written as a composition is applied, for the next one to compare with. */
    private class LastShown<T>(var content: T)
}

/** The removal under way in the list around, for the items to fade and glide by. */
val LocalStagedRemoval = compositionLocalOf { StagedRemoval() }

/**
 * Fades the item with [key] by the stages of [removal]. Always a layer, never one added as the fade starts: that puts it
 * inside the layer the list goes on drawing the leaving item from, which ends up drawing itself and overflows the stack.
 */
fun Modifier.fadingWithRemoval(key: Any, removal: StagedRemoval) = graphicsLayer { alpha = removal.opacityOf(key) }

/**
 * [pinnedItemAnimation] for the header at [headerIndex], which glides with the items around it while the list is
 * rearranged in stages ([isStaged]): standing still, or jumping, it would come apart from them. Never one scrolled past,
 * which a placement animation would leave displaced.
 */
@Composable
fun LazyGridItemScope.stickyItemAnimation(
    listState: LazyGridState,
    headerIndex: Int,
    isEnabled: Boolean,
    isStaged: Boolean,
    placementSpec: FiniteAnimationSpec<IntOffset> = ITEM_PLACEMENT_SPEC,
) = if (isStaged && headerIndex >= listState.firstVisibleItemIndex) {
    listItemAnimation(listState, isEnabled, placementSpec = placementSpec)
} else {
    pinnedItemAnimation(listState, isEnabled)
}

/** The items of [from] that are not in [to], in the list's order. */
internal fun departuresOf(from: List<Any>, to: List<Any>): List<Any> {
    val kept = to.toSet()
    return from.filterNot { it in kept }
}

/** The rows of [shown] as [latest] has them, those it no longer has as they were. */
internal fun <T> latestRows(shown: List<T>, latest: List<T>, key: (T) -> Any): List<T> {
    if (shown === latest) return latest
    val latestByKey = latest.associateBy(key)
    return shown.map { latestByKey[key(it)] ?: it }
}

/**
 * Where the list goes on from once [departures] have left, [firstKey] being its first visible item at [firstIndex]: the
 * place of the first of the items leaving before it. Null where the list keeps its place by itself.
 */
internal fun indexAfterRemoval(departures: List<Any>, firstKey: Any?, firstIndex: Int): Int? =
    departures.indexOf(firstKey).takeIf { it > 0 }?.let { (firstIndex - it).coerceAtLeast(0) }

/** How long the items take to fade out or in. */
private const val FADE_MILLIS = 100

/** Most of the items' glide into their new places ([listItemAnimation]'s placement spring), which ends slowly. */
private const val GLIDE_MILLIS = 220L

/** What is left of the list's own fade-out of the items that left, which runs on a spring of its own after the glide. */
private const val DEPARTURE_TAIL_MILLIS = 250L
