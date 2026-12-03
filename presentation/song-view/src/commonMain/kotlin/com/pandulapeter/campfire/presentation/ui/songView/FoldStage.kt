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
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.pandulapeter.campfire.presentation.ui.songView.model.FoldedRuns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * A fold of [SongLyrics] narrated in steps rather than at once, the way a [SongChange] is: what is folded away fades out
 * where it stands first, and only then is the fold saved, so the page closes the gap it left with nothing on it moving
 * yet; an unfold is saved at once, the page opens the room for it, and what it brings fades in once that has mostly
 * happened (`fadingIn`). Leaving, moving, and arriving all at once lose track of which card went where.
 *
 * A fold that has faded out stays hidden until the saved folds name it ([forgetShown]), since the preferences come
 * back a few frames after the save, and the body would be drawn whole again in between.
 */
internal class FoldStage(private val scope: CoroutineScope) {

    /** The fold fading out, null where none is. */
    var leavingKey by mutableStateOf<String?>(null)
        private set

    /** The folds that have faded out and are on their way through the preferences. */
    var hiddenKeys by mutableStateOf(emptySet<String>())
        private set

    /** Whether [leavingKey] was toggled again before it had faded out, and is fading back in. */
    var isReturning by mutableStateOf(false)
        private set

    private val leavingAlpha = Animatable(1f)
    private var job: Job? = null
    private var pendingFold: (() -> Unit)? = null

    /** Whether what [key] folds is drawn hidden or fading out, so that its chevron already says folded. */
    fun isHiding(key: String) = key == leavingKey && !isReturning || key in hiddenKeys

    /** Whether what [key] folds is drawn at [alphaOf]: hidden, fading out, or fading back in. */
    fun isFading(key: String) = key == leavingKey || key in hiddenKeys

    /** How opaque what [key] folds is drawn, which is state: read it where it is drawn. */
    fun alphaOf(key: String) = when (key) {
        leavingKey -> leavingAlpha.value
        in hiddenKeys -> 0f
        else -> 1f
    }

    /**
     * Folds or unfolds [key], [isCollapsed] saying which one it is in the saved folds, by calling [onToggled] at once for
     * an unfold and once it has faded out on [spec] for a fold. A second toggle while it fades out keeps it unfolded,
     * fading it back in, folding another key folds the first at once, and unfolding another lets the first fade on.
     */
    fun toggle(key: String, isCollapsed: Boolean, spec: AnimationSpec<Float>, onToggled: () -> Unit) {
        when {
            key == leavingKey && pendingFold != null -> {
                job?.cancel()
                pendingFold = null
                isReturning = true
                job = scope.launch {
                    leavingAlpha.animateTo(1f, spec)
                    leavingKey = null
                    isReturning = false
                }
            }

            isCollapsed || key in hiddenKeys -> {
                hiddenKeys -= key
                onToggled()
            }

            else -> {
                job?.cancel()
                finishPendingFold()
                val startAlpha = if (key == leavingKey) leavingAlpha.value else 1f
                pendingFold = onToggled
                leavingKey = key
                isReturning = false
                job = scope.launch {
                    leavingAlpha.snapTo(startAlpha)
                    leavingAlpha.animateTo(0f, spec)
                    finishPendingFold()
                }
            }
        }
    }

    /** Stops hiding what the saved [folded] keys now fold away themselves. */
    fun forgetShown(folded: Set<String>) {
        if (hiddenKeys.any { it in folded }) hiddenKeys = hiddenKeys.filterTo(HashSet()) { it !in folded }
    }

    private fun finishPendingFold() {
        val fold = pendingFold ?: return
        pendingFold = null
        leavingKey?.let { hiddenKeys += it }
        leavingKey = null
        fold()
    }
}

/** Fades what [key] folds while its fold is on its way out, or back in ([FoldStage]). */
internal fun Modifier.foldingAway(foldedRuns: FoldedRuns?, key: String) =
    if (foldedRuns?.isFading(key) == true) graphicsLayer { alpha = foldedRuns.alphaOf(key) } else this

/**
 * The [FoldedRuns] of a song whose saved folds are [foldedSections], each toggle staged by a [FoldStage] on [scope] and
 * handed to [onFoldToggled] to be saved; null where nothing folds (no [onFoldToggled]).
 *
 * Remembered rather than built on every composition, since every section's content is handed it and compares it by
 * identity: it is rebuilt exactly when what it answers changes, and the sections skip on everything else.
 */
@Composable
internal fun rememberFoldedRuns(foldedSections: Set<String>, scope: CoroutineScope, onFoldToggled: ((key: String) -> Unit)?): FoldedRuns? {
    // Kept across a new song text rather than keyed on it, since a transposition or a tag put on rewrites the song and
    // must not make what was just unfolded fade in a second time.
    var toggledFolds by remember { mutableStateOf(emptySet<String>()) }
    val latestOnFoldToggled by rememberUpdatedState(onFoldToggled)
    val stage = remember(scope) { FoldStage(scope) }
    SideEffect { stage.forgetShown(foldedSections) }
    val leavingSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    return if (onFoldToggled == null) null else remember(foldedSections, toggledFolds, stage.leavingKey, stage.isReturning, stage.hiddenKeys, leavingSpec) {
        FoldedRuns(
            collapsed = foldedSections,
            toggled = toggledFolds,
            hiding = stage::isHiding,
            fading = stage::isFading,
            alpha = stage::alphaOf,
            onToggled = { key ->
                stage.toggle(key = key, isCollapsed = key in foldedSections, spec = leavingSpec) {
                    toggledFolds += key
                    latestOnFoldToggled?.invoke(key)
                }
            },
        )
    }
}
