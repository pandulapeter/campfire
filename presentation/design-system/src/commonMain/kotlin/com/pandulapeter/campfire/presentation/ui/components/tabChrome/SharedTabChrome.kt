/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components.tabChrome

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot

/**
 * One part of a top level screen that stays on screen while two tabs are swapped (see [TabChromeElement]), or nothing
 * outside a top level screen. While two tabs swap, both screens' copies of it are drawn over both screens
 * ([sharedTabChrome]), so the screens' fade through passes it by:
 *
 * - Where the other screen has the same part, the two are one surface at one rectangle ([travellingBounds]), which
 *   goes from the rectangle of the copy being left to that of the one being opened as the latter's presence does, on
 *   the theme's spatial spring without its bounce. Both copies work it out from the same two rectangles and the same
 *   progress, so they never part. Only the copy being left draws the container there, its color going from its own to the other
 *   part's on the same progress, so a filled New button turns into the tonal Preferences pill rather than one fading
 *   out under the other. What each copy holds rides the rectangle, clipped to it, and crosses with the other's
 *   ([matchedContentAlpha]), scaling as it does where the two hold different things ([matchedContentScale]), so a
 *   New button turning into a play button reads as its icon changing. The copy being left draws the container because it is already drawn over both screens on
 *   the swap's first frame, while the one being opened, attached on that frame, is drawn there only from the next.
 * - Where it has none (Settings; a list screen with its search open, a selection, or read only mode), the part only
 *   fades, on its screen's own curves, as the rest of its page does: several parts scaling in at once, each around its
 *   own middle, would pull the eye to as many places on one swap.
 *
 * The rectangles are the parts' own, as laid out, in the root's coordinates, which a tab swap moves neither screen in.
 * They are read while drawing, so nothing is composed or laid out again on the swap's frames.
 *
 * Neither happens outside a swap of two tabs: under a card being dealt or taken off, the part moves with its screen.
 */
