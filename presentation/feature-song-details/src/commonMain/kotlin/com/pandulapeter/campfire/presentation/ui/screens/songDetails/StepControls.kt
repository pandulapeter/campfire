/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import com.pandulapeter.campfire.presentation.resources.song_details_back_to_top
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_move_down
import com.pandulapeter.campfire.presentation.resources.ic_move_up
import com.pandulapeter.campfire.presentation.resources.song_details_next_page
import com.pandulapeter.campfire.presentation.resources.song_details_next_section
import com.pandulapeter.campfire.presentation.resources.song_details_next_song
import com.pandulapeter.campfire.presentation.resources.song_details_previous_page
import com.pandulapeter.campfire.presentation.resources.song_details_previous_section
import com.pandulapeter.campfire.presentation.resources.song_details_previous_song
import com.pandulapeter.campfire.presentation.resources.song_details_scroll_down
import com.pandulapeter.campfire.presentation.resources.song_details_scroll_up
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.components.FloatingControlVisibility
import com.pandulapeter.campfire.presentation.ui.platform.LocalWindowPhase
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.SongStepper
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.StepProgressIndicator
import org.jetbrains.compose.resources.painterResource

/**
 * The two buttons that step through the song being read: between its rows where it is read across the columns and
 * scrolls, however few of them there are, and between its sections everywhere else, paging through a row or a section
 * taller than the screen on the way (`SongStepper.isPagingBack` and `isPagingForward`, which only change what they are
 * called). Both are there wherever the song scrolls ([isSongScrollable]), each disabled while there is nothing of it
 * left to step to in its direction, so that reaching an end moves nothing; a song that fits the screen goes without them.
 * In a setlist they go on to the song beside this one where there is nothing left in their direction ([hasPreviousSong],
 * [hasNextSong]), and turn to point the way the pager goes to say so; at the ends of the setlist they are disabled, or
 * gone for a song that fits. There
 * is one pair for the whole pager, answering whichever song is current, rather than one on every page sliding past with
 * it. The dots of the [stepper]'s stops take the room between them whether or not the buttons are there, so that neither
 * arriving nor leaving moves them.
 *
 * They are drawn over the song, which leaves them their room wherever it has to be scrolled, so neither ever covers a
 * line of it: the end edge of the screen, the previous one at its top and the next one at its bottom (`SongLyrics`'
 * `stepButtonInset`), or where songs are turned a column at a time ([isRow]), a row along the bottom, above the setlist's
 * pager bar, the previous one at its start and the next one at its end (the song details page's bottom padding). The
 * row is there for every song so turned, a strip or not, so paging through a setlist never moves them; it is laid out
 * in the direction a strip reads, and a strip's arrows point the way it moves.
 *
 * A long press on the previous one goes back to the top of the song ([onBackToTop]) wherever there is song above to go
 * back to, as the Home key does; it shows no tooltip there.
 *
 * A song that scrolls by itself ([isNudging]) keeps the buttons, which nudge it there and still go on to the songs beside
 * it, but not the dots, whose room the controls of the scroll take (`AutoScrollControls`).
 *
 * Where the song has a backing, its [backingButton] is their very last control, in the bottom end corner: in the column
 * under the next button, in the row after the button at the screen's end. Its room ([hasBackingRoom]) is kept beside the
 * songs of a setlist with no backing too where another one has it, so that the press that steps on to a song never leaves
 * its play under the finger, where one press too many would start it. Its [stopButton]'s room opens while it has something
 * to stop ([hasStopButton]) on the other side of the step button beside it, for the same reason: the step buttons stay
 * where they are as a backing starts and stops, the dots and the controls of a song scrolling by itself giving way. A song
 * that needs no step button there has the stop beside the play instead, sliding away as that button arrives
 * ([rememberRoomBeforeStop]).
 */
