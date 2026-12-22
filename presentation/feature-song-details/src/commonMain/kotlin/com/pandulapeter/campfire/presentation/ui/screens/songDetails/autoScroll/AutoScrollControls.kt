/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.autoScroll

import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.BACKING_STOP_ROOM
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.STEP_BUTTON_GAP
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.STEP_BUTTON_SIZE
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.SongFloatingButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalSlider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.ChordProDuration
import com.pandulapeter.campfire.presentation.localization.plainPluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_auto_scroll_lead_in
import com.pandulapeter.campfire.presentation.resources.song_details_auto_scroll_pause
import com.pandulapeter.campfire.presentation.resources.song_details_auto_scroll_play
import com.pandulapeter.campfire.presentation.resources.song_details_auto_scroll_speed
import com.pandulapeter.campfire.presentation.resources.song_details_auto_scroll_taken_by_backing
import com.pandulapeter.campfire.presentation.ui.components.FloatingControlVisibility
import com.pandulapeter.campfire.presentation.ui.metronome.PlayStopMark
import kotlin.math.ceil
import kotlin.time.Duration.Companion.seconds

/**
 * The controls of a song laid out in one column that scrolls by itself ([isVisible], never for a song that fits the
 * screen), in the column the song leaves the step buttons (`SongLyrics`' `stepButtonInset`), so that none of them covers
 * a line: the button that plays and stops it just above the next button, one cluster with it, disabled while there is
 * nothing left to play, so that reaching the end moves nothing, and only while
 * it plays, growing up out of that button, how long the song has left and above that the slider of its speed, faster
 * downwards, the way the song moves, topped while its lead-in holds it still by the seconds until it moves. Paused, nothing but the button is in the column: a countdown standing still and a
 * slider by the edge would only be read as a scrollbar.
 *
 * @param contentPadding Where the step buttons are: their top, their end, and their bottom.
 * @param hasBackingRoom Whether a backing's button has its room under the next button (`StepControls`), which lifts the
 * next button and these with it; its stop button lifts these alone while it has something to stop ([hasStopButton]).
 */
@Composable
internal fun BoxScope.AutoScrollControls(
    isVisible: Boolean,
    autoScrolling: SongAutoScrolling,
    contentPadding: PaddingValues,
    hasBackingRoom: Boolean,
    hasStopButton: Boolean,
) {
    val backingRoom by animateDpAsState((if (hasBackingRoom) STEP_BUTTON_SIZE + STEP_BUTTON_GAP else 0.dp) + if (hasStopButton) BACKING_STOP_ROOM else 0.dp)
    val scroller = autoScrolling.scroller
    // Worked out from the scroll on every frame, but only a new whole second recomposes what shows it: a drag, a fling,
    // a nudge, a fold, and the speed being dragged all move it, as playing does.
    val remainingSeconds = remember(scroller) {
        derivedStateOf { scroller?.remainingSeconds(autoScrolling.speed)?.let { ceil(it).toInt() } }
    }
    // Whole seconds rounded up, so that the last one shown is 1 and the lead-in's end, at 0, takes the countdown away.
    val leadInSeconds = remember(scroller) {
        derivedStateOf { scroller?.leadInRemainingSeconds(autoScrolling.speed)?.let { ceil(it).toInt() }?.takeIf { it > 0 } }
    }
    val isPlaying = isVisible && autoScrolling.isPlaying
    Column(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(
                top = contentPadding.calculateTopPadding() + STEP_BUTTON_SIZE + STEP_BUTTON_GAP,
                end = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
                bottom = contentPadding.calculateBottomPadding() + STEP_BUTTON_SIZE + STEP_BUTTON_GAP + backingRoom,
            )
            .width(STEP_BUTTON_SIZE)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(
            // Whatever room the buttons leave, up to the slider's own most, so that a short window still fits the button.
            modifier = Modifier.weight(1f, fill = false),
            visible = isPlaying,
            enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
        ) {
            Column(
                modifier = Modifier.padding(bottom = STEP_BUTTON_GAP),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LeadInCountdown(seconds = { leadInSeconds.value })
                SpeedLabel(speed = autoScrolling.speed)
                SpeedSlider(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = SPEED_SLIDER_MAX_HEIGHT)
                        .fillMaxHeight(),
                    speed = autoScrolling.speed,
                    onSpeedChange = autoScrolling::dragSpeed,
                    onSpeedChangeFinished = autoScrolling::writeDraggedSpeed,
                )
                Countdown(remainingSeconds = { remainingSeconds.value })
            }
        }
        PlayButton(
            isVisible = isVisible,
            isEnabled = !autoScrolling.isTakenByBacking && (isPlaying || scroller?.canPlay == true),
            isTakenByBacking = autoScrolling.isTakenByBacking,
            isPlaying = isPlaying && !autoScrolling.isStopPreviewed(),
            onClick = autoScrolling::togglePlaying,
        )
    }
}

/**
 * Plays and stops the song, coming and going and disabled as the step buttons are, in a place of its own size whether
 * it is there or not, so that neither its leaving nor its arriving moves the countdown and the slider above it.
 */
@Composable
private fun PlayButton(
    modifier: Modifier = Modifier,
    isVisible: Boolean,
    isEnabled: Boolean,
    isTakenByBacking: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
) = Box(
    modifier = modifier.size(STEP_BUTTON_SIZE),
) {
    PlayButtonContent(isVisible = isVisible, isEnabled = isEnabled, isTakenByBacking = isTakenByBacking, isPlaying = isPlaying, onClick = onClick)
}

