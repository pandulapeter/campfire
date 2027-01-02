/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.pandulapeter.campfire.presentation.localization.listSeparator
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.densityFitting
import com.pandulapeter.campfire.presentation.ui.components.shrinkToFit
import com.pandulapeter.campfire.presentation.ui.songView.grid.pageCount
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.localization.grouped
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.localization.plainTextResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_next
import com.pandulapeter.campfire.presentation.resources.ic_previous
import com.pandulapeter.campfire.presentation.resources.song_details_next_song
import com.pandulapeter.campfire.presentation.resources.song_details_open_setlist_songs
import com.pandulapeter.campfire.presentation.resources.song_details_previous_song
import com.pandulapeter.campfire.presentation.resources.song_details_song_position
import com.pandulapeter.campfire.presentation.resources.song_details_step_again
import com.pandulapeter.campfire.presentation.resources.song_details_up_next
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.ControlPillFrame
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DOCK_CHIP_PADDING
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockControlPill
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.DockEndsLayout
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock.dockRowHeight
import org.jetbrains.compose.resources.painterResource

/**
 * The row under the dock and the side panel, on their surface (`SongDock`, `DockSidePanel`), as wide as the screen, that
 * steps through the songs of a setlist without swiping. Between
 * the two buttons it names the setlist being played and how far along it the current song is, or, while a step past the
 * end of the song waits for the press that confirms it ([NextSongConfirmation]), the song that press goes to: the row is
 * there in every setlist and covers nothing of the song, and it turns the secondary container colour so the change is seen from a
 * stand. Selecting it then goes on as that press would.
 *
 * @param setlistSlots Where each page sits in the setlist, which is what the label numbers it by; null where the
 *   pages are numbered by themselves.
 * @param currentPage The song on screen, which is what the label names.
 * @param targetPage The song the pager is on its way to, which is what decides whether there is anywhere left to step.
 * @param onPositionClicked Opens the songs of the setlist to go to another of them, from their name and place, which are
 *   then a pill; null where there is no other to go to.
 * @param nextSong The next song while a step to it waits for its confirmation, else null.
 * @param start What stands before the buttons (the dock's instrument card, where it has nothing beside it in the dock),
 *   cut short where the buttons and the label would otherwise have less than [SETLIST_CONTROLS_MIN_WIDTH].
 * @param end What stands after them (the dock's tempo chip, where it and the card fit around them).
 */
@Composable
internal fun SongPagerControls(
    modifier: Modifier = Modifier,
    setlistTitle: String?,
    setlistSlots: SetlistSlots?,
    currentPage: Int,
    targetPage: Int,
    pageCount: Int,
    contentPadding: PaddingValues,
    nextSong: NextSong?,
    onPositionClicked: (() -> Unit)?,
    onStep: (Int) -> Unit,
    onConfirmNextSong: () -> Unit,
    start: @Composable () -> Unit,
    end: @Composable () -> Unit,
) = Surface(
    modifier = modifier,
    color = animateColorAsState(
        if (nextSong == null) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.secondaryContainer,
    ).value,
) {
    val layoutDirection = LocalLayoutDirection.current
    DockEndsLayout(
        modifier = Modifier
            .padding(
                start = contentPadding.calculateStartPadding(layoutDirection) + 4.dp,
                end = contentPadding.calculateEndPadding(layoutDirection) + 4.dp,
                bottom = contentPadding.calculateBottomPadding(),
            )
            .fillMaxWidth()
            // The dock's controls the bar holds are a dock row high, which the largest text sizes make taller than the bar.
            .height(maxOf(PAGER_CONTROLS_HEIGHT, dockRowHeight())),
        minMiddleRoom = SETLIST_CONTROLS_MIN_WIDTH,
        start = start,
        middle = {
            PagerButtonRow(
                setlistTitle = setlistTitle,
                setlistSlots = setlistSlots,
                currentPage = currentPage,
                targetPage = targetPage,
                pageCount = pageCount,
                nextSong = nextSong,
                onPositionClicked = onPositionClicked,
                onStep = onStep,
                onConfirmNextSong = onConfirmNextSong,
            )
        },
        end = end,
    )
}