@Composable
internal fun BoxScope.StepControls(
    isNudging: Boolean,
    isRow: Boolean,
    stepper: SongStepper?,
    isSongScrollable: Boolean,
    canStepBackInSong: Boolean,
    canStepForwardInSong: Boolean,
    hasPreviousSong: Boolean,
    hasNextSong: Boolean,
    contentPadding: PaddingValues,
    onStepBack: () -> Unit,
    onStepForward: () -> Unit,
    onBackToTop: () -> Unit,
    hasBackingRoom: Boolean,
    backingButton: @Composable () -> Unit,
    hasStopButton: Boolean,
    stopButton: @Composable () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    val backingRoom by animateDpAsState(if (hasBackingRoom) BACKING_BUTTON_ROOM else 0.dp)
    val stopRoom by key(LocalWindowPhase.current == WindowPhase.LANDING) { animateDpAsState(if (hasStopButton) BACKING_STOP_ROOM else 0.dp) }
    val isSteppedByRow = stepper?.isSteppedByRow == true
    // A quarter turn one way makes the arrow pointing down point to where the next song is, and the arrow pointing up to
    // where the previous one is, whichever way the layout reads.
    val pagingRotation = if (layoutDirection == LayoutDirection.Ltr) -90f else 90f
    // A strip turned a column at a time moves sideways, so its arrows point the way it reads: right for the next column of
    // a song read from the left, left for one read from the right.
    val stepRotation = when {
        stepper?.isAcross != true -> 0f
        stepper.readsLeftwards -> 90f
        else -> -90f
    }
    val back = StepButtonLook(
        isVisible = isSongScrollable || hasPreviousSong,
        isEnabled = canStepBackInSong || hasPreviousSong,
        rotation = if (canStepBackInSong || !hasPreviousSong) stepRotation else pagingRotation,
        description = stringResource(
            when {
                !canStepBackInSong && hasPreviousSong -> Res.string.song_details_previous_song
                isNudging || stepper?.isPagingBack == true -> Res.string.song_details_scroll_up
                isSteppedByRow -> Res.string.song_details_previous_page
                else -> Res.string.song_details_previous_section
            },
        ),
        shortcut = if (stepper?.isAcross != true) KeyShortcut.SONG_UP else songArrowShortcut(-1, stepper.readsLeftwards),
        onClick = onStepBack,
        onLongPress = onBackToTop.takeIf { canStepBackInSong },
    )
    val forward = StepButtonLook(
        isVisible = isSongScrollable || hasNextSong,
        isEnabled = canStepForwardInSong || hasNextSong,
        rotation = if (canStepForwardInSong || !hasNextSong) stepRotation else pagingRotation,
        description = stringResource(
            when {
                !canStepForwardInSong && hasNextSong -> Res.string.song_details_next_song
                isNudging || stepper?.isPagingForward == true -> Res.string.song_details_scroll_down
                isSteppedByRow -> Res.string.song_details_next_page
                else -> Res.string.song_details_next_section
            },
        ),
        shortcut = if (stepper?.isAcross != true) KeyShortcut.SONG_DOWN else songArrowShortcut(1, stepper.readsLeftwards),
        onClick = onStepForward,
    )
    if (isRow) {
        val rowDirection = when {
            stepper?.isAcross != true -> layoutDirection
            stepper.readsLeftwards -> LayoutDirection.Rtl
            else -> LayoutDirection.Ltr
        }
        StepRow(
            stepper = stepper,
            back = back,
            forward = forward,
            contentPadding = contentPadding,
            rowDirection = rowDirection,
            backing = BackingRooms(backingRoom, backingButton, hasStopButton, stopRoom, stopButton),
        )
    } else {
        StepColumn(
            stepper = stepper?.takeUnless { isNudging },
            back = back,
            forward = forward,
            contentPadding = contentPadding,
            backing = BackingRooms(backingRoom, backingButton, hasStopButton, stopRoom, stopButton),
        )
    }
}

/** The backing's buttons at the end of [StepControls], each with the room it takes as it comes and goes. */
private class BackingRooms(
    val backingRoom: Dp,
    val backingButton: @Composable () -> Unit,
    val hasStopButton: Boolean,
    val stopRoom: Dp,
    val stopButton: @Composable () -> Unit,
) {
    val room get() = backingRoom + stopRoom
}

/**
 * The room between the backing's play and its stop: the step button's that stands there, none where that button is gone
 * ([isStepButtonVisible]), so that the two are side by side. It opens and closes in step with that button's own arrival
 * and leaving, but only while the stop is there ([hasStopButton]): one arriving comes where it belongs, and one leaving
 * stays where it was, never sliding under the finger that has just stepped on to another song.
 */
@Composable
private fun rememberRoomBeforeStop(hasStopButton: Boolean, isStepButtonVisible: Boolean): State<Dp> {
    val target = if (isStepButtonVisible) STEP_BUTTON_ROOM else 0.dp
    val room = remember { Animatable(target, Dp.VectorConverter) }
    var isStopPlaced by remember { mutableStateOf(false) }
    LaunchedEffect(hasStopButton, target) {
        val wasStopPlaced = isStopPlaced
        isStopPlaced = hasStopButton
        when {
            !hasStopButton -> Unit
            wasStopPlaced -> room.animateTo(target, spring(stiffness = Spring.StiffnessMediumLow))
            else -> room.snapTo(target)
        }
    }
    return room.asState()
}

