/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_click_silence
import com.pandulapeter.campfire.presentation.resources.backing_click_sound
import com.pandulapeter.campfire.presentation.resources.ic_redo
import com.pandulapeter.campfire.presentation.resources.ic_undo
import com.pandulapeter.campfire.presentation.resources.metronome_start
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.song_editor_redo
import com.pandulapeter.campfire.presentation.resources.song_editor_undo
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayMark
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.withStopPreviewed
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import com.pandulapeter.campfire.presentation.ui.components.appBar.FloatingPill
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_END_INSET
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_GAP
import com.pandulapeter.campfire.presentation.ui.components.appBar.PillIconButton
import com.pandulapeter.campfire.presentation.ui.components.menu.NEW_ITEM_BUTTON_SIZE
import com.pandulapeter.campfire.presentation.ui.components.menu.overlappingAction
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.NEW_BUTTON_Z_INDEX
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.SEARCH_PILL_Z_INDEX
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.TabChromeContent
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.TabChromeElement
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.drawnContainerColor
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.rememberSharedTabChrome
import com.pandulapeter.campfire.presentation.ui.components.tabChrome.sharedTabChrome
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeIcon
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeIconBeat
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import com.pandulapeter.campfire.presentation.ui.navigation.LocalScreenPlayback

/**
 * The Backing screen's top pinned row: the Visual / Text choice ([viewToggle]) at its start, then at the window's end
 * what the list screens have there: a floating pill of Undo, Redo, the click under the backing, and the screen's menu
 * ([menu], a three-dot button: saving, Start over, and the Preferences) on the search pill's spot, and play and stop on
 * the New button's, as the Metronome tab's. A tab swap carries both over, so neither moves for what
 * stands before them. The style and the time signature head the groove instead ([BackingSettingsRow]).
 *
 * @param isClickSounding Whether the clicks sound under the backing, or will under the next one while none plays: the
 *   button never starts a click alone, which would count the Metronome tab's tempo rather than the draft's.
 * @param clickBeat Where the click's mark is in the beat: it swings and pulses with the clicks heard, still while they
 *   are silent.
 */
@Composable
internal fun BackingControls(
    modifier: Modifier = Modifier,
    playState: BackingPlayState,
    isClickSounding: Boolean,
    clickBeat: MetronomeIconBeat,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: (() -> Unit)?,
    onRedo: () -> Unit,
    onClickToggled: () -> Unit,
    onPlayStop: () -> Unit,
    contentPadding: PaddingValues,
    menu: @Composable () -> Unit,
    viewToggle: @Composable () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = contentPadding.calculateStartPadding(layoutDirection) + 16.dp,
                end = contentPadding.calculateEndPadding(layoutDirection) + NEW_ITEM_BUTTON_END_INSET,
            )
            .height(NEW_ITEM_BUTTON_SIZE),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Measured after the pill and play, which are laid out first, so that they keep their spots at any width.
        Box(modifier = Modifier.weight(1f).padding(end = 8.dp), contentAlignment = Alignment.CenterStart) {
            viewToggle()
        }
        BackingPill(
            canUndo = canUndo,
            canRedo = canRedo,
            onUndo = onUndo,
            onRedo = onRedo,
            isClickSounding = isClickSounding,
            clickBeat = clickBeat,
            onClickToggled = onClickToggled,
            menu = menu,
        )
        Spacer(modifier = Modifier.width(NEW_ITEM_BUTTON_GAP))
        PlayStopButton(
            playState = playState,
            onPlayStop = onPlayStop,
        )
    }
}

/**
 * Undo, Redo, the click, and the [menu] on one [FloatingPill], standing where the list screens' search pill does, so
 * that a tab swap morphs one into the other (and into the Tuner's reference pitch), see `SharedTabChrome`. Undo and Redo
 * are the draft's, each disabled while it has nothing to do, and none where [onUndo] is null: the song editor's bar has
 * its own.
 */