/**
 * The previous and next buttons and between them the setlist's place (after its [setlistTitle] where it is given), or
 * the next song waiting for the press that goes on to it ([nextSong]).
 */
@Composable
private fun PagerButtonRow(
    modifier: Modifier = Modifier,
    setlistTitle: String?,
    setlistSlots: SetlistSlots?,
    currentPage: Int,
    targetPage: Int,
    pageCount: Int,
    nextSong: NextSong?,
    onPositionClicked: (() -> Unit)?,
    onStep: (Int) -> Unit,
    onConfirmNextSong: () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    // The arrow keys go to the song lying their way in the pager, so in a right-to-left layout Right is the previous one.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(PAGER_CONTROLS_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_previous),
            label = stringResource(Res.string.song_details_previous_song),
            shortcut = songSwitchArrowShortcut(-1, layoutDirection),
            enabled = targetPage > 0,
            onClick = { onStep(-1) },
        )
        AnimatedContent(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            targetState = nextSong,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            contentAlignment = Alignment.Center,
        ) { shownNextSong ->
            if (shownNextSong == null) {
                SetlistPosition(
                    setlistTitle = setlistTitle,
                    setlistSlots = setlistSlots,
                    currentPage = currentPage,
                    pageCount = pageCount,
                    // The second tap of a double tap on the next song's prompt lands here as the prompt goes.
                    onClick = onPositionClicked?.let { { if (!transition.isRunning) it() } },
                )
            } else {
                NextSongPrompt(
                    nextSong = shownNextSong,
                    onClick = onConfirmNextSong,
                )
            }
        }
        CampfireIconButton(
            icon = painterResource(Res.drawable.ic_next),
            label = stringResource(Res.string.song_details_next_song),
            shortcut = songSwitchArrowShortcut(1, layoutDirection),
            enabled = targetPage < pageCount - 1,
            onClick = { onStep(1) },
        )
    }
}

/**
 * The setlist's name and the current song's place in it. Only the name gives way, and at last leaves with the separator
 * ([NameBeforeNote]): the position is short and always worth showing in full. The note on the song's place stands over the two, in
 * smaller type, as it is what the player is to read on arriving at the song, whole in the songs the pill opens. A pill of the dock's where it opens the
 * setlist's songs ([onClick]), as high as its text, which the largest text sizes make nearly as high as the bar.
 */
@Composable
private fun SetlistPosition(
    setlistTitle: String?,
    setlistSlots: SetlistSlots?,
    currentPage: Int,
    pageCount: Int,
    onClick: (() -> Unit)?,
) = Box(
    modifier = Modifier.fillMaxSize(),
    contentAlignment = Alignment.Center,
) {
    DockControlPill(
        modifier = Modifier.heightIn(min = POSITION_PILL_MIN_HEIGHT),
        frame = if (onClick == null) ControlPillFrame.NONE else ControlPillFrame.TONAL,
        onClickLabel = stringResource(Res.string.song_details_open_setlist_songs),
        onClick = onClick,
    ) {
        Box(modifier = Modifier.padding(horizontal = if (onClick == null) 0.dp else DOCK_CHIP_PADDING), contentAlignment = Alignment.Center) {
            val noteStyle = MaterialTheme.typography.labelLarge
            val positionStyle = MaterialTheme.typography.labelMedium
            val density = densityFitting(PAGER_CONTROLS_HEIGHT, listOf(noteStyle, positionStyle))
            AnimatedContent(
                targetState = setlistSlots?.noteByPage?.getOrNull(currentPage).orEmpty(),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                contentAlignment = Alignment.Center,
            ) { note ->
                if (note.isBlank()) {
                    NamedSetlistPosition(setlistTitle = setlistTitle, setlistSlots = setlistSlots, currentPage = currentPage, pageCount = pageCount)
                } else {
                    CompositionLocalProvider(LocalDensity provides density) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = note, style = noteStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            NamedSetlistPosition(setlistTitle = setlistTitle, setlistSlots = setlistSlots, currentPage = currentPage, pageCount = pageCount, style = positionStyle)
                        }
                    }
                }
            }
        }
    }
}