/**
 * Where [StepControls] are, and the controls of a song scrolling by itself, within pages padded by [pageContentPadding]:
 * the top button starts where the song's first row does, as the bottom one ends as far above the bottom edge as the end
 * ones are from the end of the screen, and a row of them is as far in from both sides.
 */
internal fun stepControlsPadding(pageContentPadding: PaddingValues, layoutDirection: LayoutDirection) = PaddingValues(
    start = pageContentPadding.calculateStartPadding(layoutDirection) + PAGE_HORIZONTAL_PADDING,
    top = pageContentPadding.calculateTopPadding() + PAGE_TOP_PADDING,
    end = pageContentPadding.calculateEndPadding(layoutDirection) + PAGE_HORIZONTAL_PADDING,
    bottom = pageContentPadding.calculateBottomPadding() + STEP_BUTTON_EDGE_MARGIN,
)

/** What one of [StepControls]' buttons shows and does, and its long press, where it has one. */
private class StepButtonLook(
    val isVisible: Boolean,
    val isEnabled: Boolean,
    val rotation: Float,
    val description: String,
    val shortcut: KeyShortcut,
    val onClick: () -> Unit,
    val onLongPress: (() -> Unit)? = null,
)

@Composable
private fun BoxScope.StepColumn(
    stepper: SongStepper?,
    back: StepButtonLook,
    forward: StepButtonLook,
    contentPadding: PaddingValues,
    backing: BackingRooms,
) {
    val layoutDirection = LocalLayoutDirection.current
    StepProgressIndicator(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(
                top = contentPadding.calculateTopPadding() + STEP_BUTTON_SIZE + STEP_BUTTON_GAP,
                end = contentPadding.calculateEndPadding(layoutDirection),
                bottom = contentPadding.calculateBottomPadding() + STEP_BUTTON_SIZE + STEP_BUTTON_GAP + backing.room,
            )
            .width(STEP_BUTTON_SIZE)
            .fillMaxHeight(),
        stepper = stepper,
    )
    val nextRoom by rememberRoomBeforeStop(backing.hasStopButton, isStepButtonVisible = forward.isVisible)
    // Centred over the next button, narrower than the column; before the backing's button, which is read as the last.
    Box(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(bottom = contentPadding.calculateBottomPadding() + backing.backingRoom + nextRoom, end = contentPadding.calculateEndPadding(layoutDirection))
            .width(STEP_BUTTON_SIZE),
        contentAlignment = Alignment.BottomCenter,
    ) { backing.stopButton() }
    Box(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(bottom = contentPadding.calculateBottomPadding(), end = contentPadding.calculateEndPadding(layoutDirection)),
    ) { backing.backingButton() }
    StepButton(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = contentPadding.calculateTopPadding(), end = contentPadding.calculateEndPadding(layoutDirection)),
        look = back,
        icon = painterResource(Res.drawable.ic_move_up),
    )
    StepButton(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(bottom = contentPadding.calculateBottomPadding() + backing.backingRoom, end = contentPadding.calculateEndPadding(layoutDirection)),
        look = forward,
        icon = painterResource(Res.drawable.ic_move_down),
    )
}