@Stable
class SharedTabChrome(
    private val scope: TabChromeScope,
    private val element: TabChromeElement,
    private val presence: State<Float>,
    private val fade: State<Float>,
    private val screenAlpha: State<Float>,
    containerColor: Color,
    content: TabChromeContent?,
) {
    val tabChrome get() = scope.tabChrome

    /** The color of the part's own container, which the other screen's copy sets out from while the two are matched. */
    var containerColor by mutableStateOf(containerColor)

    /** What the part holds, see [rememberSharedTabChrome]. */
    var content by mutableStateOf(content)

    /** The part's own rectangle in its node's coordinates, see [rememberSharedTabChrome]. */
    var localBounds: ((LayoutCoordinates) -> Rect)? = null

    /** The node that the part's rectangle is measured in, written as it is placed. */
    var coordinates: LayoutCoordinates? = null

    /** Whether the tabs are being swapped right now, which is when the part is drawn over both screens. */
    val isSwapping get() = scope.isSwapping

    /**
     * The same part on the other screen of the swap, the one this shares its rectangle with, or null for none. It scans
     * every part and measures each, so a draw looks it up once and hands it to the members below that take it.
     */
    fun counterpart(): SharedTabChrome? {
        if (!isSwapping) {
            lastCounterpart = null
            return null
        }
        if (boundsInRoot() == null) return null
        val live = counterpartAmong(
            part = this,
            parts = scope.tabChrome.parts.filter { it.element == element && it.isSwapping && it.boundsInRoot() != null },
            isEntering = { it.isEntering },
        )
        if (live != null) lastCounterpart = live
        return counterpartOrFinished(
            live = live,
            last = lastCounterpart,
            isEntering = isEntering,
            isSwapping = { it.isSwapping },
        )
    }

    /**
     * The copy this was last matched with during the swap, kept so that the copy being opened goes on travelling from it
     * once its screen has finished leaving, see [counterpartOrFinished]. Written while drawing, so never snapshot state.
     */
    private var lastCounterpart: SharedTabChrome? = null

    /** The part's rectangle in the root's coordinates when it last had one, for [travellingBounds] once it is gone. */
    private var lastBoundsInRoot: Rect? = null

    /** Whether the part is drawn alone, fading with its screen, rather than sharing its rectangle with [counterpart]. */
    fun isAlone(counterpart: SharedTabChrome?) = isSwapping && counterpart == null

    /** Whether the screen holding the part is the one being opened. */
    val isEntering get() = scope.visibilityScope.transition.targetState == EnterExitState.Visible

    /**
     * How opaque the part is drawn while it is [isAlone], and what is drawn over it but belongs to its screen (see
     * [tabChromeForeground]) always: as opaque as its screen, which it is drawn outside of while the tabs swap.
     */
    val screenAlphaValue get() = screenAlpha.value

    /** Whether the part and [counterpart] hold the same thing (New on either list), which then never changes. */
    private fun isContentShared(counterpart: SharedTabChrome?) = counterpart?.content == content

    /**
     * How opaque what stands on the part is while it shares its rectangle with [counterpart]. Where both copies hold the same, the copy being
     * opened, drawn over the one being left, comes in whole during the first half of the crossfade, and the one being
     * left only goes during the second, so it never dims; where they differ, the two cross as [crossfadeAlpha] does.
     */
    fun matchedContentAlpha(counterpart: SharedTabChrome?) = if (isContentShared(counterpart)) (fade.value * 2f).coerceIn(0f, 1f) else crossfadeAlpha

    /**
     * How opaque what stands on the part but differs between the two copies even where the rest is the same (a search
     * field's hint and query, beside the search mark both share) is drawn within the part's own [matchedContentAlpha],
     * so that it crosses as [crossfadeAlpha] does while the rest never dims; whole while the part is not matched.
     */
    fun differingContentAlpha(counterpart: SharedTabChrome?): Float {
        if (counterpart == null) return 1f
        val drawn = matchedContentAlpha(counterpart)
        return if (drawn <= 0f) 0f else (crossfadeAlpha / drawn).coerceIn(0f, 1f)
    }

    /**
     * How large what stands on the part is drawn while it shares its rectangle with [counterpart], around the travelling rectangle's middle:
     * whole where both copies hold the same, and otherwise growing in on the copy being opened and shrinking away on
     * the one being left, on the spatial spring.
     */
    fun matchedContentScale(counterpart: SharedTabChrome?) = if (isContentShared(counterpart)) 1f else scaleOnPresence()

    /**
     * How opaque what rides the part is while it shares its rectangle and the two copies hold different things (an open field
     * and a closed pill's buttons, which [matchedContentAlpha] would show whole on top of each other halfway): a plain
     * crossfade, the one going as the other comes, on the effects spring, so it is done before the spatial one settles.
     */
    val crossfadeAlpha get() = fade.value.coerceIn(0f, 1f)

    /**
     * How opaque what rides the part is where it stands past the travelling rectangle (a button only this copy's pill
     * holds): coming in over the second half of the rectangle's travel to the part, so that it never shows ahead of the
     * pill reaching it, and going as [crossfadeAlpha] does, with what rides the rest of the part.
     */
    val pastTravellingAlpha
        get() = if (isEntering) {
            ((presence.value - PAST_TRAVELLING_FADE_IN_START) / (1f - PAST_TRAVELLING_FADE_IN_START)).coerceIn(0f, 1f)
        } else {
            minOf(crossfadeAlpha, presence.value.coerceIn(0f, 1f))
        }

    /** How large what scales in or out on the part is drawn: [TAB_CHROME_HIDDEN_SCALE] out of sight, whole once in. */
    private fun scaleOnPresence() = TAB_CHROME_HIDDEN_SCALE + (1f - TAB_CHROME_HIDDEN_SCALE) * presence.value

    /** The part's own rectangle in the root's coordinates, or null while it has none (not placed, or empty). */
    fun boundsInRoot(): Rect? {
        val node = coordinates?.takeIf { it.isAttached } ?: return null
        val bounds = localBounds?.invoke(node) ?: Rect(0f, 0f, node.size.width.toFloat(), node.size.height.toFloat())
        return bounds.takeUnless { it.isEmpty }?.translate(node.positionInRoot())?.also { lastBoundsInRoot = it }
    }

    /**
     * The rectangle the part and [counterpart] share on this frame, in the coordinates of the node the part is measured
     * in ([coordinates]), or null while it is not matched.
     */
    fun travellingBounds(counterpart: SharedTabChrome?): Rect? {
        val other = counterpart ?: return null
        val own = boundsInRoot() ?: return null
        val others = other.boundsInRoot() ?: other.lastBoundsInRoot ?: return null
        val node = coordinates ?: return null
        val travelling = if (isEntering) lerp(others, own, presence.value) else lerp(own, others, other.presence.value)
        return travelling.translate(-node.positionInRoot())
    }

    /**
     * The color the part's container is drawn in on this frame, or null for none: the copy being opened draws none while
     * the two are matched, and the copy being left heads for the other's color, see [SharedTabChrome]. Once the copy
     * being left is gone, the one being opened draws the container itself, on the same way to its own color.
     */
    fun currentContainerColor(counterpart: SharedTabChrome?): Color? {
        val other = counterpart ?: return containerColor
        return when {
            !isEntering -> lerp(containerColor, other.containerColor, other.presence.value.coerceIn(0f, 1f))
            other.isSwapping -> null
            else -> lerp(other.containerColor, containerColor, presence.value.coerceIn(0f, 1f))
        }
    }
}

