/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.widget

import android.content.Context
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.pandulapeter.campfire.presentation.ui.widget.DEFAULT_RANDOM_PICKS_COUNT
import com.pandulapeter.campfire.presentation.ui.widget.RandomPicksContent
import com.pandulapeter.campfire.presentation.ui.widget.RandomPicksFilter
import com.pandulapeter.campfire.presentation.ui.widget.WidgetSnapshot
import com.pandulapeter.campfire.presentation.ui.widget.randomPicksContent
import kotlin.random.Random

/**
 * Songs drawn at random from the library, each opening its details screen, with a button that draws again. Every widget
 * keeps its own draw as a seed in its Glance state ([WidgetState.RANDOM_PICKS_SEED]), drawn again by the button
 * ([ShuffleAction]) and by the first drawing about an hour after the last draw, which the provider's hourly update brings.
 */
internal class RandomPicksWidget : GlanceAppWidget() {

    /**
     * The full layout, whose songs scroll, and the compact one for a widget too short for the header.
     */
    override val sizeMode = SizeMode.Responsive(
        setOf(RandomPicksWidgetMetrics.COMPACT_HEIGHT, RandomPicksWidgetMetrics.FULL_HEIGHT).mapTo(mutableSetOf()) { DpSize(MIN_WIDTH.dp, it.dp) },
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // Decided inside the update, since the system's update has two drawings under way at once (WidgetDrawing.kt), which
        // would otherwise both find the last draw old.
        val drawn = updateAppWidgetState(context, PreferencesGlanceStateDefinition, id) { it.withFreshRandomPicks(System.currentTimeMillis()) }
        WidgetSnapshotFile.load(context)
        WidgetSnapshotFile.snapshot.value?.let { snapshot -> WidgetCoverFiles.preload(context, snapshot.randomPicksCovers(drawn)) }
        WidgetLaunchEntry.load(context)
        // Kept out of the composition, which runs this content once for every size it draws.
        var firstState: Preferences? = null
        var isDrawnLatest = true
        provideContent {
            val snapshot = rememberWidgetSnapshot()
            // Glance reads the state before it calls provideGlance, so the draw made above is not in the first one it hands over.
            val current = currentState<Preferences>()
            val first = firstState ?: current.also { firstState = it }
            if (current != first) isDrawnLatest = false
            val state = if (isDrawnLatest) drawn else current
            WidgetTheme(theme = snapshot?.theme) {
                RandomPicksWidgetLayout(
                    snapshot = snapshot,
                    seed = state[WidgetState.RANDOM_PICKS_SEED] ?: 0L,
                    count = state.randomPicksCount,
                    filter = state.randomPicksFilter,
                )
            }
        }
    }

    private companion object {
        const val MIN_WIDTH = 100
    }
}

private val Preferences.randomPicksCount get() = this[WidgetState.RANDOM_PICKS_COUNT] ?: DEFAULT_RANDOM_PICKS_COUNT

private val Preferences.randomPicksFilter
    get() = RandomPicksFilter(
        tags = this[WidgetState.RANDOM_PICKS_TAGS].orEmpty(),
        languages = this[WidgetState.RANDOM_PICKS_LANGUAGES].orEmpty(),
    )

/** The covers of the songs a widget in [state] draws from this snapshot. */
private fun WidgetSnapshot.randomPicksCovers(state: Preferences): Set<String> {
    val content = randomPicksContent(count = state.randomPicksCount, seed = state[WidgetState.RANDOM_PICKS_SEED] ?: 0L, filter = state.randomPicksFilter)
    return (content as? RandomPicksContent.Picks)?.songs.orEmpty().mapNotNullTo(mutableSetOf()) { it.cover }
}

/** This state with new picks drawn at [now] where the last ones are about an hour old, else as it is. */
internal fun Preferences.withFreshRandomPicks(now: Long): Preferences {
    val drawnAt = this[WidgetState.RANDOM_PICKS_DRAWN_AT]
    return if (drawnAt != null && now - drawnAt in 0 until DRAW_LIFETIME) this else toMutablePreferences().apply { drawRandomPicks(now) }
}

/** Draws new picks for the widget whose state this is, at [now]. */
internal fun MutablePreferences.drawRandomPicks(now: Long) {
    this[WidgetState.RANDOM_PICKS_SEED] = Random.nextLong()
    this[WidgetState.RANDOM_PICKS_DRAWN_AT] = now
}

/**
 * Short of an hour: the hourly update is an alarm repeating an hour after the last one, not after the draw, which
 * comes a moment later, so a draw living a whole hour would be found a moment too young and kept for two.
 */
private const val DRAW_LIFETIME = 55 * 60 * 1000L