/** [StepControls] as a row along the bottom, laid out in [rowDirection], the previous button first. */
@Composable
private fun BoxScope.StepRow(
    stepper: SongStepper?,
    back: StepButtonLook,
    forward: StepButtonLook,
    contentPadding: PaddingValues,
    rowDirection: LayoutDirection,
    backing: BackingRooms,
) {
    val layoutDirection = LocalLayoutDirection.current
    // The screen's end is the row's end where the row reads as the screen does, else its start.
    val isBackingLast = rowDirection == layoutDirection
    val roomBeforeStop = rememberRoomBeforeStop(backing.hasStopButton, isStepButtonVisible = if (isBackingLast) forward.isVisible else back.isVisible)
    // Moved over the step button's room rather than that room closed, which would move the dots.
    val stopModifier = Modifier.offset {
        val slide = (STEP_BUTTON_ROOM - roomBeforeStop.value).roundToPx()
        IntOffset(x = if (isBackingLast) slide else -slide, y = 0)
    }
    CompositionLocalProvider(LocalLayoutDirection provides rowDirection) {
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .absolutePadding(
                    left = contentPadding.calculateLeftPadding(layoutDirection),
                    right = contentPadding.calculateRightPadding(layoutDirection),
                    bottom = contentPadding.calculateBottomPadding(),
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isBackingLast) {
                BackingSlot(room = backing.backingRoom, isGapAfter = true, button = backing.backingButton)
            }
            // Each button keeps its room while it is gone, so the dots stay centered between where the two would be.
            Box(modifier = Modifier.size(STEP_BUTTON_SIZE)) { StepButton(look = back, icon = painterResource(Res.drawable.ic_move_up)) }
            if (!isBackingLast) BackingSlot(modifier = stopModifier, room = backing.stopRoom, isGapAfter = false, button = backing.stopButton)
            StepProgressIndicator(
                modifier = Modifier
                    .weight(1f)
                    .height(STEP_BUTTON_SIZE)
                    .padding(horizontal = STEP_BUTTON_GAP),
                stepper = stepper,
                isHorizontal = true,
            )
            if (isBackingLast) BackingSlot(modifier = stopModifier, room = backing.stopRoom, isGapAfter = true, button = backing.stopButton)
            Box(modifier = Modifier.size(STEP_BUTTON_SIZE)) { StepButton(look = forward, icon = painterResource(Res.drawable.ic_move_down)) }
            if (isBackingLast) BackingSlot(room = backing.backingRoom, isGapAfter = false, button = backing.backingButton)
        }
    }
}

/**
 * The room of one of the backing's buttons in [StepRow], [room] wide as it opens and closes: the [button] kept whole and
 * centred on the row's line, the gap between it and the step button beside it after it ([isGapAfter]) or before it.
 */
@Composable
private fun BackingSlot(
    modifier: Modifier = Modifier,
    room: Dp,
    isGapAfter: Boolean,
    button: @Composable () -> Unit,
) = Box(
    modifier = modifier
        .width(room)
        .height(STEP_BUTTON_SIZE)
        .wrapContentWidth(align = if (isGapAfter) Alignment.Start else Alignment.End, unbounded = true)
        .padding(start = if (isGapAfter) 0.dp else STEP_BUTTON_GAP, end = if (isGapAfter) STEP_BUTTON_GAP else 0.dp),
    contentAlignment = Alignment.CenterStart,
) { button() }

/** How much room a step button takes beside the backing's buttons: its own and a gap. */
private val STEP_BUTTON_ROOM = STEP_BUTTON_SIZE + STEP_BUTTON_GAP

/** How much room the backing's button takes beside the step buttons, being as large as one of them. */
private val BACKING_BUTTON_ROOM = STEP_BUTTON_ROOM

@Composable
private fun StepButton(
    modifier: Modifier = Modifier,
    look: StepButtonLook,
    icon: Painter,
) = FloatingControlVisibility(
    modifier = modifier,
    isVisible = look.isVisible,
    shape = FloatingActionButtonDefaults.smallShape,
) {
    // The arrow only turns on a button that stays: at the end of a song or a setlist the direction changes in the very
    // frame the button starts leaving, and it would otherwise spin as it scales away. One arriving is composed afresh
    // and comes already pointing where it has to.
    val rotation = remember { Animatable(look.rotation) }
    LaunchedEffect(look.rotation, look.isVisible) {
        if (look.isVisible) rotation.animateTo(look.rotation)
    }
    CampfireTooltip(label = look.description, shortcut = look.shortcut, isShownOnLongPress = look.onLongPress == null) {
        SongFloatingButton(
            modifier = look.onLongPress?.let { Modifier.onLongPressInstead(label = stringResource(Res.string.song_details_back_to_top), onLongPress = it) } ?: Modifier,
            isEnabled = look.isEnabled,
            onClick = look.onClick,
        ) {
            Icon(
                modifier = Modifier.graphicsLayer { rotationZ = rotation.value },
                painter = icon,
                contentDescription = look.description,
            )
        }
    }
}

/**
 * Calls [onLongPress] once a press of the button has been held for the long press timeout, and takes the rest of that
 * press, its release above all, before the button sees it, so that it does not also step. Looked at in the initial pass,
 * since the button takes the press itself. Screen readers have it as the button's long press, named by [label].
 */
@Composable
private fun Modifier.onLongPressInstead(label: String, onLongPress: () -> Unit): Modifier {
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    return semantics {
        onLongClick(label = label) {
            currentOnLongPress()
            true
        }
    }.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var isOver = false
            withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                waitForUpOrCancellation(pass = PointerEventPass.Initial)
                isOver = true
            }
            if (isOver) return@awaitEachGesture
            currentOnLongPress()
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }
}