@Composable
private fun BackingPill(
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: (() -> Unit)?,
    onRedo: () -> Unit,
    isClickSounding: Boolean,
    clickBeat: MetronomeIconBeat,
    onClickToggled: () -> Unit,
    menu: @Composable () -> Unit,
) = FloatingPill(
    sharedTabChrome = rememberSharedTabChrome(
        element = TabChromeElement.SEARCH_PILL,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        content = TabChromeContent.CLICK,
    ),
    sharedTabChromeZIndex = SEARCH_PILL_Z_INDEX,
) {
    if (onUndo != null) {
        HistoryButton(label = stringResource(Res.string.song_editor_undo), icon = Res.drawable.ic_undo, shortcut = KeyShortcut.UNDO, isEnabled = canUndo, onClick = onUndo)
        HistoryButton(label = stringResource(Res.string.song_editor_redo), icon = Res.drawable.ic_redo, shortcut = KeyShortcut.REDO, isEnabled = canRedo, onClick = onRedo)
    }
    ClickToggle(
        isSounding = isClickSounding && !LocalScreenPlayback.current.isStopPreviewed,
        beat = clickBeat,
        onToggled = onClickToggled,
    )
    menu()
}

/** Undo or Redo on the pill, with its keys in its tooltip. */
@Composable
private fun HistoryButton(
    label: String,
    icon: DrawableResource,
    shortcut: KeyShortcut,
    isEnabled: Boolean,
    onClick: () -> Unit,
) = PillIconButton(
    modifier = Modifier.overlappingAction(),
    tooltip = label,
    shortcut = shortcut,
    enabled = isEnabled,
    onClick = onClick,
) {
    Icon(painter = painterResource(icon), contentDescription = label)
}

/**
 * The click's button on the pill: its mark in the primary color while the clicks sound, in the pill's quieter one while
 * they are silent, and dimmed as a disabled action of a pill is while no backing plays. The mark draws the color itself,
 * animated, rather than the button's disabled color, which would change in one frame.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ClickToggle(
    isSounding: Boolean,
    beat: MetronomeIconBeat,
    onToggled: () -> Unit,
) {
    val label = stringResource(if (isSounding) Res.string.backing_click_silence else Res.string.backing_click_sound)
    val quietColor = LocalContentColor.current
    val tint by animateColorAsState(
        targetValue = if (isSounding) MaterialTheme.colorScheme.primary else quietColor,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
    PillIconButton(
        modifier = Modifier
            .overlappingAction()
            .semantics { toggleableState = ToggleableState(isSounding) },
        tooltip = label,
        onClick = onToggled,
    ) {
        MetronomeIcon(beat = beat, contentDescription = label, tint = tint)
    }
}

/**
 * The Metronome tab's play button, drawn the same, so that a tab swap carries it over as that button; its mark also shows
 * the wait for the first beat and the count-in ([BackingPlayMark]).
 */
@Composable
private fun PlayStopButton(
    playState: BackingPlayState,
    onPlayStop: () -> Unit,
) {
    val shownState = playState.withStopPreviewed()
    val isPlaying = shownState.isStoppable
    val label = stringResource(if (isPlaying) Res.string.metronome_stop else Res.string.metronome_start)
    CampfireTooltip(label = label, shortcut = KeyShortcut.METRONOME) {
        val colors = IconButtonDefaults.filledIconButtonColors()
        val chrome = rememberSharedTabChrome(
            element = TabChromeElement.NEW_BUTTON,
            containerColor = colors.containerColor,
            content = if (isPlaying) TabChromeContent.STOP else TabChromeContent.PLAY,
        )
        FilledIconButton(
            modifier = Modifier
                .sharedTabChrome(chrome = chrome, zIndex = NEW_BUTTON_Z_INDEX, isContainerDrawnOutsideSwaps = true)
                .size(NEW_ITEM_BUTTON_SIZE)
                .semantics { contentDescription = label },
            onClick = onPlayStop,
            colors = colors.copy(containerColor = chrome.drawnContainerColor(colors.containerColor)),
        ) {
            BackingPlayMark(state = shownState, size = 24.dp)
        }
    }
}