/**
 * The [SharedTabChrome] of [element] on the top level screen this is composed in, or null outside one.
 *
 * @param containerColor The color the part's container is drawn in, which a matched part on the other screen turns
 *   into or sets out from.
 * @param content What the part holds, which crosses with a counterpart's as one where the two are the same, and
 *   scaling and fading where they differ; null for a part that holds the same on every tab it is on.
 * @param localBounds The part's rectangle in the coordinates of the node it is drawn by, read while drawing; the whole
 *   node when null. The search pill is a stretch of its bar, measured from its neighbors' placement, and has none (an
 *   empty one) on its first frame, so it shares nothing until it has.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun rememberSharedTabChrome(
    element: TabChromeElement,
    containerColor: Color,
    content: TabChromeContent? = null,
    localBounds: ((LayoutCoordinates) -> Rect)? = null,
): SharedTabChrome? {
    val scope = LocalTabChromeScope.current ?: return null
    val motionScheme = MaterialTheme.motionScheme
    val transition = scope.visibilityScope.transition
    // The theme's spatial spring without its bounce: past 1 the travelling rectangle would carry what rides it beyond
    // where the part lands, and the swap, ending before the spring settles, would snap it back.
    val presence = transition.animateSwap(scope) {
        when (val spec = motionScheme.defaultSpatialSpec<Float>()) {
            is SpringSpec -> spring(stiffness = spec.stiffness)
            else -> spec
        }
    }
    val fade = transition.animateSwap(scope) { motionScheme.defaultEffectsSpec() }
    val screenAlpha = transition.animateSwap(scope) {
        if (targetState == EnterExitState.Visible) tabFadeInSpec() else tabFadeOutSpec()
    }
    val chrome = remember(scope, element) {
        SharedTabChrome(
            scope = scope,
            element = element,
            presence = presence,
            fade = fade,
            screenAlpha = screenAlpha,
            containerColor = containerColor,
            content = content,
        )
    }
    SideEffect {
        chrome.containerColor = containerColor
        chrome.content = content
        chrome.localBounds = localBounds
    }
    DisposableEffect(chrome) {
        scope.tabChrome.parts.add(chrome)
        onDispose { scope.tabChrome.parts.remove(chrome) }
    }
    return chrome
}

/**
 * The color the node a part stands for draws its own container in: [containerColor] outside a top level screen, and
 * none on one, where [sharedTabChrome] draws the container instead, so that a tab swap can carry it over.
 */
fun SharedTabChrome?.drawnContainerColor(containerColor: Color) = if (this == null) containerColor else Color.Transparent

/**
 * How far the screen this transition shows is in, 0 to 1: on [fadeThroughSpec] while two tabs fade through, snapped outside
 * a swap of two tabs, so that a part animating there never keeps a card's transition running, and linear along a back
 * gesture, which seeks the transition: a spring would run ahead of the finger and the screens.
 */
@Composable
private fun Transition<EnterExitState>.animateSwap(
    scope: TabChromeScope,
    fadeThroughSpec: Transition.Segment<EnterExitState>.() -> FiniteAnimationSpec<Float>,
): State<Float> = animateFloat(
    transitionSpec = {
        when (scope.tabChrome.swap) {
            TabSwap.NONE -> snap()
            TabSwap.FADE_THROUGH -> fadeThroughSpec()
            TabSwap.CROSS_FADE -> predictiveBackSpec()
        }
    },
) { if (it == EnterExitState.Visible) 1f else 0f }

/**
 * How small what a matched part holds is as it scales out of the screen being left or into the one being opened, where the
 * two copies hold different things (see [SharedTabChrome.matchedContentScale]), and a detached action of the bar as it
 * fades out of it and back in (`areClosedSearchActionsDetached`), so the two leave alike.
 */
internal const val TAB_CHROME_HIDDEN_SCALE = 0.6f

/** How far the travelling rectangle has come before what stands past it starts fading in, see [SharedTabChrome.pastTravellingAlpha]. */
private const val PAST_TRAVELLING_FADE_IN_START = 0.5f

/**
 * Which of [parts] (the copies of one part being swapped, [part] among them) [part] shares its rectangle with: a copy
 * being opened with the first being left, and a copy being left with the one being opened only where that picks it in
 * turn. A third tab opened during a swap leaves two copies on their way out, which must neither match each other nor
 * both draw a container on the way to the one being opened; the one not picked goes alone.
 */
/**
 * The copy a part shares its rectangle with: the [live] match, or else, for the copy being opened, the one it was [last]
 * matched with once that has finished leaving. Switching tabs again mid-swap leaves the copies being left only a short way
 * to go, so they finish well before the screen being opened has faded in (it waits for the fade out first): drawn alone,
 * on that screen's fade, the part would vanish for a few frames.
 */
internal fun <T : Any> counterpartOrFinished(
    live: T?,
    last: T?,
    isEntering: Boolean,
    isSwapping: (T) -> Boolean,
): T? = live ?: last?.takeIf { isEntering && !isSwapping(it) }

internal fun <T : Any> counterpartAmong(part: T, parts: List<T>, isEntering: (T) -> Boolean): T? {
    val firstOpposite = parts.firstOrNull { it !== part && isEntering(it) != isEntering(part) } ?: return null
    return if (isEntering(part)) firstOpposite else firstOpposite.takeIf { parts.firstOrNull { !isEntering(it) } === part }
}