/** The button of [PlayButton], disabled and saying why while a song's backing plays and follows the line itself ([isTakenByBacking]). */
@Composable
private fun PlayButtonContent(
    isVisible: Boolean,
    isEnabled: Boolean,
    isTakenByBacking: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
) = FloatingControlVisibility(
    isVisible = isVisible,
    shape = FloatingActionButtonDefaults.smallShape,
) {
    val description = stringResource(
        when {
            isTakenByBacking -> Res.string.song_details_auto_scroll_taken_by_backing
            isPlaying -> Res.string.song_details_auto_scroll_pause
            else -> Res.string.song_details_auto_scroll_play
        },
    )
    // Filled as the metronome's play button is, so that it reads as something that plays rather than as one more step.
    val colors = IconButtonDefaults.filledIconButtonColors()
    CampfireTooltip(label = description, shortcut = KeyShortcut.PLAY) {
        SongFloatingButton(
            modifier = Modifier.semantics { contentDescription = description },
            isEnabled = isEnabled,
            onClick = onClick,
            containerColor = colors.containerColor,
            contentColor = colors.contentColor,
        ) {
            // The triangle points down, the way playing moves the song, which also tells the button apart from the
            // metronome's, the same mark pointing the way it reads.
            PlayStopMark(
                modifier = Modifier.graphicsLayer { rotationZ = PLAY_MARK_ROTATION },
                isPlaying = isPlaying,
                size = PLAY_MARK_SIZE,
            )
        }
    }
}

/** The slider's speed as a share of the song's own pace, which says what the slider sets and which way is faster. */
@Composable
private fun SpeedLabel(speed: Int) = Text(
    // The slider under it is what a screen reader reads.
    modifier = Modifier.clearAndSetSemantics {},
    text = "$speed%",
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
    maxLines = 1,
)

/** How long the song has left to play, read here alone, so that a new second recomposes nothing else. */
@Composable
private fun Countdown(remainingSeconds: () -> Int?) = Text(
    text = remainingSeconds()?.let { ChordProDuration.format(it.seconds) }.orEmpty(),
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
    maxLines = 1,
)

/**
 * How long the lead-in still holds the song still, over the slider, only while it does: it grows in as playing starts
 * from the song's top and leaves as the song starts moving, or as anything else ends the lead-in. The last second shown
 * stays while it leaves, so it never reads 0.
 */
@Composable
private fun LeadInCountdown(seconds: () -> Int?) {
    val current = seconds()
    var shown by remember { mutableIntStateOf(current ?: 0) }
    if (current != null) shown = current
    AnimatedVisibility(
        visible = current != null,
        enter = expandVertically(expandFrom = Alignment.Bottom) + fadeIn(),
        exit = shrinkVertically(shrinkTowards = Alignment.Bottom) + fadeOut(),
    ) {
        val description = plainPluralTextResource(Res.plurals.song_details_auto_scroll_lead_in, shown, shown.toString())
        Text(
            modifier = Modifier
                .padding(bottom = STEP_BUTTON_GAP)
                .clearAndSetSemantics { contentDescription = description },
            text = shown.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/**
 * The speed on a slider standing upright, faster downwards, on the logarithmic scale of [autoScrollSpeedAt]. It follows
 * [speed] whenever that changes while it is not being dragged: another song's, or the stored one arriving. Both halves
 * of its track look the same, with no stop indicator at the end: a speed has no amount to fill up to, and its middle, the
 * song's own pace, is no less than either end.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SpeedSlider(
    modifier: Modifier = Modifier,
    speed: Int,
    onSpeedChange: (Int) -> Unit,
    onSpeedChangeFinished: () -> Unit,
) {
    val latestOnSpeedChange by rememberUpdatedState(onSpeedChange)
    val latestOnSpeedChangeFinished by rememberUpdatedState(onSpeedChangeFinished)
    val state = remember { SliderState(value = autoScrollSpeedFraction(speed)) }
    LaunchedEffect(speed) {
        if (!state.isDragging && autoScrollSpeedAt(state.value) != speed) state.value = autoScrollSpeedFraction(speed)
    }
    val speedDescription = stringResource(Res.string.song_details_auto_scroll_speed)
    val trackColor = MaterialTheme.colorScheme.secondaryContainer
    val colors = SliderDefaults.colors(
        activeTrackColor = trackColor,
        inactiveTrackColor = trackColor,
    )
    VerticalSlider(
        modifier = modifier.semantics { contentDescription = speedDescription },
        state = state,
        onValueChange = { fraction ->
            state.value = fraction
            latestOnSpeedChange(autoScrollSpeedAt(fraction))
        },
        onValueChangeFinished = { latestOnSpeedChangeFinished() },
        colors = colors,
        track = { sliderState ->
            SliderDefaults.Track(
                sliderState = sliderState,
                colors = colors,
                drawStopIndicator = null,
            )
        },
    )
}

private val PLAY_MARK_SIZE = 20.dp

private const val PLAY_MARK_ROTATION = 90f

/** A slider any taller only spreads the same speeds further apart. */
private val SPEED_SLIDER_MAX_HEIGHT = 280.dp