/** The name with the place after it, which a pill of the dock's or the bar alone holds. */
@Composable
private fun NamedSetlistPosition(
    setlistTitle: String?,
    setlistSlots: SetlistSlots?,
    currentPage: Int,
    pageCount: Int,
    style: TextStyle = MaterialTheme.typography.labelLarge,
) = NameBeforeNote(
    name = {
        if (setlistTitle != null) {
            Text(
                text = setlistTitle,
                style = style,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    },
    separator = { if (setlistTitle != null) Separator(color = MaterialTheme.colorScheme.onSurfaceVariant) },
    note = { isNameLeftOut ->
        AnimatedContent(
            targetState = currentPage,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
        ) { page ->
            val text = songPositionText(setlistSlots, page, pageCount)
            val separator = listSeparator()
            Text(
                modifier = Modifier.semantics { if (setlistTitle != null && isNameLeftOut()) contentDescription = setlistTitle + separator + text },
                text = text,
                style = style,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        }
    },
)

/** The place of [page] in the setlist ([setlistSlots]), or among the [pageCount] pages where not every one of them has one. */
@Composable
internal fun songPositionText(setlistSlots: SetlistSlots?, page: Int, pageCount: Int): String {
    val position = setlistSlots?.slotByPage?.getOrNull(page)
    return plainTextResource(
        Res.string.song_details_song_position,
        ((position ?: page) + 1).grouped(),
        (if (position == null) pageCount else setlistSlots.entryCount).grouped(),
    ).isolatedLeftToRight()
}

/**
 * The [nextSong] the next step goes to, and that it takes one more, or the breaks on the way: the title over them, so that it has
 * all the bar's width. Beside it, a large text size would leave neither enough to be read, so the two stop growing where they fill
 * the bar instead. A polite live region, as it appears on its own.
 */
@Composable
private fun NextSongPrompt(
    nextSong: NextSong,
    onClick: () -> Unit,
) {
    val titleStyle = MaterialTheme.typography.labelLarge
    val hintStyle = MaterialTheme.typography.labelMedium
    val hintColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = HINT_ALPHA)
    CompositionLocalProvider(LocalDensity provides densityFitting(PAGER_CONTROLS_HEIGHT, listOf(titleStyle, hintStyle))) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onClick)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            NextSongTitle(title = nextSong.title, style = titleStyle)
            // The title keeps its line to itself, so the breaks on the way to it take the hint's.
            if (nextSong.breaks == null) {
                StepAgainHint(style = hintStyle, color = hintColor)
            } else {
                Text(text = nextSong.breaks, style = hintStyle, color = hintColor, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun NextSongTitle(
    title: String,
    style: TextStyle,
) = Text(
    text = textResource(Res.string.song_details_up_next, title),
    style = style,
    textAlign = TextAlign.Center,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
)

@Composable
private fun StepAgainHint(
    style: TextStyle,
    color: Color,
) = Text(
    text = stringResource(Res.string.song_details_step_again),
    style = style,
    color = color,
    textAlign = TextAlign.Center,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    autoSize = style.fontSize.shrinkToFit(),
)

/** The dot between the setlist's name and the place in it, which a screen reader would stop at on its own. */
@Composable
private fun Separator(color: Color) = Text(
    modifier = Modifier.padding(horizontal = 8.dp).clearAndSetSemantics {},
    text = LABEL_SEPARATOR,
    style = MaterialTheme.typography.labelLarge,
    color = color,
)

private const val LABEL_SEPARATOR = "·"

/** The hint is quieter than the title it follows, the way onSurfaceVariant is beside onSurface, which the container has no variant of. */
private const val HINT_ALPHA = 0.8f

private val PAGER_CONTROLS_HEIGHT = 48.dp

/** As high as the dock's chips. */
private val POSITION_PILL_MIN_HEIGHT = 32.dp

/**
 * The least room the pager bar's buttons and label keep beside the dock's controls it holds: the two buttons and about
 * a short setlist name with the song's place in it, in their pill.
 */
internal val SETLIST_CONTROLS_MIN_WIDTH = 200.dp + DOCK_CHIP_PADDING * 2
